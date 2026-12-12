import { Injectable, Logger } from '@nestjs/common';
import { MatchStatus, PublishStatus, UserRole } from '@prisma/client';
import { PrismaService } from '../../prisma/prisma.service.js';
import { HIGHLIGHT_ARCHIVE } from './highlight-archive.js';
import {
  ChannelVideo,
  findMatchOf,
  parseChannelFeed,
  parseHighlightTitle,
  PUBLISH_WINDOW_MS,
} from './highlight-matcher.js';

/** youtube.com/@FCBarcelona: the club's own channel, the authorized source of FR-07. */
export const CHANNEL_NAME = 'FC Barcelona on YouTube';
export const CHANNEL_FEED_URL =
  'https://www.youtube.com/feeds/videos.xml?channel_id=UC14UlmYlSNiQCBe9Eookf_A';

const FETCH_TIMEOUT_MS = 10_000;
/** The feed often answers 503 and works a moment later. */
const FEED_ATTEMPTS = 4;
export const FEED_RETRY_MS = 2_000;

export const videoUrlOf = (videoId: string) =>
  `https://www.youtube.com/watch?v=${videoId}`;

export class HighlightImportAlreadyRunningError extends Error {
  constructor() {
    super('A highlight import is already running.');
  }
}

export interface HighlightImportResult {
  created: number;
  /** OK, FAILED (YouTube did not answer) or SKIPPED (no recent match is waiting for a video). */
  feed: 'OK' | 'FAILED' | 'SKIPPED';
  /** Highlight titles that fit no finished match; an administrator can add them by hand. */
  unmatched: string[];
}

/**
 * Gives every finished match its highlights from the club's YouTube channel (FR-07, change log
 * A-16). Only the link, the thumbnail link and the length are stored: the app plays the video in
 * YouTube's own embedded player, nothing is copied. A video that is already stored is skipped
 * whatever its status, so a highlight withdrawn by an administrator never comes back.
 */
@Injectable()
export class HighlightImportService {
  private readonly logger = new Logger(HighlightImportService.name);
  private running = false;

  constructor(private readonly prisma: PrismaService) {}

  /** @param adminId who started it (admin endpoint); the scheduler passes nothing. */
  async importAll(adminId?: string): Promise<HighlightImportResult> {
    if (this.running) throw new HighlightImportAlreadyRunningError();
    this.running = true;
    try {
      const { feed, videos } = await this.readFeed();
      const fresh = await this.notYetStored([...HIGHLIGHT_ARCHIVE, ...videos]);
      if (fresh.length === 0) return { created: 0, feed, unmatched: [] };

      const matches = await this.prisma.match.findMany({
        where: { status: MatchStatus.FINISHED },
        select: {
          id: true,
          kickoffAt: true,
          homeScore: true,
          awayScore: true,
          homeTeam: { select: { name: true } },
          awayTeam: { select: { name: true } },
        },
      });
      const unmatched: string[] = [];
      const found = fresh.flatMap((video) => {
        const match = findMatchOf(video, matches);
        if (match) return [{ video, match }];
        unmatched.push(video.title);
        return [];
      });

      if (found.length > 0) {
        const createdById = adminId ?? (await this.firstAdminId());
        await this.prisma.highlight.createMany({
          data: found.map(({ video, match: m }) => ({
            matchId: m.id,
            title: `Highlights: ${m.homeTeam.name} ${m.homeScore}–${m.awayScore} ${m.awayTeam.name}`,
            sourceName: CHANNEL_NAME,
            videoUrl: videoUrlOf(video.videoId),
            playableInApp: true,
            thumbnailUrl: `https://i.ytimg.com/vi/${video.videoId}/hqdefault.jpg`,
            durationSec: video.durationSec,
            status: PublishStatus.PUBLISHED,
            publishedAt: video.publishedAt,
            createdById,
          })),
        });
        this.logger.log(`Highlight import: ${found.length} new video(s)`);
      }
      return { created: found.length, feed, unmatched };
    } finally {
      this.running = false;
    }
  }

  /**
   * Reads the channel only while a match of the last week has no highlight, so on most days the
   * job asks YouTube nothing. A feed that stays down is not an error of the run: the archive is
   * still imported, and the next run tries again.
   */
  private async readFeed(): Promise<{
    feed: HighlightImportResult['feed'];
    videos: ChannelVideo[];
  }> {
    const waiting = await this.prisma.match.count({
      where: {
        status: MatchStatus.FINISHED,
        kickoffAt: { gte: new Date(Date.now() - PUBLISH_WINDOW_MS) },
        highlights: { none: {} },
      },
    });
    if (waiting === 0) return { feed: 'SKIPPED', videos: [] };

    for (let attempt = 1; ; attempt++) {
      try {
        const res = await fetch(CHANNEL_FEED_URL, {
          signal: AbortSignal.timeout(FETCH_TIMEOUT_MS),
        });
        if (!res.ok) throw new Error(`HTTP ${res.status}`);
        return { feed: 'OK', videos: parseChannelFeed(await res.text()) };
      } catch (err) {
        if (attempt === FEED_ATTEMPTS) {
          this.logger.warn(
            `YouTube channel feed failed: ${(err as Error).message}`,
          );
          return { feed: 'FAILED', videos: [] };
        }
        await new Promise((resolve) => setTimeout(resolve, FEED_RETRY_MS));
      }
    }
  }

  /** Highlight videos only, without the ones already in the database or listed twice. */
  private async notYetStored(videos: ChannelVideo[]): Promise<ChannelVideo[]> {
    const fresh = new Map<string, ChannelVideo>();
    for (const video of videos) {
      const url = videoUrlOf(video.videoId);
      // The archive comes first and wins over the feed: it knows the length.
      if (parseHighlightTitle(video.title) && !fresh.has(url)) {
        fresh.set(url, video);
      }
    }
    const stored = await this.prisma.highlight.findMany({
      where: { videoUrl: { in: [...fresh.keys()] } },
      select: { videoUrl: true },
    });
    for (const { videoUrl } of stored) fresh.delete(videoUrl);
    return [...fresh.values()];
  }

  /** highlights.created_by is required: scheduled imports are credited to the first admin. */
  private async firstAdminId(): Promise<string> {
    const admin = await this.prisma.user.findFirst({
      where: { role: UserRole.ADMIN },
      orderBy: { createdAt: 'asc' },
      select: { id: true },
    });
    if (!admin) {
      throw new Error('No administrator account to own imported highlights.');
    }
    return admin.id;
  }
}
