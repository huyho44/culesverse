/**
 * Loads the club history (prisma/club-history.ts: milestones, trophies, legends) into a database
 * that already has data, e.g. production. Unlike prisma/seed.ts it deletes nothing and changes
 * nothing: entries already there (same category and title) are skipped, so it is safe to run again.
 *
 *   node prisma/load-club-history.ts --dry-run              (counts only, writes nothing)
 *   node prisma/load-club-history.ts
 *   node prisma/load-club-history.ts --admin=other@club.com (creator of the entries)
 *
 * Needs DATABASE_URL. The entries are published and recorded as created by the administrator
 * account (default admin@culesverse.local, the account reset-production.ts keeps).
 */
import { PrismaClient, PublishStatus, UserRole } from '@prisma/client';
import { loadClubHistory } from './club-history.ts';

const DEFAULT_ADMIN = 'admin@culesverse.local';

/** "--name=value" from the command line, or undefined. */
function option(name: string): string | undefined {
  const prefix = `--${name}=`;
  return process.argv.find((a) => a.startsWith(prefix))?.slice(prefix.length);
}

async function main() {
  const databaseUrl = process.env.DATABASE_URL;
  if (!databaseUrl) throw new Error('Set DATABASE_URL.');
  const dryRun = process.argv.includes('--dry-run');
  const adminEmail = option('admin') ?? DEFAULT_ADMIN;

  const prisma = new PrismaClient();
  try {
    const admin = await prisma.user.findUnique({
      where: { email: adminEmail },
      select: { id: true, role: true },
    });
    if (!admin || admin.role !== UserRole.ADMIN) {
      throw new Error(`${adminEmail} is not an administrator account.`);
    }

    const host = new URL(databaseUrl).hostname;
    const { added, skipped } = await loadClubHistory(prisma, admin.id, dryRun);
    const total = await prisma.historyEntry.count({
      where: { status: PublishStatus.PUBLISHED },
    });
    console.log(
      `${dryRun ? '[dry run] would add' : 'Added'} ${added} history entries on ${host}, ` +
        `skipped ${skipped} already there. Published entries now: ${total}.`,
    );
  } finally {
    await prisma.$disconnect();
  }
}

main().catch((e: unknown) => {
  console.error(e instanceof Error ? e.message : e);
  process.exit(1);
});
