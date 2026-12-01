import { Body, Controller, Param, Patch, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AdminPollService } from './admin-poll.service.js';
import { CreatePollDto, UpdatePollDto } from './dto/admin-poll.dto.js';

/** Poll administration (FR-27). Administrators only (NFR-06). */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/polls')
export class AdminPollController {
  constructor(private readonly polls: AdminPollService) {}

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
