import { EventType, MatchStatus } from '@prisma/client';
import {
  mapEventType,
  mapStatus,
  parseCompetitionRef,
  parseStatValue,
  RawFixture,
  toEvents,
  toFixture,
  toLineups,
  toStandings,
  toStatistics,
} from './api-football.mapper.js';

/** Shape of GET /fixtures?id=... (API-Football v3), trimmed to the fields we read. */
const raw: RawFixture = {
  fixture: {
    id: 1208021,
    date: '2024-10-26T19:00:00+00:00',
    status: { short: 'FT' },
    venue: { name: 'Estadio Santiago Bernabéu' },
  },
  league: { id: 140, name: 'La Liga', season: 2024 },
  teams: {
    home: {
      id: 541,
      name: 'Real Madrid',
      logo: 'https://media.api-sports.io/football/teams/541.png',
    },
    away: {
      id: 529,
      name: 'Barcelona',
      logo: 'https://media.api-sports.io/football/teams/529.png',
    },
  },
  goals: { home: 0, away: 4 },
  events: [
    {
      time: { elapsed: 54, extra: null },
      team: { id: 529 },
      player: { name: 'R. Lewandowski' },
      assist: { name: 'M. Casadó' },
      type: 'Goal',
      detail: 'Normal Goal',
    },
    {
      time: { elapsed: 90, extra: 2 },
      team: { id: 541 },
      player: { name: 'K. Mbappé' },
      assist: { name: null },
      type: 'Goal',
      detail: 'Missed Penalty',
    },
    {
      time: { elapsed: 60, extra: null },
      team: { id: 529 },
      player: { name: 'Gavi' },
      assist: { name: 'Pedri' },
      type: 'subst',
      detail: 'Substitution 1',
    },
    {
      time: { elapsed: 75, extra: null },
      team: { id: 541 },
      player: { name: 'D. Carvajal' },
      assist: null,
      type: 'Card',
      detail: 'Second Yellow card',
    },
  ],
  lineups: [
    {
      team: { id: 529 },
      formation: '4-2-3-1',
      startXI: [{ player: { name: 'I. Peña', number: 13, pos: 'G' } }],
      substitutes: [{ player: { name: 'Pau Víctor', number: 18, pos: null } }],
    },
  ],
  statistics: [
    {
      team: { id: 541 },
      statistics: [
        { type: 'Ball Possession', value: '62%' },
        { type: 'Corner Kicks', value: null }, // not supplied -> no row
        { type: 'Red Cards', value: 0 }, // a real zero is kept
        { type: 'Goalkeeper Saves', value: 3 }, // a label we do not store
      ],
    },
    {
      team: { id: 529 },
      statistics: [{ type: 'expected_goals', value: '3.11' }],
    },
  ],
};

describe('mapStatus', () => {
  it('maps API-Football codes to our statuses', () => {
    expect(mapStatus('NS')).toBe(MatchStatus.SCHEDULED);
    expect(mapStatus('HT')).toBe(MatchStatus.LIVE);
    expect(mapStatus('PEN')).toBe(MatchStatus.FINISHED);
    expect(mapStatus('PST')).toBe(MatchStatus.POSTPONED);
    expect(mapStatus('ABD')).toBe(MatchStatus.CANCELLED);
    expect(mapStatus('???')).toBe(MatchStatus.SCHEDULED);
  });
});

describe('toFixture', () => {
  it('normalises the fixture and keys the competition by league and season', () => {
    const f = toFixture(raw);
    expect(f).toMatchObject({
      ref: '1208021',
      competition: { ref: '140:2024', name: 'La Liga', season: '2024' },
      home: { ref: '541', name: 'Real Madrid' },
      away: { ref: '529', name: 'Barcelona' },
      status: MatchStatus.FINISHED,
      homeScore: 0,
      awayScore: 4,
      stadium: 'Estadio Santiago Bernabéu',
    });
    expect(f.kickoffAt.toISOString()).toBe('2024-10-26T19:00:00.000Z'); // stored in UTC (NFR-04)
    expect(parseCompetitionRef(f.competition.ref)).toEqual({
      league: '140',
      season: '2024',
    });
  });

  it('keeps a missing score as null, never 0 (FR-05)', () => {
    const f = toFixture({ ...raw, goals: { home: null, away: null } });
    expect(f.homeScore).toBeNull();
    expect(f.awayScore).toBeNull();
  });
});

