import {
  CanActivate,
  ExecutionContext,
  HttpStatus,
  Injectable,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { JwtService } from '@nestjs/jwt';
import { UserStatus } from '@prisma/client';
import { Request } from 'express';
import { AppException } from '../errors/app.exception.js';
import { ErrorCode } from '../errors/error-codes.js';
import { PrismaService } from '../../prisma/prisma.service.js';
import { AccessTokenPayload } from './auth-user.js';
import { IS_PUBLIC_KEY } from './decorators.js';

/**
 * Runs before every controller method (registered as a global guard).
 * - Reads "Authorization: Bearer <accessToken>" and verifies the JWT signature and expiry.
 * - Protected route: no token or bad token -> 401 (TOKEN_EXPIRED lets the app refresh and retry).
 * - @Public() route: a missing or bad token is fine, the caller is treated as a guest.
 * - The role and status are read from the database (A-21): a suspended account gets 403.
 */
@Injectable()
export class JwtAuthGuard implements CanActivate {
  constructor(
    private readonly jwt: JwtService,
    private readonly reflector: Reflector,
    private readonly prisma: PrismaService,
  ) {}

  async canActivate(context: ExecutionContext): Promise<boolean> {
    const isPublic = this.reflector.getAllAndOverride<boolean>(IS_PUBLIC_KEY, [
      context.getHandler(), // decorator on the method...
      context.getClass(), // ...or on the whole controller
    ]);
    const req = context.switchToHttp().getRequest<Request>();
    const token = this.extractBearerToken(req);

    if (!token) {
      if (isPublic) return true;
      throw new AppException(
        HttpStatus.UNAUTHORIZED,
        ErrorCode.UNAUTHENTICATED,
        'Sign in to continue.',
      );
    }

    let payload: AccessTokenPayload;
    try {
      payload = await this.jwt.verifyAsync<AccessTokenPayload>(token);
    } catch (err) {
      if (isPublic) return true;
      const expired = err instanceof Error && err.name === 'TokenExpiredError';
      throw new AppException(
        HttpStatus.UNAUTHORIZED,
        expired ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHENTICATED,
        expired ? 'Access token expired.' : 'Invalid access token.',
      );
    }

    // A-21: the account as it is now, not as it was when the token was signed. A suspended account
    // is refused at once (its refresh tokens were revoked too), and a role an administrator changed
    // applies to the next request instead of when the token expires (up to 15 minutes later).
    const account = await this.prisma.user.findUnique({
      where: { id: payload.sub },
      select: { role: true, status: true },
    });
    if (!account) {
      if (isPublic) return true;
      throw new AppException(
        HttpStatus.UNAUTHORIZED,
        ErrorCode.UNAUTHENTICATED,
        'Invalid access token.',
      );
    }
    if (account.status !== UserStatus.ACTIVE) {
      if (isPublic) return true; // browses public pages as a guest
      throw AppException.forbidden('This account is suspended.');
    }
    req.user = { id: payload.sub, role: account.role };
    return true;
  }

  private extractBearerToken(req: Request): string | undefined {
    const [type, token] = req.headers.authorization?.split(' ') ?? [];
    return type === 'Bearer' && token ? token : undefined;
  }
}
