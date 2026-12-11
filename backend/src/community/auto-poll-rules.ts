import { EventType, MatchStatus } from '@prisma/client';

/**
 * Pure rules of the polls made by the community job (change log D-06), unit tested in
 * auto-poll-rules.spec.ts. No database access, so every case is easy to check.
 */

const DAY_MS = 24 * 60 * 60 * 1000;

/** A prediction poll opens this long before kick-off (the next week's matches)... */
export const PREDICTION_LEAD_MS = 7 * DAY_MS;
/** ...and the player-of-the-match poll stays open until this long after kick-off. */
export const MOTM_OPEN_MS = 3 * DAY_MS;
/** At most this many players in a player-of-the-match poll. */
export const MOTM_MAX_OPTIONS = 8;

interface MatchTeams {
  homeTeam: { name: string };
  awayTeam: { name: string };
}

/** Does this match get a prediction poll now? Scheduled and kicking off within the lead time. */
export function wantsPrediction(
  m: { status: MatchStatus; kickoffAt: Date },
  now: Date,
): boolean {
  const untilKickoff = m.kickoffAt.getTime() - now.getTime();
  return (
    m.status === MatchStatus.SCHEDULED &&
    untilKickoff > 0 &&
    untilKickoff <= PREDICTION_LEAD_MS
  );
}

/** "Villarreal CF vs FC Barcelona: who wins?" with home win / draw / away win. */
export function predictionPoll(m: MatchTeams) {
  return {
    question: `${m.homeTeam.name} vs ${m.awayTeam.name}: who wins?`,
    options: [`${m.homeTeam.name} win`, 'Draw', `${m.awayTeam.name} win`],
  };
}

/**
 * What happens to an open prediction poll when its match changes:
 * - a new kick-off time moves the closing time with it;
 * - a postponed or cancelled match closes the poll (its results stay visible).
 * null = nothing to change.
 */
export function predictionUpdate(
  poll: { closesAt: Date | null },
  m: { status: MatchStatus; kickoffAt: Date },
): { closesAt: Date } | { close: true } | null {
  if (
    m.status === MatchStatus.POSTPONED ||
    m.status === MatchStatus.CANCELLED
  ) {
    return { close: true };
  }
  if (
    m.status === MatchStatus.SCHEDULED &&
    poll.closesAt?.getTime() !== m.kickoffAt.getTime()
  ) {
    return { closesAt: m.kickoffAt };
  }
  return null;
}

/** Does this match get a player-of-the-match poll now? Finished, and still inside the window. */
export function wantsMotm(
  m: { status: MatchStatus; kickoffAt: Date },
  now: Date,
): boolean {
  return (
    m.status === MatchStatus.FINISHED &&
    motmClosesAt(m.kickoffAt).getTime() > now.getTime()
  );
}

export const motmClosesAt = (kickoffAt: Date) =>
  new Date(kickoffAt.getTime() + MOTM_OPEN_MS);

export function motmQuestion(
  m: MatchTeams & { homeScore: number | null; awayScore: number | null },
) {
  const score =
    m.homeScore !== null && m.awayScore !== null
      ? ` ${m.homeScore}–${m.awayScore} `
      : ' vs ';
  return `Player of the match: ${m.homeTeam.name}${score}${m.awayTeam.name}`;
}

export interface LineupEntry {
  playerName: string;
  /** "G", "D", "M" or "F" from the provider; anything else sorts last */
  position: string | null;
  isStarter: boolean;
}

const SCORING: ReadonlySet<EventType> = new Set([
  EventType.GOAL,
  EventType.PENALTY_GOAL,
]);
const POSITION_ORDER = ['F', 'M', 'D', 'G'];

/**
 * The options of a player-of-the-match poll, from our club's lineup and goal events:
 * 1. our scorers first (most goals first, then the first goal), if they are in the lineup;
 * 2. then the other starters, forwards to goalkeeper (in the given order within a line);
 * at most MOTM_MAX_OPTIONS names, no duplicates. Own goals do not count.
 */
export function motmOptions(
  lineup: LineupEntry[],
  goals: { playerName: string | null; type: EventType; minute: number }[],
): string[] {
  const inLineup = new Set(lineup.map((p) => p.playerName));
  const tally = new Map<string, { goals: number; first: number }>();
  for (const g of goals) {
    if (!g.playerName || !SCORING.has(g.type) || !inLineup.has(g.playerName))
      continue;
    const t = tally.get(g.playerName) ?? { goals: 0, first: g.minute };
    tally.set(g.playerName, {
      goals: t.goals + 1,
      first: Math.min(t.first, g.minute),
    });
  }
  const scorers = [...tally.entries()]
    .sort(([, a], [, b]) => b.goals - a.goals || a.first - b.first)
    .map(([name]) => name);

  const rank = (p: LineupEntry) => {
    const i = POSITION_ORDER.indexOf(p.position ?? '');
    return i === -1 ? POSITION_ORDER.length : i;
  };
  const starters = lineup
    .map((p, i) => ({ p, i }))
    .filter(({ p }) => p.isStarter)
    .sort((a, b) => rank(a.p) - rank(b.p) || a.i - b.i)
    .map(({ p }) => p.playerName);

  return [...new Set([...scorers, ...starters])].slice(0, MOTM_MAX_OPTIONS);
}
