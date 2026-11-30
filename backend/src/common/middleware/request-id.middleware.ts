import { NextFunction, Request, Response } from 'express';
import { randomUUID } from 'crypto';

const SAFE_ID = /^[A-Za-z0-9-]{8,64}$/;

/**
 * Gives every request an id (reuses a valid X-Request-Id from the client, otherwise creates one).
 * The id is returned in the X-Request-Id header and in every error body,
 * so a bug report from the app can be matched with the server log.
 */
export function requestIdMiddleware(req: Request, res: Response, next: NextFunction): void {
  const incoming = req.header('x-request-id');
  const id = incoming && SAFE_ID.test(incoming) ? incoming : randomUUID();
  req.headers['x-request-id'] = id;
  res.setHeader('X-Request-Id', id);
  next();
}
