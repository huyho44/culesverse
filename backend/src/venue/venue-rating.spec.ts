import { roundRating } from './venue-rating.js';

describe('roundRating (avg_rating is DECIMAL(2,1))', () => {
  it('keeps one decimal place', () => {
    expect(roundRating(4.5)).toBe(4.5);
    expect(roundRating(13 / 3)).toBe(4.3); // 4.333...
  });

  it('rounds half up, without floating-point surprises', () => {
    expect(roundRating(4.25)).toBe(4.3);
    expect(roundRating(87 / 20)).toBe(4.4); // 4.35: Math.round(4.35 * 10) would give 4.3
  });

  it('is null, never 0, when there is no visible review', () => {
    expect(roundRating(null)).toBeNull();
  });
});
