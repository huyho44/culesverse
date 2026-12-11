import { defineConfig } from 'vitest/config';

/**
 * End-to-end tests: the real AppModule + a real PostgreSQL database, called over HTTP
 * with Supertest. They use their own database (culesverse_test by default) and never
 * touch the development data. Override with TEST_DATABASE_URL (e.g. in CI).
 */
const TEST_DATABASE_URL =
  process.env.TEST_DATABASE_URL ??
  'postgresql://culesverse:culesverse_dev@localhost:5434/culesverse_test?schema=public';

export default defineConfig({
  resolve: { tsconfigPaths: true },
  test: {
    globals: true,
    root: './',
    include: ['test/**/*.e2e-spec.ts'],
    // Applies the migrations to the test database once, before any test file.
    globalSetup: ['test/support/global-setup.ts'],
    // The files share one database: run them one after another, each starting from empty tables.
    fileParallelism: false,
    testTimeout: 20_000,
    hookTimeout: 60_000,
    // Set before the app is imported (ConfigModule and Prisma read them at start-up).
    env: {
      NODE_ENV: 'test',
      DATABASE_URL: TEST_DATABASE_URL,
      JWT_ACCESS_SECRET: 'e2e-test-secret-e2e-test-secret-e2e-test-secret',
      JWT_ACCESS_TTL_SECONDS: '900',
      REFRESH_TOKEN_TTL_DAYS: '30',
      SYNC_ENABLED: 'false', // never call the football provider from tests
      AUTO_POLLS_ENABLED: 'false', // the tests run the community job themselves
      FOOTBALL_API_KEY: '',
    },
  },
});
