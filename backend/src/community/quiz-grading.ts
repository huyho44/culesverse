import { ErrorDetail } from '../common/errors/app.exception.js';

/** Pure grading of a quiz attempt, unit tested in quiz-grading.spec.ts. */

export interface GradableQuestion {
  id: string;
  explanation: string | null;
  options: { id: string; isCorrect: boolean }[];
}

export interface Answer {
  questionId: string;
  optionId: string;
}

export interface QuestionResult {
  questionId: string;
  selectedOptionId: string;
  correctOptionId: string | null;
  isCorrect: boolean;
  /** FR-22: "score the submitted answers, and return any supplied explanations". */
  explanation: string | null;
}

export type GradeOutcome =
  | { ok: true; score: number; total: number; results: QuestionResult[] }
  | { ok: false; errors: ErrorDetail[] };

/**
 * FR-22: the answers are checked and scored on the server, never on the device
 * (the app never receives isCorrect before submitting).
 * Every question must be answered exactly once with one of its own options;
 * otherwise nothing is scored and the errors are returned (400 VALIDATION_FAILED).
 */
export function gradeQuiz(
  questions: GradableQuestion[],
  answers: Answer[],
): GradeOutcome {
  const errors: ErrorDetail[] = [];
  const byQuestion = new Map(questions.map((q) => [q.id, q]));
  const chosen = new Map<string, string>();

  answers.forEach((a, i) => {
    const question = byQuestion.get(a.questionId);
    if (!question) {
      errors.push({
        field: `answers.${i}.questionId`,
        issue: 'UNKNOWN_QUESTION',
      });
    } else if (chosen.has(a.questionId)) {
      errors.push({
        field: `answers.${i}.questionId`,
        issue: 'DUPLICATE_ANSWER',
      });
    } else if (!question.options.some((o) => o.id === a.optionId)) {
      errors.push({ field: `answers.${i}.optionId`, issue: 'INVALID_OPTION' });
    } else {
      chosen.set(a.questionId, a.optionId);
    }
  });

  // "An unanswered required question produces a validation message" (FR-22)
  if (errors.length === 0 && chosen.size < questions.length) {
    errors.push({ field: 'answers', issue: 'MISSING_ANSWER' });
  }
  if (errors.length > 0) return { ok: false, errors };

  const results = questions.map((q) => {
    const selectedOptionId = chosen.get(q.id)!;
    const correctOptionId = q.options.find((o) => o.isCorrect)?.id ?? null;
    return {
      questionId: q.id,
      selectedOptionId,
      correctOptionId,
      isCorrect: selectedOptionId === correctOptionId,
      explanation: q.explanation,
    };
  });
  return {
    ok: true,
    score: results.filter((r) => r.isCorrect).length,
    total: questions.length,
    results,
  };
}
