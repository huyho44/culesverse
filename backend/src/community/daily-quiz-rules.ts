import { QuizDifficulty } from '@prisma/client';
import { ErrorDetail } from '../common/errors/app.exception.js';

/**
 * Pure rules of the daily quiz (change log D-06), unit tested in daily-quiz-rules.spec.ts.
 * No database access, and the random source is a parameter, so tests are repeatable.
 */

/** A random number in [0, 1), like Math.random. */
export type Rng = () => number;

/** Five questions a day: two easy, two medium, one hard, shown in that order. */
export const DAILY_MIX: ReadonlyArray<[QuizDifficulty, number]> = [
  [QuizDifficulty.EASY, 2],
  [QuizDifficulty.MEDIUM, 2],
  [QuizDifficulty.HARD, 1],
];
export const DAILY_SIZE = DAILY_MIX.reduce((sum, [, n]) => sum + n, 0);

export interface BankCandidate {
  id: string;
  difficulty: QuizDifficulty;
  /** null = never used yet */
  lastUsedOn: Date | null;
}

/** Fisher–Yates shuffle into a new array. */
export function shuffle<T>(items: readonly T[], rng: Rng): T[] {
  const out = [...items];
  for (let i = out.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1));
    [out[i], out[j]] = [out[j], out[i]];
  }
  return out;
}

/**
 * Least recently used first: never-used questions, then the oldest lastUsedOn.
 * Questions used on the same day are in random order (shuffled before the stable sort),
 * so the bank is gone through completely before any question comes back.
 */
function byLeastRecentlyUsed(items: BankCandidate[], rng: Rng) {
  const time = (c: BankCandidate) => c.lastUsedOn?.getTime() ?? -Infinity;
  return shuffle(items, rng).sort((a, b) => time(a) - time(b));
}

/**
 * Picks the ids of today's questions from the active bank: DAILY_MIX per difficulty, each
 * time the least recently used. A difficulty with too few questions is made up with the
 * least recently used of the others, so a small bank still gives DAILY_SIZE questions
 * (or the whole bank when it has fewer). Order: easy first, hard last.
 */
export function pickDailyQuestions(
  bank: BankCandidate[],
  rng: Rng = Math.random,
): string[] {
  const picked: BankCandidate[] = [];
  for (const [difficulty, quota] of DAILY_MIX) {
    const candidates = bank.filter((c) => c.difficulty === difficulty);
    picked.push(...byLeastRecentlyUsed(candidates, rng).slice(0, quota));
  }
  if (picked.length < DAILY_SIZE) {
    const chosen = new Set(picked.map((c) => c.id));
    const rest = bank.filter((c) => !chosen.has(c.id));
    picked.push(
      ...byLeastRecentlyUsed(rest, rng).slice(0, DAILY_SIZE - picked.length),
    );
  }
  const rank = (d: QuizDifficulty) => DAILY_MIX.findIndex(([x]) => x === d);
  return picked
    .map((c, i) => ({ c, i }))
    .sort((a, b) => rank(a.c.difficulty) - rank(b.c.difficulty) || a.i - b.i)
    .map(({ c }) => c.id);
}

/**
 * FR-27: "a quiz question without a correct answer is rejected with a validation message".
 * Exactly one option must be correct, because grading compares the chosen option with that one.
 */
export function validateQuestionOptions(
  options: { isCorrect: boolean }[],
): ErrorDetail[] {
  const correct = options.filter((o) => o.isCorrect).length;
  return correct === 1
    ? []
    : [{ field: 'options', issue: 'ONE_CORRECT_ANSWER' }];
}
