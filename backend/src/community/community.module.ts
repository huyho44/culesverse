import { Module } from '@nestjs/common';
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
 * FR-17 to FR-22.
 */
@Module({
  controllers: [
    DiscussionController,
    CommentController,
    PollController,
    QuizController,
  ],
  providers: [DiscussionService, CommentService, PollService, QuizService],
  // The Moderation module checks and hides comments through CommentService.
  exports: [CommentService],
})
export class CommunityModule {}