describe('statistics (FR-06: not supplied = no row, never 0)', () => {
  it('parses percentages and decimals', () => {
    expect(parseStatValue('62%')).toBe(62);
    expect(parseStatValue('3.11')).toBe(3.11);
    expect(parseStatValue(null)).toBeNull();
    expect(parseStatValue('n/a')).toBeNull();
  });

  it('keeps supplied values (zero included) and drops missing or unknown ones', () => {
    expect(toStatistics(raw.statistics!)).toEqual([
      { teamRef: '541', statType: 'POSSESSION', value: 62 },
      { teamRef: '541', statType: 'RED_CARDS', value: 0 },
      { teamRef: '529', statType: 'EXPECTED_GOALS', value: 3.11 },
    ]);
  });
});

describe('events', () => {
  it('maps goal and card details', () => {
    expect(mapEventType('Goal', 'Own Goal')).toBe(EventType.OWN_GOAL);
    expect(mapEventType('Goal', 'Penalty')).toBe(EventType.PENALTY_GOAL);
    expect(mapEventType('Card', 'Yellow Card')).toBe(EventType.YELLOW_CARD);
    expect(mapEventType('Card', 'Second Yellow card')).toBe(EventType.RED_CARD);
    expect(mapEventType('Var', 'Goal cancelled')).toBe(EventType.VAR);
  });

  it('skips a missed penalty and describes assists and substitutions', () => {
    expect(toEvents(raw.events!)).toEqual([
      {
        teamRef: '529',
        minute: 54,
        extraMinute: null,
        type: EventType.GOAL,
        playerName: 'R. Lewandowski',
        detail: 'Assist: M. Casadó',
      },
      {
        teamRef: '529',
        minute: 60,
        extraMinute: null,
        type: EventType.SUBSTITUTION,
        playerName: 'Gavi',
        detail: 'On: Pedri',
      },
      {
        teamRef: '541',
        minute: 75,
        extraMinute: null,
        type: EventType.RED_CARD,
        playerName: 'D. Carvajal',
        detail: 'Second Yellow card',
      },
    ]);
  });
});

describe('lineups (FR-08: starters vs substitutes)', () => {
  it('marks starters and keeps a missing position as null', () => {
    expect(toLineups(raw.lineups!)).toEqual([
      {
        teamRef: '529',
        formation: '4-2-3-1',
        players: [
          {
            playerName: 'I. Peña',
            shirtNumber: 13,
            position: 'G',
            isStarter: true,
          },
          {
            playerName: 'Pau Víctor',
            shirtNumber: 18,
            position: null,
            isStarter: false,
          },
        ],
      },
    ]);
  });
});

describe('toStandings', () => {
  it('reads the first group of the table', () => {
    const rows = toStandings([
      [
        {
          rank: 1,
          team: { id: 529, name: 'Barcelona', logo: null },
          points: 88,
          all: {
            played: 38,
            win: 28,
            draw: 4,
            lose: 6,
            goals: { for: 102, against: 39 },
          },
        },
      ],
    ]);
    expect(rows).toEqual([
      {
        team: { ref: '529', name: 'Barcelona', crestUrl: null },
        position: 1,
        played: 38,
        won: 28,
        drawn: 4,
        lost: 6,
        goalsFor: 102,
        goalsAgainst: 39,
        points: 88,
      },
    ]);
  });

  it('returns an empty table for a cup without standings', () => {
    expect(toStandings(undefined)).toEqual([]);
    expect(toStandings([])).toEqual([]);
  });
});
