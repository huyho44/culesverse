import { AppException } from '../common/errors/app.exception.js';

/**
 * Rules for an uploaded venue photo (change log A-15). Pure functions, unit tested in
 * venue-photo.spec.ts.
 */

/** The app shrinks a photo to about 300 KB before sending it, so 2 MB is a generous limit. */
export const MAX_PHOTO_BYTES = 2 * 1024 * 1024;

/** The part of Multer's file object that we use. */
export interface UploadedPhoto {
  buffer: Buffer<ArrayBuffer>;
  size: number;
}

/**
 * The picture type, read from the first bytes of the file; null when it is not a supported picture.
 * The Content-Type sent with the upload is only a claim by the client, and the file is served to
 * every user later, so the content itself decides.
 */
export function photoMimeType(file: Uint8Array): string | null {
  const ascii = (from: number, to: number) =>
    String.fromCharCode(...file.subarray(from, to));
  if (file[0] === 0xff && file[1] === 0xd8 && file[2] === 0xff)
    return 'image/jpeg';
  if (file[0] === 0x89 && ascii(1, 4) === 'PNG') return 'image/png';
  if (ascii(0, 4) === 'RIFF' && ascii(8, 12) === 'WEBP') return 'image/webp';
  return null;
}

/** 400 with field "photo" when nothing was sent or the file is not a picture; else its type. */
export function assertPhoto(photo: UploadedPhoto | undefined): {
  data: Buffer<ArrayBuffer>;
  mimeType: string;
} {
  if (!photo || photo.size === 0) {
    throw AppException.badRequest('Choose a photo to upload.', [
      { field: 'photo', issue: 'IS_REQUIRED' },
    ]);
  }
  const mimeType = photoMimeType(photo.buffer);
  if (!mimeType) {
    throw AppException.badRequest('The photo must be a JPEG, PNG or WebP.', [
      { field: 'photo', issue: 'UNSUPPORTED_TYPE' },
    ]);
  }
  return { data: photo.buffer, mimeType };
}

/**
 * Value of `venues.image_url` for an uploaded photo: a path on this server, so it stays valid
 * when the server moves to another address. `v` changes with every upload, which lets phones
 * cache the picture for good and still show a replacement at once.
 */
export function photoPath(venueId: string, uploadedAt: Date): string {
  return `/api/v1/venues/${venueId}/photo?v=${uploadedAt.getTime()}`;
}
