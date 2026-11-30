import { ValidationPipe } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { NestFactory } from '@nestjs/core';
import { DocumentBuilder, SwaggerModule } from '@nestjs/swagger';
import { AppModule } from './app.module.js';
import { AllExceptionsFilter } from './common/filters/all-exceptions.filter.js';
import { requestIdMiddleware } from './common/middleware/request-id.middleware.js';
import { validationExceptionFactory } from './common/validation/validation-exception.factory.js';

async function bootstrap() {
  const app = await NestFactory.create(AppModule);
  const config = app.get(ConfigService);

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

  // Interactive API documentation at /api/docs (not exposed in production)
  if (config.get<string>('NODE_ENV') !== 'production') {
    const document = SwaggerModule.createDocument(
      app,
      new DocumentBuilder()
        .setTitle('CulesVerse API')
        .setDescription(
          'REST API of the CulesVerse backend (A01 report, Section 5.2)',
        )
        .setVersion('1.0')
        .addBearerAuth()
        .build(),
    );
    SwaggerModule.setup('api/docs', app, document);
  }

  await app.listen(config.get<number>('PORT') ?? 3000);
}

void bootstrap();
