import {
  Controller,
  Get,
  Header,
  Param,
  Res,
  StreamableFile,
} from '@nestjs/common';
import { ApiTags } from '@nestjs/swagger';
import type { Response } from 'express';
import { Public } from '../common/auth/decorators.js';
import { ParseIdPipe } from '../common/validation/parse-id.pipe.js';
import { AvatarService } from './avatar.service.js';

/** Public, because guests also read the comments and reviews that show these pictures. */
@ApiTags('Profile')
@Public()
@Controller('users')
export class UserAvatarController {
  constructor(private readonly avatars: AvatarService) {}

  /**
   * GET /api/v1/users/:userId/avatar -> the picture itself, not JSON (A-18).
   * The address contains the upload time, so a phone may keep the picture for a year.
   * "nosniff": a browser must treat it as the picture type we say, never as a web page.
   */
  @Get(':userId/avatar')
  @Header('X-Content-Type-Options', 'nosniff')
  async avatar(
    @Param('userId', ParseIdPipe) userId: string,
    @Res({ passthrough: true }) res: Response,
  ) {
    const avatar = await this.avatars.get(userId);
    res.setHeader('Cache-Control', 'public, max-age=31536000, immutable');
    return new StreamableFile(avatar.data, { type: avatar.mimeType });
  }
}
