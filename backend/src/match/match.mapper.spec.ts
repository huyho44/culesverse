import { MatchStatus, Prisma } from '@prisma/client';
import {
  buildStatLines,
  hasStarted,
  splitLineup,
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

describe('splitLineup (FR-08)', () => {
  it('separates starters from substitutes and orders them G, D, M, F then by shirt number', () => {
    const { starters, substitutes } = splitLineup([
      { playerName: 'Forward', shirtNumber: 9, position: 'F', isStarter: true },
      {
        playerName: 'Defender B',
        shirtNumber: 4,
        position: 'D',
        isStarter: true,
      },
      { playerName: 'Keeper', shirtNumber: 1, position: 'G', isStarter: true },
      {
        playerName: 'Defender A',
        shirtNumber: 2,
        position: 'D',
        isStarter: true,
      },
      {
        playerName: 'Sub unknown',
        shirtNumber: null,
        position: null,
        isStarter: false,
      },
      {
        playerName: 'Sub mid',
        shirtNumber: 16,
        position: 'M',
        isStarter: false,
      },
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
    });
  });
});
