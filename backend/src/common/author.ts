/** What everyone may see of the author of a comment, review or report: never the email or role. */
export const AUTHOR_SELECT = {
  select: { id: true, displayName: true, avatarUrl: true },
} as const;

export interface Author {
  id: string;
  displayName: string;
  /** Path of the uploaded picture on this server; null = the app shows the first letter. */
  avatarUrl: string | null;
}
