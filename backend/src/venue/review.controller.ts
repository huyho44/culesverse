import { Body, Controller, Param, Patch } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { UpdateReviewDto } from './dto/review.dto.js';
import { ReviewService } from './review.service.js';

/** No @Public(): editing a review requires sign-in, and the service checks ownership. */
@ApiTags('Venues')
@ApiBearerAuth()
@Controller('reviews')
export class ReviewController {
  constructor(private readonly reviews: ReviewService) {}

  /** PATCH /api/v1/reviews/:reviewId -> 200 with the same shape as C-06 */
  @Patch(':reviewId')
  update(
    @Param('reviewId', ParseIdPipe) reviewId: string,
    @CurrentUser() user: AuthUser,
    @Body() dto: UpdateReviewDto,
  ) {
    return this.reviews.update(reviewId, user.id, dto);
  }
}
