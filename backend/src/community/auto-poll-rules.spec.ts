import { EventType, MatchStatus } from '@prisma/client';
import {
  LineupEntry,
  MOTM_MAX_OPTIONS,
  motmClosesAt,
  motmOptions,
  motmQuestion,
  predictionPoll,
  predictionUpdate,
  wantsMotm,
  wantsPrediction,
} from './auto-poll-rules.js';

const now = new Date('2026-12-11T12:00:00Z');
const inDays = (d: number) => new Date(now.getTime() + d * 24 * 3600e3);
const teams = {
  homeTeam: { name: 'Villarreal CF' },
  awayTeam: { name: 'FC Barcelona' },
};

describe('prediction polls', () => {
  it('open for scheduled matches in the next 7 days only', () => {
    const scheduled = (d: number) => ({
      status: MatchStatus.SCHEDULED,
      kickoffAt: inDays(d),
    });
    expect(wantsPrediction(scheduled(3), now)).toBe(true);
    expect(wantsPrediction(scheduled(7), now)).toBe(true);
    expect(wantsPrediction(scheduled(8), now)).toBe(false);
    expect(wantsPrediction(scheduled(-0.1), now)).toBe(false);
    expect(
      wantsPrediction(
        { status: MatchStatus.POSTPONED, kickoffAt: inDays(2) },
        now,
      ),
    ).toBe(false);
  });

  it('name both teams: home win, draw, away win', () => {
    expect(predictionPoll(teams)).toEqual({
      question: 'Villarreal CF vs FC Barcelona: who wins?',
      options: ['Villarreal CF win', 'Draw', 'FC Barcelona win'],
    });
  });

  it('follow a new kick-off time, close when the match is postponed or cancelled', () => {
    const kickoff = inDays(3);
    const later = inDays(4);
    expect(
      predictionUpdate(
        { closesAt: kickoff },
        { status: MatchStatus.SCHEDULED, kickoffAt: kickoff },
      ),
    ).toBeNull();
    expect(
      predictionUpdate(
        { closesAt: kickoff },
        { status: MatchStatus.SCHEDULED, kickoffAt: later },
      ),
    ).toEqual({ closesAt: later });
    expect(
      predictionUpdate(
        { closesAt: kickoff },
        { status: MatchStatus.POSTPONED, kickoffAt: kickoff },
      ),
    ).toEqual({ close: true });
    expect(
      predictionUpdate(
        { closesAt: kickoff },
        { status: MatchStatus.CANCELLED, kickoffAt: kickoff },
      ),
    ).toEqual({ close: true });
    // Live or finished: the poll already closed at kick-off, nothing to do.
    expect(
      predictionUpdate(
        { closesAt: kickoff },
        { status: MatchStatus.LIVE, kickoffAt: inDays(-0.01) },
      ),
    ).toBeNull();
  });
});

describe('player-of-the-match polls', () => {
  it('open for finished matches until 3 days after kick-off', () => {
    const finished = (d: number) => ({
      status: MatchStatus.FINISHED,
      kickoffAt: inDays(d),
    });
    expect(wantsMotm(finished(-0.2), now)).toBe(true);
    expect(wantsMotm(finished(-2.9), now)).toBe(true);
    expect(wantsMotm(finished(-3), now)).toBe(false);
    expect(
      wantsMotm({ status: MatchStatus.LIVE, kickoffAt: inDays(-0.05) }, now),
    ).toBe(false);
    expect(motmClosesAt(inDays(-1))).toEqual(inDays(2));
  });

  it('show the score in the question when it is known', () => {
    expect(motmQuestion({ ...teams, homeScore: 0, awayScore: 2 })).toBe(
      'Player of the match: Villarreal CF 0–2 FC Barcelona',
    );
    expect(motmQuestion({ ...teams, homeScore: null, awayScore: null })).toBe(
      'Player of the match: Villarreal CF vs FC Barcelona',
    );
  });

  const lineup: LineupEntry[] = [
    { playerName: 'Joan García', position: 'G', isStarter: true },
    { playerName: 'Pau Cubarsí', position: 'D', isStarter: true },
    { playerName: 'Pedri', position: 'M', isStarter: true },
    { playerName: 'Raphinha', position: 'F', isStarter: true },
    { playerName: 'Lamine Yamal', position: 'F', isStarter: true },
    { playerName: 'Ferran Torres', position: 'F', isStarter: false },
  ];

  it('list scorers first (most goals first), then starters from forwards to goalkeeper', () => {
    const goals = [
      { playerName: 'Ferran Torres', type: EventType.GOAL, minute: 80 },
      { playerName: 'Pedri', type: EventType.GOAL, minute: 10 },
      { playerName: 'Ferran Torres', type: EventType.PENALTY_GOAL, minute: 88 },
    ];
    expect(motmOptions(lineup, goals)).toEqual([
      'Ferran Torres', // 2 goals, came off the bench
      'Pedri', // 1 goal
      'Raphinha',
      'Lamine Yamal',
      'Pau Cubarsí',
      'Joan García',
    ]);
  });

  it('ignore own goals and names that are not in the lineup', () => {
    const goals = [
      { playerName: 'Pau Cubarsí', type: EventType.OWN_GOAL, minute: 5 },
      { playerName: 'Somebody Else', type: EventType.GOAL, minute: 9 },
      { playerName: null, type: EventType.GOAL, minute: 12 },
    ];
    expect(motmOptions(lineup, goals)[0]).toBe('Raphinha');
    expect(motmOptions(lineup, goals)).not.toContain('Somebody Else');
  });

  it(`keep at most ${MOTM_MAX_OPTIONS} names, and none without a lineup`, () => {
    const eleven = Array.from({ length: 11 }, (_, i) => ({
      playerName: `Player ${i}`,
      position: 'M',
      isStarter: true,
    }));
    expect(motmOptions(eleven, [])).toHaveLength(MOTM_MAX_OPTIONS);
    expect(motmOptions([], [])).toEqual([]);
  });
});
