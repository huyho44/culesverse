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
import { AdminListQueryDto } from '../common/admin/admin-list.js';
import { CurrentUser, Roles } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AdminContentService } from './admin-content.service.js';
import {
  CreateHistoryDto,
  CreateNewsDto,
  CreateStoryDto,
  UpdateHistoryDto,
  UpdateNewsDto,
  UpdateStoryDto,
} from './dto/admin-content.dto.js';

/**
 * Administration of the Content module (catalog: POST to create, PATCH to update,
 * PATCH {"status"} to publish or withdraw). Administrators only (NFR-06): any other
 * role gets 403 from RolesGuard before anything is read or written.
 */
@ApiTags('Admin')
@ApiBearerAuth()
@Roles(UserRole.ADMIN)
@Controller('admin')
export class AdminContentController {
  constructor(private readonly admin: AdminContentService) {}

  /** GET /api/v1/admin/news?status=DRAFT -> { items, nextCursor }, drafts included */
  @Get('news')
  listNews(@Query() query: AdminListQueryDto) {
    return this.admin.listNews(query);
  }

  /** GET /api/v1/admin/history?status=... */
  @Get('history')
  listHistory(@Query() query: AdminListQueryDto) {
    return this.admin.listHistory(query);
  }

  /** GET /api/v1/admin/stories?status=... (with quizzes and their correct answers) */
  @Get('stories')
  listStories(@Query() query: AdminListQueryDto) {
    return this.admin.listStories(query);
  }

  /** POST /api/v1/admin/news -> 201, status DRAFT (FR-25) */
  @Post('news')
  createNews(@CurrentUser() user: AuthUser, @Body() dto: CreateNewsDto) {
    return this.admin.createNews(user.id, dto);
  }

  /** PATCH /api/v1/admin/news/:id */
  @Patch('news/:id')
  updateNews(@Param('id', ParseIdPipe) id: string, @Body() dto: UpdateNewsDto) {
    return this.admin.updateNews(id, dto);
  }

  /** POST /api/v1/admin/history -> 201, status DRAFT (FR-25) */
  @Post('history')
  createHistory(@CurrentUser() user: AuthUser, @Body() dto: CreateHistoryDto) {
    return this.admin.createHistory(user.id, dto);
  }

  /** PATCH /api/v1/admin/history/:id */
  @Patch('history/:id')
  updateHistory(
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateHistoryDto,
  ) {
    return this.admin.updateHistory(id, dto);
  }

  /** POST /api/v1/admin/stories -> 201, status DRAFT, with or without a quiz (FR-27) */
  @Post('stories')
  createStory(@CurrentUser() user: AuthUser, @Body() dto: CreateStoryDto) {
    return this.admin.createStory(user.id, dto);
  }

  /** PATCH /api/v1/admin/stories/:id */
  @Patch('stories/:id')
  updateStory(
    @Param('id', ParseIdPipe) id: string,
    @Body() dto: UpdateStoryDto,
  ) {
    return this.admin.updateStory(id, dto);
  }
}
