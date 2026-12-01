import { Body, Controller, Get, Param, Post, Query } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser, Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { PollListQueryDto, VoteDto } from './dto/poll.dto.js';
import { PollService } from './poll.service.js';

/** Viewing is public (a signed-in caller also gets myVote); voting needs sign-in. */
@ApiTags('Polls & quizzes')
@ApiBearerAuth()
@Controller('polls')
export class PollController {
  constructor(private readonly polls: PollService) {}

  /** GET /api/v1/polls?status=OPEN|CLOSED -> { items, nextCursor } */
  @Public()
  @Get()
  list(@Query() query: PollListQueryDto, @CurrentUser() user?: AuthUser) {
    return this.polls.list(query, user?.id);
  }

  /** POST /api/v1/polls/:pollId/votes -> 201 with the poll and its results */
  @Post(':pollId/votes')
  vote(
    @Param('pollId', ParseIdPipe) pollId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: VoteDto,
  ) {
    return this.polls.vote(pollId, user.id, dto);
  }
}
