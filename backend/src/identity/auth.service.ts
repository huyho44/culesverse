import { HttpStatus, Injectable } from '@nestjs/common';
import { User } from '@prisma/client';
import * as bcrypt from 'bcryptjs';
import { AppException } from '../common/errors/app.exception.js';
import { ErrorCode } from '../common/errors/error-codes.js';
import { isUniqueViolation } from '../common/errors/prisma-errors.js';
import { PrismaService } from '../prisma/prisma.service.js';
import { LoginDto, RefreshTokenDto, RegisterDto } from './dto/auth.dto.js';
import { LoginAttemptsService } from './login-attempts.service.js';
import { toProfile, UserProfile } from './profile.service.js';
import { TokenPair, TokenService } from './token.service.js';

const BCRYPT_ROUNDS = 12;

/**
 * Compared against when the email does not exist, so "unknown email" and "wrong password"
 * take the same time and an attacker cannot tell which emails are registered.
 */
const DUMMY_HASH = bcrypt.hashSync('not-a-real-password', BCRYPT_ROUNDS);

export interface SessionResponse extends TokenPair {
  user: { id: string; displayName: string; role: User['role'] };
}

@Injectable()
export class AuthService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly tokens: TokenService,
    private readonly attempts: LoginAttemptsService,
  ) {}

  /** FR-15. Creates the account only; signing in is a separate step (UF-01). */
  async register(dto: RegisterDto): Promise<UserProfile> {
    const existing = await this.prisma.user.findUnique({ where: { email: dto.email } });
    if (existing) throw this.emailTaken();

    const passwordHash = await bcrypt.hash(dto.password, BCRYPT_ROUNDS);
    try {
      const user = await this.prisma.user.create({
        data: { email: dto.email, passwordHash, displayName: dto.displayName },
      });
      return toProfile(user);
    } catch (e) {
      // Two registrations with the same email at the same moment: the UNIQUE constraint decides.
      if (isUniqueViolation(e)) throw this.emailTaken();
      throw e;
    }
  }

  /** FR-15, contract C-01. */
  async login(dto: LoginDto): Promise<SessionResponse> {
    this.attempts.assertAllowed(dto.email);

    const user = await this.prisma.user.findUnique({ where: { email: dto.email } });
    const passwordOk = await bcrypt.compare(dto.password, user?.passwordHash ?? DUMMY_HASH);

    if (!user || !passwordOk) {
      this.attempts.recordFailure(dto.email);
      // Same message for both cases (report: "does not reveal which field is wrong")
      throw new AppException(HttpStatus.UNAUTHORIZED, ErrorCode.INVALID_CREDENTIALS, 'Email or password is incorrect.');
    }
    this.attempts.reset(dto.email);

    if (user.status !== 'ACTIVE') throw AppException.forbidden('This account is suspended.');

    const tokens = await this.tokens.issue(user);
    return { ...tokens, user: { id: user.id, displayName: user.displayName, role: user.role } };
  }

  /** Called by the app when it receives 401 TOKEN_EXPIRED. */
  async refresh(dto: RefreshTokenDto): Promise<SessionResponse> {
    const { user, ...tokens } = await this.tokens.rotate(dto.refreshToken);
    return { ...tokens, user: { id: user.id, displayName: user.displayName, role: user.role } };
  }

  async logout(userId: string, dto: RefreshTokenDto): Promise<void> {
    await this.tokens.revoke(dto.refreshToken, userId);
  }

  private emailTaken(): AppException {
    return AppException.conflict(ErrorCode.EMAIL_TAKEN, 'An account with this email already exists.');
  }
}
