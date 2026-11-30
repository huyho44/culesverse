import {
  ArgumentsHost,
  Catch,
  ExceptionFilter,
  HttpException,
  HttpStatus,
  Logger,
} from '@nestjs/common';
import { Prisma } from '@prisma/client';
import { Request, Response } from 'express';
import { AppException, ErrorDetail } from '../errors/app.exception.js';
import { ErrorCode } from '../errors/error-codes.js';

interface ErrorBody {
  code: ErrorCode;
  message: string;
  details?: ErrorDetail[];
}

/** Default code for errors thrown by Nest itself (unknown route, guards, throttler...). */
const CODE_BY_STATUS: Record<number, ErrorCode> = {
  400: ErrorCode.VALIDATION_FAILED,
  401: ErrorCode.UNAUTHENTICATED,
  403: ErrorCode.FORBIDDEN,
  404: ErrorCode.NOT_FOUND,
  409: ErrorCode.CONFLICT,
  429: ErrorCode.RATE_LIMITED,
  503: ErrorCode.SERVICE_UNAVAILABLE,
};

/**
 * Catches every error and returns the single error format from Section 5.2:
 *   { "error": { "code", "message", "details"? }, "requestId" }
 * Internal details (stack traces, SQL) are logged on the server and never sent to the app.
 */
@Catch()
export class AllExceptionsFilter implements ExceptionFilter {
  private readonly logger = new Logger(AllExceptionsFilter.name);

  catch(exception: unknown, host: ArgumentsHost): void {
    const ctx = host.switchToHttp();
    const req = ctx.getRequest<Request>();
    const res = ctx.getResponse<Response>();
    const requestId = String(req.headers['x-request-id'] ?? '');

    const { status, body } = this.toError(exception);

    if (status >= 500) {
      const stack =
        exception instanceof Error ? exception.stack : String(exception);
      this.logger.error(
        `[${requestId}] ${req.method} ${req.url} -> ${status}`,
        stack,
      );
    }

    res.status(status).json({ error: body, requestId });
  }

  private toError(exception: unknown): { status: number; body: ErrorBody } {
    // 1. Our own expected errors
    if (exception instanceof AppException) {
      return {
        status: exception.getStatus(),
        body: {
          code: exception.code,
          message: exception.message,
          details: exception.details,
        },
      };
    }

    // 2. Database errors that represent a client problem
    if (exception instanceof Prisma.PrismaClientKnownRequestError) {
      switch (exception.code) {
        case 'P2002': // unique constraint (e.g. second vote, second review)
          return {
            status: 409,
            body: {
              code: ErrorCode.CONFLICT,
              message: 'This record already exists.',
            },
          };
        case 'P2025': // record required by the operation was not found
          return {
            status: 404,
            body: { code: ErrorCode.NOT_FOUND, message: 'Resource not found.' },
          };
        case 'P2003': // foreign key: referenced row does not exist
          return {
            status: 400,
            body: {
              code: ErrorCode.VALIDATION_FAILED,
              message: 'A referenced resource does not exist.',
            },
          };
      }
    }

    // 3. Errors thrown by Nest (unknown route, guards, built-in pipes, throttler...)
    if (exception instanceof HttpException) {
      const status = exception.getStatus();
      return {
        status,
        body: {
          code:
            CODE_BY_STATUS[status] ??
            (status >= 500
              ? ErrorCode.INTERNAL_ERROR
              : ErrorCode.VALIDATION_FAILED),
          message: exception.message,
        },
      };
    }

    // 4. Anything else is a bug: hide the details from the client
    return {
      status: HttpStatus.INTERNAL_SERVER_ERROR,
      body: {
        code: ErrorCode.INTERNAL_ERROR,
        message: 'Unexpected server error.',
      },
    };
  }
}
