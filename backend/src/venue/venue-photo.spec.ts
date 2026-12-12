import {
  assertPhoto,
  photoMimeType,
  photoPath,
  UploadedPhoto,
} from './venue-photo.js';

const file = (bytes: Uint8Array | string): UploadedPhoto => {
  const buffer = Buffer.from(bytes as string);
  return { buffer, size: buffer.length };
};

describe('photoMimeType', () => {
  it('recognises JPEG, PNG and WebP by their first bytes', () => {
    expect(photoMimeType(Buffer.from([0xff, 0xd8, 0xff, 0xe0]))).toBe(
      'image/jpeg',
    );
    expect(photoMimeType(Buffer.from([0x89, 0x50, 0x4e, 0x47]))).toBe(
      'image/png',
    );
    expect(photoMimeType(Buffer.from('RIFF1234WEBPVP8 '))).toBe('image/webp');
  });

  it('returns null for anything else, e.g. HTML or an empty file', () => {
    expect(photoMimeType(Buffer.from('<svg onload=alert(1)>'))).toBeNull();
    expect(photoMimeType(Buffer.alloc(0))).toBeNull();
  });
});

describe('assertPhoto', () => {
  it('rejects a missing, empty or non-picture file', () => {
    for (const bad of [undefined, file(''), file('hello')]) {
      expect(() => assertPhoto(bad)).toThrow();
    }
  });

  it('returns the content with its real type', () => {
    expect(assertPhoto(file(Buffer.from([0xff, 0xd8, 0xff]))).mimeType).toBe(
      'image/jpeg',
    );
  });
});

it('photoPath changes with every upload, so a cached photo is replaced', () => {
  expect(photoPath('abc', new Date(5))).toBe('/api/v1/venues/abc/photo?v=5');
});
