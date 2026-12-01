import {
  Body,
  Controller,
  Delete,
  HttpCode,
  HttpStatus,
  Param,
  Patch,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { CommentService } from './comment.service.js';
import { UpdateCommentDto } from './dto/comment.dto.js';

/** Owner-only actions (FR-19). No @Public(): sign-in is required, ownership is checked in the service. */
@ApiTags('Discussions')
@ApiBearerAuth()
@Controller('comments')
export class CommentController {
  constructor(private readonly comments: CommentService) {}

  /** PATCH /api/v1/comments/:commentId -> 200 with the updated comment (editedAt set) */
  @Patch(':commentId')
  update(
    @Param('commentId', ParseIdPipe) commentId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: UpdateCommentDto,
  ) {
    return this.comments.update(commentId, user.id, dto);
  }

  /** DELETE /api/v1/comments/:commentId -> 204, also when it was already deleted (idempotent) */
  @Delete(':commentId')
  @HttpCode(HttpStatus.NO_CONTENT)
  async remove(
    @Param('commentId', ParseIdPipe) commentId: string,
    @CurrentUser() user: AuthUser,
  ): Promise<void> {
    await this.comments.remove(commentId, user.id);
  }
}
