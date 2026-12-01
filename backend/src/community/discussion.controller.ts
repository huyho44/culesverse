import {
  Body,
  Controller,
  Get,
  HttpStatus,
  Param,
  Post,
  Query,
  Res,
} from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { Response } from 'express';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { PaginationQueryDto } from '../common/pagination/pagination.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { CommentService } from './comment.service.js';
import { DiscussionService } from './discussion.service.js';
import { CreateCommentDto, DiscussionListQueryDto } from './dto/comment.dto.js';

/** Reading is public; posting needs sign-in. @Public() is set per route (see VenueController). */
@ApiTags('Discussions')
@ApiBearerAuth()
@Controller('discussions')
export class DiscussionController {
  constructor(
    private readonly discussions: DiscussionService,
    private readonly comments: CommentService,
  ) {}

  /** GET /api/v1/discussions?type=TOPIC -> { items, nextCursor } */
  @Public()
  @Get()
  list(@Query() query: DiscussionListQueryDto) {
    return this.discussions.list(query);
  }

  /** GET /api/v1/discussions/:discussionId/comments -> { discussion, items, nextCursor } */
  @Public()
  @Get(':discussionId/comments')
  listComments(
    @Param('discussionId', ParseIdPipe) discussionId: string,
    @Query() query: PaginationQueryDto,
  ) {
    return this.discussions.comments(discussionId, query);
  }

  /**
   * POST /api/v1/discussions/:discussionId/comments  (contract C-07)
   * 201 for a new comment; 200 with the same body when the clientRequestId was already used.
   */
  @Post(':discussionId/comments')
  async createComment(
    @Param('discussionId', ParseIdPipe) discussionId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: CreateCommentDto,
    @Res({ passthrough: true }) res: Response,
  ) {
    const { created, comment } = await this.comments.create(
      discussionId,
      user.id,
      dto,
    );
    res.status(created ? HttpStatus.CREATED : HttpStatus.OK);
    return comment;
  }
}
