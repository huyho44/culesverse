import { INestApplication, ValidationPipe } from '@nestjs/common';
import { AllExceptionsFilter } from './common/filters/all-exceptions.filter.js';
import { requestIdMiddleware } from './common/middleware/request-id.middleware.js';
import { validationExceptionFactory } from './common/validation/validation-exception.factory.js';

/**
 * Everything that makes the HTTP API behave as specified in Section 5.2.
 * Called by main.ts AND by the e2e tests: an app created with Test.createTestingModule
 * does not run main.ts, so without this function the tests would use different
 * routes (no /api/v1), no validation and Nest's default error format.
 */
export function configureApp(app: INestApplication): INestApplication {
  // Every request gets an id, returned in X-Request-Id and in error bodies
  app.use(requestIdMiddleware);

  // All endpoints live under /api/v1 (Section 5.2: base URL)
  app.setGlobalPrefix('api/v1');

  // DTO validation for every request body and query string
  app.useGlobalPipes(
    new ValidationPipe({
      whitelist: true, // strip fields that the DTO does not declare
      forbidNonWhitelisted: true, // ...and reject the request if any were sent
      transform: true, // "20" in a query string becomes the number 20
      exceptionFactory: validationExceptionFactory,
    }),
  );

  // One error format for the whole API
  app.useGlobalFilters(new AllExceptionsFilter());

  app.enableShutdownHooks();
  return app;
}
