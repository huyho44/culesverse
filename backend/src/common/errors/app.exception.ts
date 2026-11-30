import { HttpException, HttpStatus } from '@nestjs/common';
import { ErrorCode } from './error-codes.js';

export interface ErrorDetail {
  field: string;
  issue: string;
}

/**
 * The only exception services should throw for expected errors.
 * AllExceptionsFilter turns it into:
 *   { "error": { "code", "message", "details" }, "requestId" }
 */
export class AppException extends HttpException {
  constructor(
    status: HttpStatus,
    public readonly code: ErrorCode,
    message: string,
    public readonly details?: ErrorDetail[],
  ) {
    super({ code, message, details }, status);
  }

  static notFound(what = 'Resource'): AppException {
    return new AppException(
      HttpStatus.NOT_FOUND,
      ErrorCode.NOT_FOUND,
      `${what} not found.`,
    );
  }

  static forbidden(
    message = 'You are not allowed to perform this action.',
  ): AppException {
    return new AppException(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN, message);
  }

  static conflict(code: ErrorCode, message: string): AppException {
    return new AppException(HttpStatus.CONFLICT, code, message);
  }

  static badRequest(message: string, details?: ErrorDetail[]): AppException {
    return new AppException(
      HttpStatus.BAD_REQUEST,
      ErrorCode.VALIDATION_FAILED,
      message,
      details,
    );
  }
}
