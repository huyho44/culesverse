import {
  PrismaClient,
  PublishStatus,
  HistoryCategory,
  UserRole,
} from '@prisma/client';
import bcrypt from 'bcryptjs';
import type { Prisma } from '@prisma/client';

const prisma = new PrismaClient();

/** Today's calendar date in Vietnam (UTC+7), stored as midnight UTC (a PostgreSQL DATE). */
function vnDate(offsetDays = 0): Date {
  const vnNow = new Date(Date.now() + 7 * 60 * 60 * 1000);
  return new Date(
    Date.UTC(
      vnNow.getUTCFullYear(),
      vnNow.getUTCMonth(),
      vnNow.getUTCDate() + offsetDays,
    ),
  );
}

async function seedStaff() {
  const password = process.env.SEED_ADMIN_PASSWORD;
  if (!password || password.length < 8) {
    throw new Error(
      'Set SEED_ADMIN_PASSWORD (at least 8 characters) in .env before seeding.',
    );
  }
  const passwordHash = await bcrypt.hash(password, 12);

  const admin = await prisma.user.upsert({
    where: { email: 'admin@culesverse.local' },
    update: { passwordHash, role: UserRole.ADMIN },
    create: {
      email: 'admin@culesverse.local',
      passwordHash,
      displayName: 'CulesVerse Admin',
      role: UserRole.ADMIN,
    },
  });
  await prisma.user.upsert({
    where: { email: 'moderator@culesverse.local' },
    update: { passwordHash, role: UserRole.MODERATOR },
    create: {
      email: 'moderator@culesverse.local',
      passwordHash,
      displayName: 'CulesVerse Mod',
      role: UserRole.MODERATOR,
    },
  });
  return admin;
}

async function seedContent(adminId: string) {
  // Children first is not needed here: quizzes/questions/options/attempts cascade from stories.
  await prisma.story.deleteMany();
  await prisma.newsItem.deleteMany();
  await prisma.historyEntry.deleteMany();

  await prisma.clubProfile.upsert({
    where: { id: 1 },
    update: {},
    create: {
      id: 1,
      name: 'FC Barcelona',
      foundedYear: 1899,
      stadium: 'Spotify Camp Nou',
      summary:
        'Football club founded in Barcelona in 1899 by Joan Gamper. "Més que un club".',
    },
  });

  // 23 published news items (more than one page of 20), plus one DRAFT and one WITHDRAWN
  // that must never appear in the public feed.
  const now = Date.now();
  const news: Prisma.NewsItemCreateManyInput[] = Array.from(
    { length: 23 },
    (_, i) => ({
      title: `Sample club news #${i + 1}`,
      summary: `Short summary of sample news item ${i + 1}.`,
      body: `Full text of sample news item ${i + 1}. Development data only.`,
      publisher: i % 3 === 0 ? 'FC Barcelona' : 'Sample Sports Daily',
      sourceUrl: `https://example.com/news/${i + 1}`,
      publishedAt: new Date(now - i * 6 * 60 * 60 * 1000), // one every 6 hours, newest first
      isOfficial: i % 3 === 0,
      status: PublishStatus.PUBLISHED,
      createdById: adminId,
    }),
  );
  news.push(
    {
      ...news[0],
      title: 'Undated news without publisher',
      publisher: null,
      publishedAt: null,
      isOfficial: false,
    },
    {
      ...news[0],
      title: 'Draft news (must be hidden)',
      status: PublishStatus.DRAFT,
      publishedAt: new Date(now),
    },
    {
      ...news[0],
      title: 'Withdrawn news (must be hidden)',
      status: PublishStatus.WITHDRAWN,
      publishedAt: new Date(now),
    },
  );
  await prisma.newsItem.createMany({ data: news });

  await prisma.historyEntry.createMany({
    data: [
      {
        category: HistoryCategory.MILESTONE,
        title: 'Club founded',
        periodLabel: '1899',
        eventDate: new Date('1899-11-29'),
        description:
          'Joan Gamper and a group of footballers found FC Barcelona.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.MILESTONE,
        title: 'Camp Nou opens',
        periodLabel: '1957',
        eventDate: new Date('1957-09-24'),
        description: 'The club moves to its new stadium, the Camp Nou.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.TROPHY,
        title: 'First European Cup',
        periodLabel: '1992',
        eventDate: new Date('1992-05-20'),
        description: 'Barça win their first European Cup at Wembley.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.TROPHY,
        title: 'The sextuple',
        periodLabel: '2009',
        eventDate: null,
        description: 'Six trophies in one calendar year.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.LEGEND,
        title: 'Johan Cruyff',
        periodLabel: '1973–1978, 1988–1996',
        eventDate: null,
        description:
          'Player and later coach who shaped the club’s style of play.',
        source: 'FC Barcelona official history',
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
      },
      {
        category: HistoryCategory.LEGEND,
        title: 'Draft legend (must be hidden)',
        description: 'Not published yet.',
        source: 'FC Barcelona official history',
        status: PublishStatus.DRAFT,
        createdById: adminId,
      },
    ],
  });

  // Stories: yesterday and today are visible, tomorrow is published but not yet due.
  const stories = [
    { offset: -1, title: 'Yesterday’s story: La Masia' },
    { offset: 0, title: 'Today’s story: Kubala and Les Corts' },
    { offset: 1, title: 'Tomorrow’s story (must be hidden until tomorrow)' },
  ];
  for (const s of stories) {
    await prisma.story.create({
      data: {
        title: s.title,
        body: `Story text for "${s.title}". Development data only.`,
        publishDate: vnDate(s.offset),
        status: PublishStatus.PUBLISHED,
        createdById: adminId,
        quiz: {
          create: {
            questions: {
              create: [1, 2, 3].map((n) => ({
                prompt: `Question ${n} about "${s.title}"?`,
                sortOrder: n,
                options: {
                  create: [
                    { label: 'Correct answer', isCorrect: true },
                    { label: 'Wrong answer A', isCorrect: false },
                    { label: 'Wrong answer B', isCorrect: false },
                  ],
                },
              })),
            },
          },
        },
      },
    });
  }
}

async function main() {
  const admin = await seedStaff();
  await seedContent(admin.id);
  // Phase 4.2 adds seedMatches(), phase 4.3 adds seedVenues().
  console.log('Seed done.');
}

main()
  .catch((err) => {
    console.error(err);
    process.exitCode = 1;
  })
  .finally(() => prisma.$disconnect());
