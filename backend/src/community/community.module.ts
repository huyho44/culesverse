import { Module } from '@nestjs/common';
import { AdminPollController } from './admin-poll.controller.js';
import { AdminPollService } from './admin-poll.service.js';
import { AdminQuizBankController } from './admin-quiz-bank.controller.js';
import { AdminQuizBankService } from './admin-quiz-bank.service.js';
import { AutoPollService } from './auto-poll.service.js';
import { CommentController } from './comment.controller.js';
import { CommentService } from './comment.service.js';
import { CommunityAutomationScheduler } from './community-automation.scheduler.js';
import { DiscussionController } from './discussion.controller.js';
import { DiscussionService } from './discussion.service.js';
import { PollController } from './poll.controller.js';
import { PollService } from './poll.service.js';
import { QuizController } from './quiz.controller.js';
import { QuizService } from './quiz.service.js';

/**
 * Community module (report Table 4.5.1): match and topic discussions, polls and quizzes,
 * FR-17 to FR-22, poll and quiz bank administration (FR-27), and the community job that
 * opens match polls by itself (change log D-06).
 */
@Module({
  controllers: [
    DiscussionController,
    CommentController,
    PollController,
    QuizController,
    AdminPollController,
    AdminQuizBankController,
  ],
  providers: [
    DiscussionService,
    CommentService,
    PollService,
    QuizService,
    AdminPollService,
    AdminQuizBankService,
    AutoPollService,
    CommunityAutomationScheduler,
  ],
  // The Moderation module checks and hides comments through CommentService.
  exports: [CommentService],
})
export class CommunityModule {}
