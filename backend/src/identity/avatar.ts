/** Profile pictures (change log A-18). The rules for the file itself are in common/uploads/photo.ts. */

/** The app sends a 256 x 256 JPEG of about 20 KB, so 512 KB is a generous limit. */
export const MAX_AVATAR_BYTES = 512 * 1024;

/**
 * Value of `users.avatar_url`: a path on this server, so it stays valid when the server moves.
 * `v` changes with every upload, which lets phones cache the picture and still show a new one at once.
 */
export function avatarPath(userId: string, uploadedAt: Date): string {
  return `/api/v1/users/${userId}/avatar?v=${uploadedAt.getTime()}`;
}
