import { plainToInstance } from 'class-transformer';
import { validateSync } from 'class-validator';
import { CreateCommentDto, UpdateCommentDto } from './comment.dto.js';

const requestId = '0d8f5c3a-7b1e-4e62-9a0f-2c6d4b8e1f37';

/** Same steps as the global ValidationPipe: transform, then validate. */
function failedFields<T extends object>(cls: new () => T, body: object) {
  return validateSync(plainToInstance(cls, body)).map((e) => e.property);
}

describe('CreateCommentDto (C-07, FR-18)', () => {
  it('accepts a comment and a reply', () => {
    expect(
      failedFields(CreateCommentDto, {
        clientRequestId: requestId,
        content: 'Visca!',
      }),
    ).toEqual([]);
    expect(
      failedFields(CreateCommentDto, {
        clientRequestId: requestId,
        content: 'Agreed',
        parentId: requestId,
      }),
    ).toEqual([]);
    expect(
      failedFields(CreateCommentDto, {
        clientRequestId: requestId,
        content: 'Top level',
        parentId: null,
      }),
    ).toEqual([]);
  });

  it('rejects whitespace-only text and text over 2000 characters', () => {
    expect(
      failedFields(CreateCommentDto, {
        clientRequestId: requestId,
        content: ' \n\t ',
      }),
    ).toEqual(['content']);
    expect(
      failedFields(CreateCommentDto, {
        clientRequestId: requestId,
        content: 'x'.repeat(2001),
      }),
    ).toEqual(['content']);
  });

  it('requires a UUID clientRequestId, so retries can be recognised', () => {
    expect(failedFields(CreateCommentDto, { content: 'Hi' })).toEqual([
      'clientRequestId',
    ]);
    expect(
      failedFields(CreateCommentDto, { clientRequestId: '42', content: 'Hi' }),
    ).toEqual(['clientRequestId']);
  });

  it('trims the text', () => {
    const dto = plainToInstance(CreateCommentDto, {
      clientRequestId: requestId,
      content: '  Força Barça  ',
    });
    expect(dto.content).toBe('Força Barça');
  });
});

describe('UpdateCommentDto (FR-19)', () => {
  it('requires non-blank text', () => {
    expect(failedFields(UpdateCommentDto, { content: 'Edited' })).toEqual([]);
    expect(failedFields(UpdateCommentDto, { content: '   ' })).toEqual([
      'content',
    ]);
    expect(failedFields(UpdateCommentDto, {})).toEqual(['content']);
  });
});
