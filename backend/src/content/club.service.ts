import { Injectable } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import {
  ClubProfile,
  HistoryEntry,
  PlayerSeasonStat,
  Prisma,
  PublishStatus,
  Transfer,
} from '@prisma/client';
import { toDateOnly } from '../common/dates.js';
import { AppException } from '../common/errors/app.exception.js';
import { decodeCursor, Page, toPage } from '../common/pagination/pagination.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  ageOn,
  CompetitionNumbers,
  LEADER_METRICS,
  leadersBy,
  POSITION_ORDER,
  seasonTotals,
} from './club-stats.js';
import { HistoryQueryDto } from './dto/history-query.dto.js';
import { TransferQueryDto } from './dto/transfer-query.dto.js';

/** API shape of a history entry: no status / createdBy, eventDate as "YYYY-MM-DD". */
function toHistoryDto(e: HistoryEntry) {
  return {
    id: e.id,
    category: e.category,
    title: e.title,
    periodLabel: e.periodLabel,
    eventDate: toDateOnly(e.eventDate),
    description: e.description,
    imageUrl: e.imageUrl,
    source: e.source,
  };
}

/**
 * GET /club: the FR-03 fields as before, plus what the club sync adds (change log A-11).
 * The synced fields are null until the first sync; coach is null when no coach is known.
 */
function toProfileDto(c: ClubProfile) {
  return {
    id: c.id,
    name: c.name,
    foundedYear: c.foundedYear,
    stadium: c.stadium,
    summary: c.summary,
    updatedAt: c.updatedAt,
    logoUrl: c.logoUrl,
    stadiumCity: c.stadiumCity,
    stadiumCapacity: c.stadiumCapacity,
    stadiumImageUrl: c.stadiumImageUrl,
    coach: c.coachName
      ? {
          name: c.coachName,
          photoUrl: c.coachPhotoUrl,
          nationality: c.coachNationality,
          birthDate: toDateOnly(c.coachBirthDate),
          since: toDateOnly(c.coachSince),
        }
      : null,
    syncedAt: c.clubSyncedAt,
  };
}

/** Prisma returns DECIMAL as a Decimal object; the API sends a plain number (or null). */
function toNumbers(s: PlayerSeasonStat): CompetitionNumbers {
  return {
    appearances: s.appearances,
    starts: s.starts,
    minutes: s.minutes,
    goals: s.goals,
    assists: s.assists,
    yellowCards: s.yellowCards,
    redCards: s.redCards,
    rating: s.rating === null ? null : s.rating.toNumber(),
  };
}

function toTransferDto(t: Transfer) {
  return {
    id: t.id,
    playerName: t.playerName,
    playerPhotoUrl: t.playerPhotoUrl,
    date: toDateOnly(t.date),
    type: t.type,
    direction: t.direction,
    otherTeamName: t.otherTeamName,
    otherTeamLogoUrl: t.otherTeamLogoUrl,
  };
}

/** What is inside a transfer cursor: the last row's date ("YYYY-MM-DD") and id. */
type TransferCursor = { d: string; id: string };

@Injectable()
export class ClubService {
  constructor(
    private readonly prisma: PrismaService,
    private readonly config: ConfigService,
  ) {}

  /** The club profile is a single row (id = 1, enforced by a CHECK constraint). */
  async getProfile() {
    const club = await this.prisma.clubProfile.findUnique({ where: { id: 1 } });
    if (!club) throw AppException.notFound('Club profile');
    return toProfileDto(club);
  }

  /** The season shown in the Club tab: the one the sync imports (FOOTBALL_SEASON). */
  private season(): number {
    return this.config.getOrThrow<number>('FOOTBALL_SEASON');
  }

