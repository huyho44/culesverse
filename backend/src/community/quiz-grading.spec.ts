import { gradeQuiz, GradableQuestion } from './quiz-grading.js';

const questions: GradableQuestion[] = [
  {
    id: 'q1',
    options: [
      { id: 'q1-a', isCorrect: true },
      { id: 'q1-b', isCorrect: false },
    ],
  },
  {
    id: 'q2',
    options: [
      { id: 'q2-a', isCorrect: false },
      { id: 'q2-b', isCorrect: true },
    ],
  },
];

describe('gradeQuiz (FR-22)', () => {
  it('scores each correct answer and reveals the correct option', () => {
    const outcome = gradeQuiz(questions, [
      { questionId: 'q1', optionId: 'q1-a' },
      { questionId: 'q2', optionId: 'q2-a' },
    ]);
    expect(outcome).toEqual({
      ok: true,
      score: 1,
      total: 2,
      results: [
        {
          questionId: 'q1',
          selectedOptionId: 'q1-a',
          correctOptionId: 'q1-a',
          isCorrect: true,
        },
        {
          questionId: 'q2',
          selectedOptionId: 'q2-a',
          correctOptionId: 'q2-b',
          isCorrect: false,
        },
      ],
    });
  });

  it('accepts answers in any order but reports results in question order', () => {
    const outcome = gradeQuiz(questions, [
      { questionId: 'q2', optionId: 'q2-b' },
      { questionId: 'q1', optionId: 'q1-a' },
    ]);
    expect(outcome.ok && outcome.score).toBe(2);
    expect(outcome.ok && outcome.results.map((r) => r.questionId)).toEqual([
      'q1',
      'q2',
    ]);
  });

  it('rejects an unanswered question', () => {
    expect(
      gradeQuiz(questions, [{ questionId: 'q1', optionId: 'q1-a' }]),
    ).toEqual({
      ok: false,
      errors: [{ field: 'answers', issue: 'MISSING_ANSWER' }],
    });
  });

  it('rejects a duplicate answer, an unknown question and an option of another question', () => {
    const outcome = gradeQuiz(questions, [
      { questionId: 'q1', optionId: 'q1-a' },
      { questionId: 'q1', optionId: 'q1-b' },
      { questionId: 'zz', optionId: 'q1-a' },
      { questionId: 'q2', optionId: 'q1-a' },
    ]);
    expect(outcome).toEqual({
      ok: false,
      errors: [
        { field: 'answers.1.questionId', issue: 'DUPLICATE_ANSWER' },
        { field: 'answers.2.questionId', issue: 'UNKNOWN_QUESTION' },
        { field: 'answers.3.optionId', issue: 'INVALID_OPTION' },
      ],
    });
  });
});
