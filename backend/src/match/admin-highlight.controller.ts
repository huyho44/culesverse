import { Body, Controller, Param, Patch, Post } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import { UserRole } from '@prisma/client';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AdminHighlightService } from './admin-highlight.service.js';
import {
  CreateHighlightDto,
  UpdateHighlightDto,
} from './dto/admin-highlight.dto.js';

/** Administrators only (NFR-06). Fixtures themselves come from the sync job, not from here. */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin/highlights')
export class AdminHighlightController {
  constructor(private readonly highlights: AdminHighlightService) {}

  /** POST /api/v1/admin/highlights -> 201, status DRAFT */
  @Post()
  create(@CurrentUser() user: AuthUser, @Body() dto: CreateHighlightDto) {
    return this.highlights.create(user.id, dto);
  }

  /** PATCH /api/v1/admin/highlights/:id */
  @Patch(':id')
  update(
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateHighlightDto,
  ) {
    return this.highlights.update(id, dto);
  }
}
