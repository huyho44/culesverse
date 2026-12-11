import {
  Body,
  Controller,
  Get,
  Param,
  Patch,
  Post,
  Query,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AdminQuizBankService } from './admin-quiz-bank.service.js';
import {
  AdminQuizQuestionListQueryDto,
  CreateQuizQuestionDto,
  UpdateQuizQuestionDto,
} from './dto/admin-quiz-bank.dto.js';

/** Daily quiz question bank (FR-27, change log A-13). Administrators only (NFR-06). */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/quiz-questions')
export class AdminQuizBankController {
  constructor(private readonly bank: AdminQuizBankService) {}

  /** GET /api/v1/admin/quiz-questions?difficulty=EASY&active=true -> { items, nextCursor } */
  @Get()
  list(@Query() query: AdminQuizQuestionListQueryDto) {
    return this.bank.list(query);
  }

  /** POST /api/v1/admin/quiz-questions -> 201, active at once */
  @Post()
  create(@CurrentUser() user: AuthUser, @Body() dto: CreateQuizQuestionDto) {
    return this.bank.create(user.id, dto);
  }

  /** PATCH /api/v1/admin/quiz-questions/:id */
  @Patch(':id')
  update(
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateQuizQuestionDto,
  ) {
    return this.bank.update(id, dto);
  }
}
