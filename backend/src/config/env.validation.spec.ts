// In the app Nest loads reflect-metadata; this test imports validateEnv on its own.
import 'reflect-metadata';
import { validateEnv } from './env.validation.js';

const base = {
  DATABASE_URL: 'postgresql://u:p@localhost:5434/db',
  JWT_ACCESS_SECRET: 'x'.repeat(32),
};

describe('validateEnv SYNC_ENABLED', () => {
  it('is off by default', () => {
    expect(validateEnv(base).SYNC_ENABLED).toBe(false);
  });

  it('reads "true" and "false" strings correctly (Boolean("false") would be true)', () => {
    expect(validateEnv({ ...base, SYNC_ENABLED: 'true' }).SYNC_ENABLED).toBe(
      true,
    );
    expect(validateEnv({ ...base, SYNC_ENABLED: 'false' }).SYNC_ENABLED).toBe(
      false,
    );
  });
});

describe('validateEnv NEWS_AUTO_PUBLISH', () => {
  it('publishes imported news by default', () => {
    expect(validateEnv(base).NEWS_AUTO_PUBLISH).toBe(true);
  });

  it('only "false" turns it off', () => {
    expect(
      validateEnv({ ...base, NEWS_AUTO_PUBLISH: 'false' }).NEWS_AUTO_PUBLISH,
    ).toBe(false);
    expect(
      validateEnv({ ...base, NEWS_AUTO_PUBLISH: 'true' }).NEWS_AUTO_PUBLISH,
    ).toBe(true);
  });
});
