import { Module } from '@nestjs/common';
import { AdminPollController } from './admin-poll.controller.js';
import { AdminPollService } from './admin-poll.service.js';
import { CommentController } from './comment.controller.js';
import { CommentService } from './comment.service.js';
import { DiscussionController } from './discussion.controller.js';
import { DiscussionService } from './discussion.service.js';
import { PollController } from './poll.controller.js';
import { PollService } from './poll.service.js';
import { QuizController } from './quiz.controller.js';
import { QuizService } from './quiz.service.js';

/**
 * Community module (report Table 4.5.1): match and topic discussions, polls and quizzes,
 * FR-17 to FR-22, and poll administration (FR-27).
 */
@Module({
  controllers: [
    DiscussionController,
    CommentController,
    PollController,
    QuizController,
    AdminPollController,
  ],
  providers: [
    DiscussionService,
    CommentService,
    PollService,
    QuizService,
    AdminPollService,
  ],
  // The Moderation module checks and hides comments through CommentService.
  exports: [CommentService],
})
export class CommunityModule {}
