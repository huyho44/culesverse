import { Controller, Get, Param, Query } from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import { Public } from '../common/auth/decorators.js';
import { PaginationQueryDto } from '../common/pagination/pagination.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { NewsService } from './news.service.js';

/** Reading news needs no account (guests can browse). */
@ApiTags('News')
@Public()
@Controller('news')
export class NewsController {
  constructor(private readonly news: NewsService) {}

  /** GET /api/v1/news?limit=20&cursor=... -> { items, nextCursor } */
  @Get()
  list(@Query() query: PaginationQueryDto) {
    return this.news.list(query);
  }

  /** GET /api/v1/news/:id -> one item with its full body */
  @Get(':id')
  get(@Param('id', ParseIdPipe) id: string) {
    return this.news.get(id);
  }
}
