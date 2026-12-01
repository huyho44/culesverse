import { plainToInstance } from 'class-transformer';
import { validateSync } from 'class-validator';
import { UpdateNewsDto, UpdateStoryDto } from './dto/admin-content.dto.js';
import { validateQuiz } from './story-quiz.js';

describe('validateQuiz (FR-27: each question needs a correct answer)', () => {
  const opt = (isCorrect: boolean) => ({ isCorrect });

  it('accepts questions with exactly one correct option', () => {
    expect(
      validateQuiz({ questions: [{ options: [opt(true), opt(false)] }] }),
    ).toEqual([]);
  });

  it('rejects a question with no correct option or with two', () => {
    expect(
      validateQuiz({
        questions: [
          { options: [opt(true), opt(false)] },
          { options: [opt(false), opt(false)] },
          { options: [opt(true), opt(true)] },
        ],
      }),
    ).toEqual([
      { field: 'quiz.questions.1.options', issue: 'ONE_CORRECT_ANSWER' },
      { field: 'quiz.questions.2.options', issue: 'ONE_CORRECT_ANSWER' },
    ]);
  });
});

/** PartialType(..., { skipNullProperties: false }) in the update DTOs. */
describe('admin update DTOs', () => {
  const fields = (cls: new () => object, body: object) =>
    validateSync(plainToInstance(cls, body)).map((e) => e.property);

  it('accept a partial body and a status change', () => {
    expect(fields(UpdateNewsDto, { isOfficial: true })).toEqual([]);
    expect(fields(UpdateNewsDto, { status: 'PUBLISHED' })).toEqual([]);
  });

  it('let optional fields be cleared with null', () => {
    expect(fields(UpdateNewsDto, { summary: null, sourceUrl: null })).toEqual(
      [],
    );
  });

  it('refuse null for a required field (it would break a NOT NULL column)', () => {
    expect(fields(UpdateNewsDto, { title: null })).toEqual(['title']);
    expect(fields(UpdateStoryDto, { publishDate: null })).toEqual([
      'publishDate',
    ]);
  });

  it('check the date format of a story', () => {
    expect(fields(UpdateStoryDto, { publishDate: '2026-02-30' })).toEqual([
      'publishDate',
    ]);
    expect(fields(UpdateStoryDto, { publishDate: '02/12/2026' })).toEqual([
      'publishDate',
    ]);
    expect(fields(UpdateStoryDto, { publishDate: '2026-12-02' })).toEqual([]);
  });
});
