import { EventType, MatchStatus, Prisma } from '@prisma/client';
import {
  buildStatLines,
  goalsBySide,
  hasStarted,
  LineupPlayerRow,
  splitLineup,
  summarizeMeetings,
  toLiveMinute,
  toScore,
} from './match.mapper.js';

const HOME = 'home-team';
const AWAY = 'away-team';
const stat = (teamId: string, statType: string, value: number) => ({
  teamId,
  statType,
  value: new Prisma.Decimal(value),
});

describe('toScore (FR-05: a missing score is never shown as 0-0)', () => {
  it('returns both values when supplied, including a real 0-0', () => {
    expect(toScore(3, 1)).toEqual({ home: 3, away: 1 });
    expect(toScore(0, 0)).toEqual({ home: 0, away: 0 });
  });

  it('returns null when either value is missing', () => {
    expect(toScore(null, null)).toBeNull();
    expect(toScore(2, null)).toBeNull();
  });
});

describe('hasStarted', () => {
  it('is true only for LIVE and FINISHED matches', () => {
    expect(hasStarted(MatchStatus.LIVE)).toBe(true);
    expect(hasStarted(MatchStatus.FINISHED)).toBe(true);
    expect(hasStarted(MatchStatus.SCHEDULED)).toBe(false);
    expect(hasStarted(MatchStatus.POSTPONED)).toBe(false);
    expect(hasStarted(MatchStatus.CANCELLED)).toBe(false);
  });
});

describe('buildStatLines (FR-06, contract C-03)', () => {
  it('puts both teams side by side and keeps a supplied zero', () => {
    const lines = buildStatLines(
      [stat(HOME, 'RED_CARDS', 0), stat(AWAY, 'RED_CARDS', 1)],
      HOME,
      AWAY,
    );
    expect(lines).toEqual([{ type: 'RED_CARDS', home: 0, away: 1 }]);
  });

  it('uses null, never 0, for a value supplied for only one team', () => {
    const lines = buildStatLines([stat(AWAY, 'CORNERS', 5)], HOME, AWAY);
    expect(lines).toEqual([{ type: 'CORNERS', home: null, away: 5 }]);
  });

  it('orders known types first, then the others alphabetically', () => {
    const lines = buildStatLines(
      [
        stat(HOME, 'PASSES', 500),
        stat(HOME, 'CORNERS', 6),
        stat(HOME, 'EXPECTED_GOALS', 1.85),
        stat(HOME, 'POSSESSION', 64),
      ],
      HOME,
      AWAY,
    );
    expect(lines.map((l) => l.type)).toEqual([
      'POSSESSION',
      'CORNERS',
      'EXPECTED_GOALS',
      'PASSES',
    ]);
    expect(lines[2].home).toBe(1.85); // decimals are converted to plain numbers
  });

  it('returns an empty list when nothing was supplied', () => {
    expect(buildStatLines([], HOME, AWAY)).toEqual([]);
  });
});

const player = (
  playerName: string,
  shirtNumber: number | null,
  position: string | null,
  isStarter: boolean,
  grid: string | null = null,
): LineupPlayerRow => ({
  playerName,
  shirtNumber,
  position,
  isStarter,
  photoUrl: null,
  grid,
});

describe('splitLineup (FR-08)', () => {
  it('separates starters from substitutes and orders them G, D, M, F then by shirt number', () => {
    const { starters, substitutes } = splitLineup([
      player('Forward', 9, 'F', true),
      player('Defender B', 4, 'D', true),
      player('Keeper', 1, 'G', true, '1:1'),
      player('Defender A', 2, 'D', true),
      player('Sub unknown', null, null, false),
      player('Sub mid', 16, 'M', false),
    ]);
    expect(starters.map((p) => p.playerName)).toEqual([
      'Keeper',
      'Defender A',
      'Defender B',
      'Forward',
    ]);
    expect(substitutes.map((p) => p.playerName)).toEqual([
      'Sub mid',
      'Sub unknown',
    ]);
    expect(starters[0]).toEqual({
      playerName: 'Keeper',
      shirtNumber: 1,
      position: 'G',
      photoUrl: null,
      grid: '1:1', // D-05: the place on the pitch graphic
    });
  });
});

