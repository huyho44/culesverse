import { photoPath } from './venue-photo.js';

it('photoPath changes with every upload, so a cached photo is replaced', () => {
  expect(photoPath('abc', new Date(5))).toBe('/api/v1/venues/abc/photo?v=5');
});
