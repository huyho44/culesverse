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
import { AdminPollService } from './admin-poll.service.js';
import {
  AdminPollListQueryDto,
  CreatePollDto,
  UpdatePollDto,
} from './dto/admin-poll.dto.js';

/** Poll administration (FR-27). Administrators only (NFR-06). */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/polls')
export class AdminPollController {
  constructor(private readonly polls: AdminPollService) {}

  /** GET /api/v1/admin/polls?status=DRAFT|OPEN|CLOSED -> { items, nextCursor }, with counts */
  @Get()
  list(@Query() query: AdminPollListQueryDto) {
    return this.polls.list(query);
  }

  /** POST /api/v1/admin/polls -> 201, status DRAFT */
  @Post()
  create(@CurrentUser() user: AuthUser, @Body() dto: CreatePollDto) {
    return this.polls.create(user.id, dto);
  }

  /** PATCH /api/v1/admin/polls/:id */
  @Patch(':id')
  update(@Param('id', ParseIdPipe) id: string, @Body() dto: UpdatePollDto) {
    return this.polls.update(id, dto);
  }
}
