import {
  CanActivate,
  ExecutionContext,
  HttpStatus,
  Injectable,
} from '@nestjs/common';
import { Reflector } from '@nestjs/core';
import { JwtService } from '@nestjs/jwt';
import { Request } from 'express';
import { AppException } from '../errors/app.exception.js';
import { ErrorCode } from '../errors/error-codes.js';
import { AccessTokenPayload } from './auth-user.js';
import { IS_PUBLIC_KEY } from './decorators.js';

/**
 * Runs before every controller method (registered as a global guard).
 * - Reads "Authorization: Bearer <accessToken>" and verifies the JWT signature and expiry.
 * - Protected route: no token or bad token -> 401 (TOKEN_EXPIRED lets the app refresh and retry).
 * - @Public() route: a missing or bad token is fine, the caller is treated as a guest.
 */
@Injectable()
export class JwtAuthGuard implements CanActivate {
  constructor(
    private readonly jwt: JwtService,
    private readonly reflector: Reflector,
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

    try {
      const payload = await this.jwt.verifyAsync<AccessTokenPayload>(token);
      req.user = { id: payload.sub, role: payload.role };
      return true;
    } catch (err) {
      if (isPublic) return true;
      const expired = err instanceof Error && err.name === 'TokenExpiredError';
      throw new AppException(
        HttpStatus.UNAUTHORIZED,
        expired ? ErrorCode.TOKEN_EXPIRED : ErrorCode.UNAUTHENTICATED,
        expired ? 'Access token expired.' : 'Invalid access token.',
      );
    }
  }

  private extractBearerToken(req: Request): string | undefined {
    const [type, token] = req.headers.authorization?.split(' ') ?? [];
    return type === 'Bearer' && token ? token : undefined;
  }
}
