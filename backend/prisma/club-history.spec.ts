import { HistoryCategory, PublishStatus } from '@prisma/client';
import type { PrismaClient } from '@prisma/client';
import { CLUB_HISTORY, loadClubHistory } from './club-history.ts';

describe('CLUB_HISTORY (FR-02 content)', () => {
  it('fits the database columns and names a source for every entry', () => {
    for (const e of CLUB_HISTORY) {
      expect(e.title.length, e.title).toBeLessThanOrEqual(200);
      expect(e.periodLabel.length, e.title).toBeLessThanOrEqual(50);
      expect(e.source.length, e.title).toBeLessThanOrEqual(200);
      expect(e.source.trim(), e.title).not.toBe('');
      expect(e.description.trim(), e.title).not.toBe('');
    }
  });

  it('has no duplicate (category, title): the loader uses them as the key', () => {
    const keys = CLUB_HISTORY.map((e) => `${e.category}|${e.title}`);
    expect(new Set(keys).size).toBe(keys.length);
  });

  it('gives milestones and trophies a real past date, legends a period', () => {
    for (const e of CLUB_HISTORY) {
      if (e.category === HistoryCategory.LEGEND) {
        expect(e.eventDate, e.title).toBeNull();
        expect(e.periodLabel, e.title).toMatch(/^\d{4}–\d{4}/);
        continue;
      }
      const date = new Date(`${e.eventDate}T00:00:00Z`);
      // "2025-02-30" would become 2 March: the round trip catches it.
      expect(date.toISOString().slice(0, 10), e.title).toBe(e.eventDate);
      expect(date.getTime(), e.title).toBeLessThan(Date.now());
    }
  });
});

describe('loadClubHistory', () => {
  const setup = (existing: { category: HistoryCategory; title: string }[]) => {
    const createMany = vi.fn().mockResolvedValue({ count: 0 });
    const prisma = {
      historyEntry: {
        findMany: vi.fn().mockResolvedValue(existing),
        createMany,
      },
    } as unknown as PrismaClient;
    return { prisma, createMany };
  };

  it('adds only what is missing, published, as the given administrator', async () => {
    const { prisma, createMany } = setup([CLUB_HISTORY[0]]);
    const result = await loadClubHistory(prisma, 'admin-1');

    expect(result).toEqual({ added: CLUB_HISTORY.length - 1, skipped: 1 });
    const { data } = createMany.mock.calls[0][0];
    expect(data).toHaveLength(CLUB_HISTORY.length - 1);
    expect(data[0]).toMatchObject({
      title: CLUB_HISTORY[1].title,
      eventDate: new Date(CLUB_HISTORY[1].eventDate!),
      status: PublishStatus.PUBLISHED,
      createdById: 'admin-1',
    });
  });

  it('writes nothing on a dry run, nor when everything is there', async () => {
    const empty = setup([]);
    expect(await loadClubHistory(empty.prisma, 'admin-1', true)).toEqual({
      added: CLUB_HISTORY.length,
      skipped: 0,
    });
    expect(empty.createMany).not.toHaveBeenCalled();

    const full = setup(CLUB_HISTORY);
    expect(await loadClubHistory(full.prisma, 'admin-1')).toEqual({
      added: 0,
      skipped: CLUB_HISTORY.length,
    });
    expect(full.createMany).not.toHaveBeenCalled();
  });
});
