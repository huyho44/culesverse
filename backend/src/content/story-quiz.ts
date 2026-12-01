import { ErrorDetail } from '../common/errors/app.exception.js';

/**
 * FR-27: "a quiz question without a correct answer is rejected with a validation message".
 * Each question needs exactly one correct option, because the quiz is graded by comparing
 * the chosen option with that one (community/quiz-grading.ts). Unit tested in story-quiz.spec.ts.
 */
export function validateQuiz(quiz: {
  questions: { options: { isCorrect: boolean }[] }[];
}): ErrorDetail[] {
  return quiz.questions.flatMap((q, i) => {
    const correct = q.options.filter((o) => o.isCorrect).length;
    return correct === 1
      ? []
      : [{ field: `quiz.questions.${i}.options`, issue: 'ONE_CORRECT_ANSWER' }];
  });
}
