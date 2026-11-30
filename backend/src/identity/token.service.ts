import { HttpStatus, Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { JwtService } from '@nestjs/jwt';
import { User, UserRole } from '@prisma/client';
import { createHash, randomBytes } from 'crypto';
import { AccessTokenPayload } from '../common/auth/auth-user.js';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { PrismaService } from '../prisma/prisma.service.js';

export interface TokenPair {
  accessToken: string;
  accessTokenExpiresIn: number; // seconds
  refreshToken: string;
}

/** Anything that has the refreshToken table: the normal client or a transaction client. */
type RefreshTokenDb = Pick<PrismaService, 'refreshToken'>;

/**
 * Two kinds of token (Section 5.2 "Authentication"):
 * - Access token: a signed JWT valid for 15 minutes, checked without touching the database.
 * - Refresh token: a random string valid for 30 days. Only its SHA-256 hash is stored,
 *   so a database leak does not reveal usable tokens. Every refresh replaces it (rotation).
 */
@Injectable()
export class TokenService {
  private readonly accessTtlSeconds: number;
  private readonly refreshTtlDays: number;

  constructor(
    private readonly prisma: PrismaService,
    private readonly jwt: JwtService,
    config: ConfigService,
  ) {
    this.accessTtlSeconds = config.getOrThrow<number>('JWT_ACCESS_TTL_SECONDS');
    this.refreshTtlDays = config.getOrThrow<number>('REFRESH_TOKEN_TTL_DAYS');
  }

  /** Creates a new access token + refresh token for a user. */
  async issue(user: { id: string; role: UserRole }, db: RefreshTokenDb = this.prisma): Promise<TokenPair> {
    const payload: AccessTokenPayload = { sub: user.id, role: user.role };
    const accessToken = await this.jwt.signAsync(payload);

    const refreshToken = randomBytes(48).toString('base64url');
    await db.refreshToken.create({
      data: {
        userId: user.id,
        tokenHash: this.hash(refreshToken),
        expiresAt: new Date(Date.now() + this.refreshTtlDays * 24 * 60 * 60 * 1000),
      },
    });

    return { accessToken, accessTokenExpiresIn: this.accessTtlSeconds, refreshToken };
  }

  /**
   * Exchanges a refresh token for a new pair and revokes the old one.
   * If an already-revoked token is presented again, someone may have copied it:
   * every session of that user is revoked and they must sign in again.
   */
  async rotate(refreshToken: string): Promise<TokenPair & { user: User }> {
    const record = await this.prisma.refreshToken.findUnique({
      where: { tokenHash: this.hash(refreshToken) },
      include: { user: true },
    });

    if (!record) throw this.unauthorized('Invalid refresh token.');

    if (record.revokedAt) {
      await this.revokeAllForUser(record.userId);
      throw this.unauthorized('This refresh token was already used. Sign in again.');
    }
    if (record.expiresAt.getTime() <= Date.now()) {
      throw this.unauthorized('Refresh token expired. Sign in again.');
    }
    if (record.user.status !== 'ACTIVE') {
      throw AppException.forbidden('This account is suspended.');
    }

    return this.prisma.$transaction(async (tx) => {
      // "revokedAt: null" in the filter makes two simultaneous refreshes with the same token impossible:
      // only the first one updates a row.
      const { count } = await tx.refreshToken.updateMany({
        where: { id: record.id, revokedAt: null },
        data: { revokedAt: new Date() },
      });
      if (count === 0) throw this.unauthorized('This refresh token was already used. Sign in again.');

      const tokens = await this.issue(record.user, tx);
      return { ...tokens, user: record.user };
    });
  }

  /** Sign out on this device: revoke one refresh token that belongs to the user. */
  async revoke(refreshToken: string, userId: string): Promise<void> {
    await this.prisma.refreshToken.updateMany({
      where: { tokenHash: this.hash(refreshToken), userId, revokedAt: null },
      data: { revokedAt: new Date() },
    });
  }

  async revokeAllForUser(userId: string): Promise<void> {
    await this.prisma.refreshToken.updateMany({
      where: { userId, revokedAt: null },
      data: { revokedAt: new Date() },
    });
  }

  private hash(token: string): string {
    return createHash('sha256').update(token).digest('hex');
  }

  private unauthorized(message: string): AppException {
    return new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHENTICATED, message);
  }
}
