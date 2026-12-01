import { Injectable } from '@nestjs/common';
import { AppException } from '../common/errors/app.exception.js';
import { PrismaService } from '../prisma/prisma.service.js';

/** FR-09: the standings table of a competition that includes FC Barcelona. */
@Injectable()
export class StandingsService {
  constructor(private readonly prisma: PrismaService) {}

  async get(competitionId: string) {
    const competition = await this.prisma.competition.findUnique({
      where: { id: competitionId },
      select: { id: true, name: true, season: true, hasStandings: true },
    });
    if (!competition) throw AppException.notFound('Competition');

    // Cup competitions have no table at all: answer "unavailable" without querying.
    const rows = competition.hasStandings
      ? await this.prisma.standing.findMany({
          where: { competitionId },
          orderBy: { position: 'asc' },
          include: {
            team: {
              select: { id: true, name: true, shortName: true, crestUrl: true },
            },
          },
        })
      : [];

    return {
      competition: {
        id: competition.id,
        name: competition.name,
        season: competition.season,
      },
      available: rows.length > 0,
      // The rows are refreshed together by the sync job; the newest time is the table's age.
      updatedAt:
        rows.length > 0
          ? new Date(Math.max(...rows.map((r) => r.updatedAt.getTime())))
          : null,
      rows: rows.map((r) => ({
        position: r.position,
        team: r.team,
        played: r.played,
        won: r.won,
        drawn: r.drawn,
        lost: r.lost,
        goalsFor: r.goalsFor,
        goalsAgainst: r.goalsAgainst,
        goalDifference: r.goalsFor - r.goalsAgainst,
        points: r.points,
      })),
    };
  }
}
