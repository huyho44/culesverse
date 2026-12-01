import { plainToInstance } from 'class-transformer';
import { validateSync } from 'class-validator';
import { CreateReviewDto, UpdateReviewDto } from './review.dto.js';

/** Runs the same steps as the global ValidationPipe: transform, then validate. */
function failedFields<T extends object>(
  cls: new () => T,
  body: object,
): string[] {
  const dto = plainToInstance(cls, body);
  return validateSync(dto).map((e) => e.property);
}

describe('CreateReviewDto (FR-14, C-06)', () => {
  it('accepts a rating with or without text', () => {
    expect(
      failedFields(CreateReviewDto, { rating: 5, content: 'Great screen' }),
    ).toEqual([]);
    expect(failedFields(CreateReviewDto, { rating: 3 })).toEqual([]);
    expect(failedFields(CreateReviewDto, { rating: 3, content: null })).toEqual(
      [],
    );
  });

  it('rejects a missing or out-of-range rating', () => {
    expect(failedFields(CreateReviewDto, {})).toEqual(['rating']);
    expect(failedFields(CreateReviewDto, { rating: 0 })).toEqual(['rating']);
    expect(failedFields(CreateReviewDto, { rating: 6 })).toEqual(['rating']);
    expect(failedFields(CreateReviewDto, { rating: 4.5 })).toEqual(['rating']);
  });

  it('rejects whitespace-only text and text over 1000 characters', () => {
    expect(
      failedFields(CreateReviewDto, { rating: 4, content: '   ' }),
    ).toEqual(['content']);
    expect(
      failedFields(CreateReviewDto, { rating: 4, content: 'x'.repeat(1001) }),
    ).toEqual(['content']);
  });

  it('trims the text', () => {
    const dto = plainToInstance(CreateReviewDto, {
      rating: 4,
      content: '  Nice  ',
    });
    expect(dto.content).toBe('Nice');
  });
});

describe('UpdateReviewDto (PATCH /reviews/:id)', () => {
  it('accepts any subset of fields, and null to clear the text', () => {
    expect(failedFields(UpdateReviewDto, { rating: 2 })).toEqual([]);
    expect(failedFields(UpdateReviewDto, { content: 'Edited' })).toEqual([]);
    expect(failedFields(UpdateReviewDto, { content: null })).toEqual([]);
  });

  it('rejects null as a rating (a rating can change but not disappear)', () => {
    expect(failedFields(UpdateReviewDto, { rating: null })).toEqual(['rating']);
  });
});
