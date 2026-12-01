import { Injectable } from '@nestjs/common';
import { PublishStatus } from '@prisma/client';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';
import {
  buildStatLines,
  hasStarted,
  sideOf,
  splitLineup,
} from './match.mapper.js';

/**
 * The sections of the match page: statistics, events, lineups and highlights.
 * Sections that come from the data provider answer with "available" (like contract C-03),
 * so the app can show "not available" instead of an empty or zero-filled section (FR-06, FR-08).
 */
@Injectable()
export class MatchSectionsService {
  constructor(private readonly prisma: PrismaService) {}

  /** FR-06, contract C-03. */
  async statistics(matchId: string) {
    const match = await this.findMatch(matchId);
    // Before kick-off there are no statistics, whatever is stored.
    if (!hasStarted(match.status)) {
      return { matchId, available: false, statistics: [] };
    }
    const rows = await this.prisma.matchStatistic.findMany({
      where: { matchId },
      select: { teamId: true, statType: true, value: true },
    });
    const statistics = buildStatLines(rows, match.homeTeamId, match.awayTeamId);
    return { matchId, available: statistics.length > 0, statistics };
  }

  /** FR-08: the event timeline in match order (minute, then stoppage-time minute). */
  async events(matchId: string) {
    const match = await this.findMatch(matchId);
    const rows = await this.prisma.matchEvent.findMany({
      where: { matchId },
      orderBy: [
        { minute: 'asc' },
        { extraMinute: { sort: 'asc', nulls: 'first' } }, // 90' comes before 90+3'
        { id: 'asc' },
      ],
    });
    const events = rows.map((e) => ({
      id: e.id,
      minute: e.minute,
      extraMinute: e.extraMinute,
      type: e.type,
      side: sideOf(e.teamId, match.homeTeamId),
      teamId: e.teamId,
      playerName: e.playerName,
      detail: e.detail,
    }));
    return { matchId, available: events.length > 0, events };
  }

  /** FR-08: starters and substitutes per team, with the formation when supplied. */
  async lineups(matchId: string) {
    const match = await this.findMatch(matchId);
    const rows = await this.prisma.lineup.findMany({
      where: { matchId },
      include: {
        team: { select: { id: true, name: true, crestUrl: true } },
        players: true,
      },
    });
    const lineups = rows
      .map((l) => ({
        side: sideOf(l.teamId, match.homeTeamId),
        team: l.team,
        formation: l.formation,
        ...splitLineup(l.players),
      }))
      .sort(
        (a, b) => (a.side === 'HOME' ? -1 : 1) - (b.side === 'HOME' ? -1 : 1),
      ); // home team first
    return { matchId, available: lineups.length > 0, lineups };
  }

  /**
   * FR-07: the published highlights of the match, oldest first.
   * A plain list, so it uses the usual { items, nextCursor } shape; a match has only a few.
   */
  async highlights(matchId: string) {
    await this.findMatch(matchId);
    const items = await this.prisma.highlight.findMany({
      where: { matchId, status: PublishStatus.PUBLISHED },
      orderBy: [{ publishedAt: { sort: 'asc', nulls: 'last' } }, { id: 'asc' }],
      select: {
        id: true,
        title: true,
        description: true,
        sourceName: true,
        videoUrl: true,
        playableInApp: true,
        thumbnailUrl: true,
        durationSec: true,
        publishedAt: true,
      },
    });
    return { items, nextCursor: null };
  }

  /** Every section answers 404 when the match itself does not exist. */
  private async findMatch(matchId: string) {
    const match = await this.prisma.match.findUnique({
      where: { id: matchId },
      select: { status: true, homeTeamId: true, awayTeamId: true },
    });
    if (!match) throw AppException.notFound('Match');
    return match;
  }
}
