import { execSync } from 'node:child_process';

/**
 * Runs once before the e2e suite: brings the test database to the latest schema.
 * `prisma migrate deploy` creates the database if it does not exist yet, then applies
 * every migration in prisma/migrations (the same command used in production).
 */
export default function setup() {
  const url =
    process.env.TEST_DATABASE_URL ??
    'postgresql://culesverse:culesverse_dev@localhost:5434/culesverse_test?schema=public';
  execSync('npx prisma migrate deploy', {
    env: { ...process.env, DATABASE_URL: url },
    stdio: 'inherit',
  });
}
