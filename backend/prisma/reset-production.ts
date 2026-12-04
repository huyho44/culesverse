/**
 * Prepares the production database for real data: empties EVERY table and leaves only
 * the administrator account, the moderator account and the club profile. Matches, teams, competitions and
 * standings then come from API-Football (POST /api/v1/admin/sync/...), and the admin
 * creates news, history, stories and venues through the admin routes (FR-25..27).
 *
 * The club profile is kept because no admin route edits it (same values as prisma/seed.ts).
 *
 * DESTRUCTIVE. It refuses to run unless the database host is repeated on the command line:
 *   node prisma/reset-production.ts --confirm=<host of DATABASE_URL>
 * Needs DATABASE_URL, SEED_ADMIN_PASSWORD and SEED_MODERATOR_PASSWORD (each at least
 * 8 characters, and different, so one leaked password does not open both staff accounts).
 */
import { PrismaClient, UserRole } from '@prisma/client';
import bcrypt from 'bcryptjs';

const ADMIN_EMAIL = 'admin@culesverse.local';
const MODERATOR_EMAIL = 'moderator@culesverse.local';

/** Reads a password from the environment; refuses short or missing ones. */
function passwordFrom(name: string): string {
  const value = process.env[name];
  if (!value || value.length < 8) {
    throw new Error(`Set ${name} (at least 8 characters).`);
  }
  return value;
}

async function main() {
  const databaseUrl = process.env.DATABASE_URL;
  if (!databaseUrl) throw new Error('Set DATABASE_URL.');
  const adminPassword = passwordFrom('SEED_ADMIN_PASSWORD');
  const moderatorPassword = passwordFrom('SEED_MODERATOR_PASSWORD');
  if (adminPassword === moderatorPassword) {
    throw new Error('Use different passwords for the admin and the moderator.');
  }

  // Safety: the person running this must name the database they are about to empty.
  const host = new URL(databaseUrl).hostname;
  if (!process.argv.includes(`--confirm=${host}`)) {
    throw new Error(
      `This deletes ALL data on ${host}. Run again with --confirm=${host}`,
    );
  }

  // Hashed before anything is deleted; same cost as AuthService.
  const adminHash = await bcrypt.hash(adminPassword, 12);
  const moderatorHash = await bcrypt.hash(moderatorPassword, 12);
  const prisma = new PrismaClient();
  try {
    // Every table of the schema except Prisma's migration history.
    const tables = await prisma.$queryRaw<{ tablename: string }[]>`
      SELECT tablename FROM pg_tables
      WHERE schemaname = current_schema() AND tablename <> '_prisma_migrations'`;
    const tableList = tables.map((t) => `"${t.tablename}"`).join(', ');

    // One transaction: if creating an account fails, nothing is deleted.
    await prisma.$transaction(async (tx) => {
      // Names come from the catalog, not from user input; identifiers cannot be bind parameters.
      await tx.$executeRawUnsafe(`TRUNCATE TABLE ${tableList} CASCADE`);
      await tx.user.createMany({
        data: [
          {
            email: ADMIN_EMAIL,
            passwordHash: adminHash,
            displayName: 'CulesVerse Admin',
            role: UserRole.ADMIN,
          },
          {
            email: MODERATOR_EMAIL,
            passwordHash: moderatorHash,
            displayName: 'CulesVerse Moderator',
            role: UserRole.MODERATOR,
          },
        ],
      });
      await tx.clubProfile.create({
        data: {
          id: 1,
          name: 'FC Barcelona',
          foundedYear: 1899,
          stadium: 'Spotify Camp Nou',
          summary:
            'Football club founded in Barcelona in 1899 by Joan Gamper. "Més que un club".',
        },
      });
    });
    console.log(
      `Emptied ${tables.length} tables on ${host}; kept ${ADMIN_EMAIL}, ${MODERATOR_EMAIL} and the club profile.`,
    );
  } finally {
    await prisma.$disconnect();
  }
}

main().catch((err) => {
  console.error((err as Error).message);
  process.exitCode = 1;
});
