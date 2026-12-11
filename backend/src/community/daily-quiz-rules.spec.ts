import { QuizDifficulty } from '@prisma/client';
import {
  BankCandidate,
  DAILY_SIZE,
  pickDailyQuestions,
  shuffle,
  validateQuestionOptions,
} from './daily-quiz-rules.js';

const { EASY, MEDIUM, HARD } = QuizDifficulty;

/** Repeatable "random" numbers for the tests. */
function seededRng(seed = 1) {
  let x = seed;
  return () => {
    x = (x * 16807) % 2147483647;
    return (x - 1) / 2147483646;
  };
}

const day = (d: number) => new Date(Date.UTC(2026, 11, d));
const q = (
  id: string,
  difficulty: QuizDifficulty,
  lastUsedOn: Date | null = null,
): BankCandidate => ({ id, difficulty, lastUsedOn });

describe('pickDailyQuestions', () => {
  it('picks 2 easy, 2 medium and 1 hard, in that order', () => {
    const bank = [
      q('h1', HARD),
      q('e1', EASY),
      q('m1', MEDIUM),
      q('e2', EASY),
      q('m2', MEDIUM),
      q('h2', HARD),
      q('e3', EASY),
    ];
    const ids = pickDailyQuestions(bank, seededRng());
    expect(ids).toHaveLength(DAILY_SIZE);
    expect(ids.slice(0, 2).every((id) => id.startsWith('e'))).toBe(true);
    expect(ids.slice(2, 4).every((id) => id.startsWith('m'))).toBe(true);
    expect(ids[4].startsWith('h')).toBe(true);
  });

  it('takes never-used questions first, then the least recently used', () => {
    const bank = [
      q('e-old', EASY, day(1)),
      q('e-new', EASY, null),
      q('e-recent', EASY, day(9)),
      q('m1', MEDIUM),
      q('m2', MEDIUM),
      q('h1', HARD),
    ];
    const ids = pickDailyQuestions(bank, seededRng());
    expect(ids.slice(0, 2)).toEqual(['e-new', 'e-old']);
    expect(ids).not.toContain('e-recent');
  });

  it('makes up a missing difficulty with other questions', () => {
    const bank = [
      q('e1', EASY),
      q('e2', EASY),
      q('e3', EASY),
      q('e4', EASY),
      q('m1', MEDIUM),
    ];
    const ids = pickDailyQuestions(bank, seededRng());
    expect(ids).toHaveLength(5);
    expect(new Set(ids).size).toBe(5);
  });

  it('returns the whole bank when it is smaller than a quiz, and nothing when empty', () => {
    expect(
      pickDailyQuestions([q('e1', EASY), q('h1', HARD)], seededRng()).sort(),
    ).toEqual(['e1', 'h1']);
    expect(pickDailyQuestions([], seededRng())).toEqual([]);
  });

  it('goes through the whole bank before repeating a question', () => {
    // 10 questions, 5 a day: two days use all 10 once.
    let bank = [
      ...['e1', 'e2', 'e3', 'e4'].map((id) => q(id, EASY)),
      ...['m1', 'm2', 'm3', 'm4'].map((id) => q(id, MEDIUM)),
      ...['h1', 'h2'].map((id) => q(id, HARD)),
    ];
    const rng = seededRng(7);
    const first = pickDailyQuestions(bank, rng);
    bank = bank.map((c) =>
      first.includes(c.id) ? { ...c, lastUsedOn: day(1) } : c,
    );
    const second = pickDailyQuestions(bank, rng);
    expect(new Set([...first, ...second]).size).toBe(10);
  });
});

describe('shuffle', () => {
  it('keeps every item and does not change the input', () => {
    const input = [1, 2, 3, 4, 5];
    const out = shuffle(input, seededRng(3));
    expect([...out].sort((a, b) => a - b)).toEqual(input);
    expect(input).toEqual([1, 2, 3, 4, 5]);
  });
});

describe('validateQuestionOptions (FR-27)', () => {
  it('accepts exactly one correct option', () => {
    expect(
      validateQuestionOptions([{ isCorrect: true }, { isCorrect: false }]),
    ).toEqual([]);
  });

  it('rejects no correct option or two of them', () => {
    const error = [{ field: 'options', issue: 'ONE_CORRECT_ANSWER' }];
    expect(
      validateQuestionOptions([{ isCorrect: false }, { isCorrect: false }]),
    ).toEqual(error);
    expect(
      validateQuestionOptions([{ isCorrect: true }, { isCorrect: true }]),
    ).toEqual(error);
  });
});