describe('toLiveMinute (D-05: the clock on a live match card)', () => {
  it("gives the minute and the stoppage time of a live match (67', 45+2')", () => {
    expect(toLiveMinute(MatchStatus.LIVE, 67, null)).toEqual({
      elapsed: 67,
      extra: null,
    });
    expect(toLiveMinute(MatchStatus.LIVE, 45, 2)).toEqual({
      elapsed: 45,
      extra: 2,
    });
  });

  it('is null when the match is not live or the minute was not supplied', () => {
    expect(toLiveMinute(MatchStatus.FINISHED, 90, null)).toBeNull();
    expect(toLiveMinute(MatchStatus.SCHEDULED, null, null)).toBeNull();
    expect(toLiveMinute(MatchStatus.LIVE, null, null)).toBeNull();
  });
});

describe('goalsBySide (D-05: scorers in the match header)', () => {
  const goal = (
    teamId: string,
    minute: number,
    type: EventType = EventType.GOAL,
    playerName = `Player ${minute}`,
    extraMinute: number | null = null,
  ) => ({ teamId, minute, extraMinute, type, playerName });

  it('lists goals and penalties under their team in match order, and ignores other events', () => {
    const goals = goalsBySide(
      [
        goal(HOME, 90, EventType.GOAL, 'Late', 3),
        goal(HOME, 12),
        goal(AWAY, 51, EventType.PENALTY_GOAL),
        goal(HOME, 30, EventType.YELLOW_CARD),
        goal(HOME, 90, EventType.GOAL, 'On time'),
      ],
      HOME,
      { home: 3, away: 1 },
    );
    expect(goals.home.map((g) => g.playerName)).toEqual([
      'Player 12',
      'On time', // 90' before 90+3'
      'Late',
    ]);
    expect(goals.away).toEqual([
      {
        playerName: 'Player 51',
        minute: 51,
        extraMinute: null,
        type: EventType.PENALTY_GOAL,
      },
    ]);
  });

  it('keeps an own goal under the team it was filed for when that agrees with the score', () => {
    const goals = goalsBySide(
      [goal(HOME, 10), goal(HOME, 20, EventType.OWN_GOAL, 'Defender')],
      HOME,
      { home: 2, away: 0 },
    );
    expect(goals.home).toHaveLength(2);
    expect(goals.away).toHaveLength(0);
  });

  it("moves an own goal filed under the scorer's team to the team it counts for", () => {
    const goals = goalsBySide(
      [goal(HOME, 10), goal(AWAY, 20, EventType.OWN_GOAL, 'Defender')],
      HOME,
      { home: 2, away: 0 },
    );
    expect(goals.home.map((g) => g.playerName)).toEqual([
      'Player 10',
      'Defender',
    ]);
    expect(goals.away).toEqual([]);
  });

  it('keeps the events as filed when no reading agrees with the score (or there is no score)', () => {
    const events = [goal(AWAY, 20, EventType.OWN_GOAL)];
    expect(goalsBySide(events, HOME, { home: 3, away: 3 }).away).toHaveLength(
      1,
    );
    expect(goalsBySide(events, HOME, null).away).toHaveLength(1);
  });
});

describe('summarizeMeetings (D-05: H2H summary)', () => {
  it("counts wins for this match's home team wherever the meeting was played", () => {
    const summary = summarizeMeetings(
      [
        { homeTeamId: HOME, homeScore: 2, awayScore: 1 }, // home team won at home
        { homeTeamId: AWAY, homeScore: 1, awayScore: 2 }, // home team won away
        { homeTeamId: AWAY, homeScore: 3, awayScore: 0 }, // away team won at home
        { homeTeamId: HOME, homeScore: 1, awayScore: 1 }, // draw (even if decided on penalties)
      ],
      HOME,
    );
    expect(summary).toEqual({ played: 4, homeWins: 2, draws: 1, awayWins: 1 });
  });

  it('is all zeros without meetings', () => {
    expect(summarizeMeetings([], HOME)).toEqual({
      played: 0,
      homeWins: 0,
      draws: 0,
      awayWins: 0,
    });
  });
});
