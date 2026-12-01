import { applyDecorators } from '@nestjs/common';
import { PublishStatus } from '@prisma/client';
import { IsISO8601, Matches } from 'class-validator';
import { AppException } from '../errors/app.exception.js';

/**
 * Shared pieces of the admin endpoints (FR-25..27). Pure functions, unit tested in
 * admin-helpers.spec.ts.
 */

/** A calendar date "YYYY-MM-DD" (DATE columns: story publish date, history event date). */
export function IsDateOnly() {
  return applyDecorators(
    Matches(/^\d{4}-\d{2}-\d{2}$/, { message: '$property must be YYYY-MM-DD' }),
    IsISO8601({ strict: true }), // also rejects impossible dates such as 2026-02-30
  );
}

/** "2026-12-01" -> 2026-12-01T00:00:00Z, the value Prisma stores in a DATE column. */
export function dateOnly(value: string): Date;
export function dateOnly(
  value: string | null | undefined,
): Date | null | undefined;
export function dateOnly(
  value: string | null | undefined,
): Date | null | undefined {
  return value == null ? value : new Date(`${value}T00:00:00Z`);
}

/**
 * When an item becomes PUBLISHED without a publication time, it gets "now".
 * A time the administrator supplied (e.g. the source's own publication date) is kept.
 */
export function publishedAtFor(
  newStatus: PublishStatus | undefined,
  currentPublishedAt: Date | null,
  suppliedPublishedAt: Date | null | undefined,
  now: Date = new Date(),
): Date | null | undefined {
  if (suppliedPublishedAt !== undefined) return suppliedPublishedAt;
  if (newStatus === PublishStatus.PUBLISHED && currentPublishedAt === null)
    return now;
  return undefined; // leave the column as it is
}

/**
 * FR-25/FR-26: "a reference to a match (or venue) that does not exist is rejected with a
 * validation message" -> 400 VALIDATION_FAILED with the field name, instead of a bare FK error.
 */
export function missingReference(field: string, what: string): AppException {
  return AppException.badRequest(`The ${what} does not exist.`, [
    { field, issue: 'NOT_FOUND' },
  ]);
}

/**
 * Copies the fields of a validated DTO (a class instance) into a plain object for Prisma.
 * Fields the client did not send are undefined, and Prisma leaves those columns unchanged.
 * (ValidationPipe whitelist already removed any field the DTO does not declare.)
 */
export function fieldsOf<T extends object>(dto: T): { [K in keyof T]: T[K] } {
  return Object.assign({}, dto);
}

/** PATCH with an empty body changes nothing and is almost certainly a client bug. */
export function assertNotEmpty(dto: object): void {
  if (Object.values(dto).every((v) => v === undefined)) {
    throw AppException.badRequest('Send at least one field to change.', [
      { field: 'body', issue: 'EMPTY' },
    ]);
  }
}