  /**
   * GET /club/squad: everything the Club tab draws in one response (change log A-11):
   * the current squad in position order with season totals, how many players per
   * position, and the season leaders (former players who scored this season included).
   */
  async getSquad() {
    const season = this.season();
    const rows = await this.prisma.player.findMany({
      where: {
        OR: [{ inSquad: true }, { stats: { some: { season } } }],
      },
      include: { stats: { where: { season } } },
    });
    const today = new Date();
    const withTotals = rows.map((p) => ({
      ...p,
      totals: seasonTotals(p.stats.map(toNumbers)),
    }));

    const squad = withTotals
      .filter((p) => p.inSquad)
      .sort(
        (a, b) =>
          POSITION_ORDER.indexOf(a.position) -
            POSITION_ORDER.indexOf(b.position) ||
          (a.shirtNumber ?? 999) - (b.shirtNumber ?? 999) ||
          a.name.localeCompare(b.name),
      );

    return {
      season,
      syncedAt: rows.reduce<Date | null>(
        (latest, p) => (latest && latest > p.syncedAt ? latest : p.syncedAt),
        null,
      ),
      positions: POSITION_ORDER.filter((pos) => pos !== null).map(
        (position) => ({
          position,
          count: squad.filter((p) => p.position === position).length,
        }),
      ),
      players: squad.map((p) => ({
        id: p.id,
        name: p.name,
        shirtNumber: p.shirtNumber,
        position: p.position,
        photoUrl: p.photoUrl,
        nationality: p.nationality,
        age: ageOn(p.birthDate, today),
        injured: p.injured,
        appearances: p.totals.appearances,
        goals: p.totals.goals,
        assists: p.totals.assists,
        rating: p.totals.rating,
      })),
      leaders: Object.fromEntries(
        LEADER_METRICS.map((metric) => [metric, leadersBy(withTotals, metric)]),
      ),
    };
  }

  /** GET /club/players/:id: bio, season totals and one row per competition. */
  async getPlayer(id: string) {
    const season = this.season();
    const player = await this.prisma.player.findUnique({
      where: { id },
      include: {
        stats: { where: { season }, orderBy: { appearances: 'desc' } },
      },
    });
    if (!player) throw AppException.notFound('Player');
    return {
      id: player.id,
      name: player.name,
      fullName: player.fullName,
      shirtNumber: player.shirtNumber,
      position: player.position,
      nationality: player.nationality,
      birthDate: toDateOnly(player.birthDate),
      age: ageOn(player.birthDate, new Date()),
      birthPlace: player.birthPlace,
      heightCm: player.heightCm,
      weightKg: player.weightKg,
      photoUrl: player.photoUrl,
      injured: player.injured,
      inSquad: player.inSquad,
      season,
      totals: seasonTotals(player.stats.map(toNumbers)),
      competitions: player.stats.map((s) => ({
        competitionName: s.competitionName,
        competitionLogoUrl: s.competitionLogoUrl,
        ...toNumbers(s),
      })),
    };
  }

  /** GET /club/transfers?direction=IN: newest first, cursor-paginated (the history has ~750 moves). */
  async listTransfers(
    query: TransferQueryDto,
  ): Promise<Page<ReturnType<typeof toTransferDto>>> {
    const after = query.cursor ? parseTransferCursor(query.cursor) : undefined;
    const rows = await this.prisma.transfer.findMany({
      where: {
        direction: query.direction, // undefined = both directions
        ...(after && {
          OR: [
            { date: { lt: after.date } },
            { date: after.date, id: { lt: after.id } },
          ] satisfies Prisma.TransferWhereInput[],
        }),
      },
      orderBy: [{ date: 'desc' }, { id: 'desc' }],
      take: query.limit + 1,
    });
    const page = toPage(rows, query.limit, (last) => ({
      d: toDateOnly(last.date),
      id: last.id,
    }));
    return {
      items: page.items.map(toTransferDto),
      nextCursor: page.nextCursor,
    };
  }

  /**
   * History is short (tens of rows), so it is returned in one response, oldest first.
   * Entries without a date come last; legends have none, so their period ("1973–1978") puts
   * them in the order in which they joined the club.
   */
  async listHistory(query: HistoryQueryDto) {
    const rows = await this.prisma.historyEntry.findMany({
      // category: undefined means "no filter" in Prisma
      where: { status: PublishStatus.PUBLISHED, category: query.category },
      orderBy: [
        { eventDate: { sort: 'asc', nulls: 'last' } },
        { periodLabel: { sort: 'asc', nulls: 'last' } },
        { title: 'asc' },
      ],
    });
    return { items: rows.map(toHistoryDto), nextCursor: null };
  }

  async getHistoryEntry(id: string) {
    const entry = await this.prisma.historyEntry.findFirst({
      where: { id, status: PublishStatus.PUBLISHED },
    });
    if (!entry) throw AppException.notFound('History entry');
    return toHistoryDto(entry);
  }
}

function parseTransferCursor(cursor: string): { date: Date; id: string } {
  const c = decodeCursor<TransferCursor>(cursor);
  const date = new Date(`${String(c.d)}T00:00:00Z`);
  if (typeof c.id !== 'string' || Number.isNaN(date.getTime())) {
    throw AppException.badRequest('Invalid cursor.', [
      { field: 'cursor', issue: 'INVALID' },
    ]);
  }
  return { date, id: c.id };
}
