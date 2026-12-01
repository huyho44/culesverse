import { INestApplication } from '@nestjs/common';
import { Test } from '@nestjs/testing';
import request from 'supertest';
import type { App } from 'supertest/types.js';
import { AppModule } from '../../src/app.module.js';
import { configureApp } from '../../src/app.setup.js';
import { PrismaService } from '../../src/prisma/prisma.service.js';

export type TestApp = INestApplication<App>;

/** The real application, configured exactly like main.ts (prefix, validation, errors). */
export async function createTestApp(): Promise<TestApp> {
  const moduleRef = await Test.createTestingModule({
    imports: [AppModule],
  }).compile();
  const app = configureApp(moduleRef.createNestApplication()) as TestApp;
  await app.init(); // no port needed: Supertest talks to the HTTP server directly
  return app;
}

/** Empties every table (except Prisma's migration history) so each test file starts clean. */
export async function resetDatabase(app: TestApp): Promise<void> {
  const prisma = app.get(PrismaService);
  const tables = await prisma.$queryRaw<{ tablename: string }[]>`
    SELECT tablename FROM pg_tables
    WHERE schemaname = 'public' AND tablename <> '_prisma_migrations'`;
  await prisma.$executeRawUnsafe(
    `TRUNCATE ${tables.map((t) => `"${t.tablename}"`).join(', ')} RESTART IDENTITY CASCADE`,
  );
}

/** Supertest bound to the app, with the /api/v1 prefix and an optional bearer token. */
export function api(app: TestApp, token?: string) {
  const server = app.getHttpServer();
  const auth = <T extends request.Test>(req: T) =>
    token ? req.set('Authorization', `Bearer ${token}`) : req;
  return {
    get: (path: string) => auth(request(server).get(`/api/v1${path}`)),
    post: (path: string) => auth(request(server).post(`/api/v1${path}`)),
    put: (path: string) => auth(request(server).put(`/api/v1${path}`)),
    patch: (path: string) => auth(request(server).patch(`/api/v1${path}`)),
    delete: (path: string) => auth(request(server).delete(`/api/v1${path}`)),
  };
}
