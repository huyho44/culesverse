import { ParseUUIDPipe } from '@nestjs/common';
import { AppException } from '../errors/app.exception.js';

/**
 * Use on every ":id" route parameter: @Param('id', ParseIdPipe) id: string
 * A value that is not a UUID is rejected with 400 VALIDATION_FAILED before it reaches
 * the database (PostgreSQL would otherwise fail on the uuid column with a 500).
 */
export const ParseIdPipe = new ParseUUIDPipe({
  exceptionFactory: () =>
    AppException.badRequest('Invalid id.', [{ field: 'id', issue: 'IS_UUID' }]),
});
