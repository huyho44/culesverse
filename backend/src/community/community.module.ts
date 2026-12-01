import { Module } from '@nestjs/common';
import { CommentController } from './comment.controller.js';
import { CommentService } from './comment.service.js';
import { DiscussionController } from './discussion.controller.js';
import { DiscussionService } from './discussion.service.js';

/** Community module: match and topic discussions, comments and replies. Polls come in 5.3. */
@Module({
  controllers: [DiscussionController, CommentController],
  providers: [DiscussionService, CommentService],
})
export class CommunityModule {}
