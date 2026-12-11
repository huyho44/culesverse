import { PollKind, PollStatus } from '@prisma/client';
import { effectivePollStatus, PollRow, toPollDto } from './poll.mapper.js';

const now = new Date('2026-12-01T12:00:00Z');
const poll = (overrides: Partial<PollRow> = {}): PollRow => ({
  id: 'p1',
  question: 'Man of the match?',
  status: PollStatus.OPEN,
  closesAt: null,
  kind: PollKind.MANUAL,
  matchId: null,
  createdAt: new Date('2026-11-30T12:00:00Z'),
  options: [
    { id: 'o1', label: 'Lamine', voteCount: 2 },
    { id: 'o2', label: 'Pedri', voteCount: 1 },
  ],
  ...overrides,
});

describe('effectivePollStatus', () => {
  it('keeps OPEN while there is no closing time or it is in the future', () => {
    expect(effectivePollStatus(PollStatus.OPEN, null, now)).toBe(
      PollStatus.OPEN,
    );
    expect(
      effectivePollStatus(
        PollStatus.OPEN,
        new Date('2026-12-02T00:00:00Z'),
        now,
      ),
    ).toBe(PollStatus.OPEN);
  });

  it('turns OPEN into CLOSED once closesAt has passed', () => {
    expect(
      effectivePollStatus(
        PollStatus.OPEN,
        new Date('2026-12-01T11:59:59Z'),
        now,
      ),
    ).toBe(PollStatus.CLOSED);
  });

  it('leaves CLOSED and DRAFT as they are', () => {
    expect(effectivePollStatus(PollStatus.CLOSED, null, now)).toBe(
      PollStatus.CLOSED,
    );
    expect(effectivePollStatus(PollStatus.DRAFT, null, now)).toBe(
      PollStatus.DRAFT,
    );
  });
});

describe('toPollDto (FR-21: results after voting or after closing)', () => {
  it('hides the results of an open poll from someone who has not voted', () => {
    const dto = toPollDto(poll(), null, now);
    expect(dto.resultsVisible).toBe(false);
    expect(dto.totalVotes).toBeNull();
    expect(dto.options.map((o) => o.voteCount)).toEqual([null, null]);
  });

  it('shows the results and the chosen option after voting', () => {
    const dto = toPollDto(poll(), 'o2', now);
    expect(dto.myVote).toBe('o2');
    expect(dto.totalVotes).toBe(3);
    expect(dto.options.map((o) => o.voteCount)).toEqual([2, 1]);
  });

  it('shows the final results of a closed poll to everyone, guests included', () => {
    const dto = toPollDto(poll({ status: PollStatus.CLOSED }), null, now);
    expect(dto.resultsVisible).toBe(true);
    expect(dto.totalVotes).toBe(3);
  });

  it('reports an expired OPEN poll as CLOSED, with its results', () => {
    const dto = toPollDto(
      poll({ closesAt: new Date('2026-12-01T00:00:00Z') }),
      null,
      now,
    );
    expect(dto.status).toBe(PollStatus.CLOSED);
    expect(dto.resultsVisible).toBe(true);
  });
});
