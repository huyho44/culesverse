/** Venue photos (change log A-15). The rules for the file itself are in common/uploads/photo.ts. */

/** The app shrinks a photo to about 300 KB before sending it, so 2 MB is a generous limit. */
export const MAX_PHOTO_BYTES = 2 * 1024 * 1024;

/**
 * Value of `venues.image_url` for an uploaded photo: a path on this server, so it stays valid
 * when the server moves to another address. `v` changes with every upload, which lets phones
 * cache the picture for good and still show a replacement at once.
 */
export function photoPath(venueId: string, uploadedAt: Date): string {
  return `/api/v1/venues/${venueId}/photo?v=${uploadedAt.getTime()}`;
}
