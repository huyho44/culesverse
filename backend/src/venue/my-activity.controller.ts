import { Controller, Get, Query } from '@nestjs/common';
import { ApiBearerAuth, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../common/auth/auth-user.js';
import { CurrentUser } from '../common/auth/decorators.js';
import { PaginationQueryDto } from '../common/pagination/pagination.js';
import { MyWatchPartiesQueryDto } from './dto/my-activity.dto.js';
import { MyActivityService } from './my-activity.service.js';

/**
 * The caller's own watch parties and reviews (change log A-19). No @Public(): the user id
 * always comes from the token, so nobody can read another user's lists (NFR-06).
 */
@ApiTags('Profile')
@ApiBearerAuth()
@Controller('me')
export class MyActivityController {
  constructor(private readonly activity: MyActivityService) {}

  /** GET /api/v1/me/watch-parties?period=UPCOMING|PAST -> { items, nextCursor } */
  @Get('watch-parties')
  watchParties(
    @CurrentUser() user: AuthUser,
    @Query() query: MyWatchPartiesQueryDto,
  ) {
    return this.activity.watchParties(user.id, query);
  }

  /** GET /api/v1/me/reviews -> { items, nextCursor } */
  @Get('reviews')
  reviews(@CurrentUser() user: AuthUser, @Query() query: PaginationQueryDto) {
    return this.activity.reviews(user.id, query);
  }
}
