import { UserRole } from '@prisma/client';

/** What the guard puts on req.user after verifying the access token. */
export interface AuthUser {
  id: string;
  role: UserRole;
}

/** Data stored inside the access token (JWT). Keep it small: it travels with every request. */
export interface AccessTokenPayload {
  sub: string; // user id ("subject" is the standard JWT name)
  role: UserRole;
}

// Tell TypeScript that Express requests may carry the signed-in user.
declare global {
  // eslint-disable-next-line @typescript-eslint/no-namespace
  namespace Express {
    interface Request {
      user?: AuthUser;
    }
  }
}
