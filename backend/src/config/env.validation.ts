import { plainToInstance, Transform } from 'class-transformer';
import {
  IsBoolean,
  IsIn,
  IsInt,
  IsNotEmpty,
  IsOptional,
  IsString,
  IsUrl,
  Min,
  MinLength,
  validateSync,
} from 'class-validator';

/**
 * Every environment variable the server needs. The server refuses to start
 * when one is missing or invalid, instead of failing later on a real request.
 */
class EnvironmentVariables {
  @IsIn(['development', 'production', 'test'])
  NODE_ENV: string = 'development';

  @IsInt()
  @Min(1)
  PORT: number = 3000;

  @IsString()
  @IsNotEmpty()
  DATABASE_URL!: string;

  @IsString()
  @MinLength(32, {
    message:
      'JWT_ACCESS_SECRET must be at least 32 characters (use: openssl rand -base64 48)',
  })
  JWT_ACCESS_SECRET!: string;

  @IsInt()
  @Min(60)
  JWT_ACCESS_TTL_SECONDS: number = 900;

  @IsInt()
  @Min(1)
  REFRESH_TOKEN_TTL_DAYS: number = 30;

  @IsUrl({ require_tld: true, protocols: ['https'], require_protocol: true })
  FOOTBALL_API_BASE_URL: string = 'https://v3.football.api-sports.io';

  @IsOptional()
  @IsString()
  FOOTBALL_API_KEY?: string;

  @IsInt()
  FOOTBALL_TEAM_ID: number = 529;

  /** API-Football names a season by its first year: 2026 = 2026/27 (needs a paid plan). */
  @IsInt()
  FOOTBALL_SEASON: number = 2026;

  /**
   * Turns the scheduled match sync on (Phase 7). Off by default so that restarting the app
   * in development never spends the provider quota. Read from the raw string: with implicit
   * conversion, Boolean("false") would be true.
   */
  @Transform(
    ({ obj }: { obj: Record<string, unknown> }) =>
      obj.SYNC_ENABLED === 'true' || obj.SYNC_ENABLED === true,
  )
  @IsBoolean()
  SYNC_ENABLED: boolean = false;

  /** Turns the 30-minute news import on (news-import/). Off by default, like SYNC_ENABLED. */
  @Transform(
    ({ obj }: { obj: Record<string, unknown> }) =>
      obj.NEWS_IMPORT_ENABLED === 'true' || obj.NEWS_IMPORT_ENABLED === true,
  )
  @IsBoolean()
  NEWS_IMPORT_ENABLED: boolean = false;

  /**
   * true (default): imported news is published at once, like other sports apps; an
   * administrator can still withdraw an item. false: it waits as DRAFT for an admin.
   * Only the exact string "false" turns it off.
   */
  @Transform(
    ({ obj }: { obj: Record<string, unknown> }) =>
      obj.NEWS_AUTO_PUBLISH !== 'false' && obj.NEWS_AUTO_PUBLISH !== false,
  )
  @IsBoolean()
  NEWS_AUTO_PUBLISH: boolean = true;

  /** Turns the 30-minute highlight import on (match/highlights/). Off by default, like the news import. */
  @Transform(
    ({ obj }: { obj: Record<string, unknown> }) =>
      obj.HIGHLIGHT_IMPORT_ENABLED === 'true' ||
      obj.HIGHLIGHT_IMPORT_ENABLED === true,
  )
  @IsBoolean()
  HIGHLIGHT_IMPORT_ENABLED: boolean = false;

  /**
   * Turns on the 10-minute community job (change log D-06): match prediction and player-of-the-
   * match polls. On by default: it only reads our database and never calls the provider.
   * Only the exact string "false" turns it off (the e2e tests do, and call the job themselves).
   */
  @Transform(
    ({ obj }: { obj: Record<string, unknown> }) =>
      obj.AUTO_POLLS_ENABLED !== 'false' && obj.AUTO_POLLS_ENABLED !== false,
  )
  @IsBoolean()
  AUTO_POLLS_ENABLED: boolean = true;
}

export function validateEnv(
  config: Record<string, unknown>,
): EnvironmentVariables {
  const env = plainToInstance(EnvironmentVariables, config, {
    enableImplicitConversion: true,
  });
  const errors = validateSync(env);
  if (errors.length > 0) {
    const lines = errors.map(
      (e) =>
        `  - ${e.property}: ${Object.values(e.constraints ?? {}).join(', ')}`,
    );
    throw new Error(`Invalid environment variables:\n${lines.join('\n')}`);
  }
  return env;
}
