import { ValidationError } from 'class-validator';
import { AppException, ErrorDetail } from '../errors/app.exception.js';

/** isNotEmpty -> IS_NOT_EMPTY */
function toIssueCode(rule: string): string {
  return rule.replace(/([a-z0-9])([A-Z])/g, '$1_$2').toUpperCase();
}

/** Turns nested class-validator errors into a flat list: [{ field: "options.0.label", issue: "IS_NOT_EMPTY" }] */
function flatten(errors: ValidationError[], parent = ''): ErrorDetail[] {
  return errors.flatMap((e) => {
    const field = parent ? `${parent}.${e.property}` : e.property;
    const own = Object.keys(e.constraints ?? {}).map((rule) => ({
      field,
      issue: toIssueCode(rule),
    }));
    return [...own, ...flatten(e.children ?? [], field)];
  });
}

/** Used by the global ValidationPipe so invalid DTOs return 400 VALIDATION_FAILED. */
export function validationExceptionFactory(
  errors: ValidationError[],
): AppException {
  return AppException.badRequest(
    'Some fields are missing or invalid.',
    flatten(errors),
  );
}
