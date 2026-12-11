/**
 * Loads the daily quiz question bank (prisma/quiz-bank.ts) into a database that already has
 * data, e.g. production after prisma/reset-production.ts. Unlike prisma/seed.ts it deletes
 * nothing: questions already in the bank (same prompt) are skipped, so it is safe to run again.
 *
 *   node prisma/load-quiz-bank.ts --dry-run              (counts only, writes nothing)
 *   node prisma/load-quiz-bank.ts
 *   node prisma/load-quiz-bank.ts --admin=other@club.com (creator of the questions)
 *
 * Needs DATABASE_URL. The questions are recorded as created by the administrator account
 * (default admin@culesverse.local, the account reset-production.ts keeps).
 */
import { PrismaClient, UserRole } from '@prisma/client';
import { loadQuizBank } from './quiz-bank.ts';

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
    const { added, skipped } = await loadQuizBank(prisma, admin.id, dryRun);
    const total = await prisma.quizBankQuestion.count({
      where: { isActive: true },
    });
    console.log(
      `${dryRun ? '[dry run] would add' : 'Added'} ${added} question(s) on ${host}, ` +
        `skipped ${skipped} already there. Active questions in the bank now: ${total}.`,
    );
  } finally {
    await prisma.$disconnect();
  }
}

main().catch((e: unknown) => {
  console.error(e instanceof Error ? e.message : e);
  process.exit(1);
});
