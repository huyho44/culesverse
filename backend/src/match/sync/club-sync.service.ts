import { Inject, Injectable, Logger } from '@nestjs/common';
import { ConfigService } from '@nestjs/config';
import { PlayerPosition } from '@prisma/client';
import { PrismaService } from '../../prisma/prisma.service.js';
import {
  FOOTBALL_PROVIDER,
  type FootballProvider,
  type ProviderCompetitionStat,
  type ProviderPlayerSeason,
  type ProviderSquadPlayer,
} from './football-provider.js';
import { SyncAlreadyRunningError } from './match-sync.service.js';

export interface ClubSyncResult {
  coach: string | null;
  /** Players written (current squad + former players who still have numbers this season). */
  players: number;
  inSquad: number;
  statRows: number;
  newTransfers: number;
}

/** One row of the players table as the sync builds it, before it gets our id. */
export interface MergedPlayer {
  ref: string;
  name: string;
  fullName: string | null;
  shirtNumber: number | null;
  position: PlayerPosition | null;
  nationality: string | null;
  birthDate: Date | null;
  birthPlace: string | null;
  heightCm: number | null;
  weightKg: number | null;
  photoUrl: string | null;
  injured: boolean;
  inSquad: boolean;
  stats: ProviderCompetitionStat[];
}

/**
 * Joins the squad list (who is in the squad now: name, number, position, photo) with the
 * season statistics (profile and numbers). A squad player without numbers yet is kept with
 * an empty bio; a player with numbers who left the squad is kept with inSquad = false, so
 * their season still counts in the club's totals.
 */
export function mergePlayers(
  squad: ProviderSquadPlayer[],
  seasons: ProviderPlayerSeason[],
): MergedPlayer[] {
  const bySeason = new Map(seasons.map((s) => [s.player.ref, s]));
  const merged: MergedPlayer[] = squad.map((sq) => {
    const season = bySeason.get(sq.ref);
    bySeason.delete(sq.ref);
    const bio = season?.player;
    return {
      ref: sq.ref,
      name: sq.name,
      fullName: bio?.fullName ?? null,
      shirtNumber: sq.shirtNumber,
      position: sq.position ?? bio?.position ?? null,
      nationality: bio?.nationality ?? null,
      birthDate: bio?.birthDate ?? null,
      birthPlace: bio?.birthPlace ?? null,
      heightCm: bio?.heightCm ?? null,
      weightKg: bio?.weightKg ?? null,
      photoUrl: sq.photoUrl ?? bio?.photoUrl ?? null,
      injured: bio?.injured ?? false,
      inSquad: true,
      stats: season?.stats ?? [],
    };
  });
  for (const { player, stats } of bySeason.values()) {
    if (stats.length === 0) continue; // nothing to show for a former player without numbers
    merged.push({
      ...player,
      shirtNumber: null,
      inSquad: false,
      stats,
    });
  }
  return merged;
}

/**
 * Club information sync (change log D-04): profile, head coach, squad, the players'
 * numbers this season and the transfer history, from the football provider into our
 * tables. About 6 provider requests per run, once a day (MatchSyncScheduler) or on demand
 * (POST /admin/sync/club). Everything is fetched first: if the provider fails, nothing is
 * written and yesterday's data stays.
 */
@Injectable()
export class ClubSyncService {
  private readonly logger = new Logger(ClubSyncService.name);
  private running = false;

  constructor(
    private readonly prisma: PrismaService,
    private readonly config: ConfigService,
    @Inject(FOOTBALL_PROVIDER) private readonly provider: FootballProvider,
  ) {}

  async syncClub(): Promise<ClubSyncResult> {
    if (this.running)
      throw new SyncAlreadyRunningError('club sync is already running.');
    this.running = true;
    const started = Date.now();
    try {
      const result = await this.run();
      this.logger.log(
        `club sync done in ${Date.now() - started} ms: ${JSON.stringify(result)}`,
      );
      return result;
    } finally {
      this.running = false;
    }
  }

  private async run(): Promise<ClubSyncResult> {
    const teamRef = String(this.config.getOrThrow<number>('FOOTBALL_TEAM_ID'));
    const season = this.config.getOrThrow<number>('FOOTBALL_SEASON');

    const [profile, coach, squad, seasons, transfers] = await Promise.all([
      this.provider.getClubProfile(teamRef),
      this.provider.getHeadCoach(teamRef),
      this.provider.getSquad(teamRef),
      this.provider.getPlayerSeasons(teamRef, season),
      this.provider.getTransfers(teamRef),
    ]);
    const now = new Date();

    // Profile: the provider's facts are added; a name, founding year or stadium name the
    // club already has (seed / admin) is kept.
    const synced = {
      logoUrl: profile?.logoUrl ?? null,
      stadiumCity: profile?.stadium?.city ?? null,
      stadiumCapacity: profile?.stadium?.capacity ?? null,
      stadiumImageUrl: profile?.stadium?.imageUrl ?? null,
      coachName: coach?.name ?? null,
      coachPhotoUrl: coach?.photoUrl ?? null,
      coachNationality: coach?.nationality ?? null,
      coachBirthDate: coach?.birthDate ?? null,
      coachSince: coach?.since ?? null,
      clubSyncedAt: now,
    };
    const current = await this.prisma.clubProfile.findUnique({
      where: { id: 1 },
    });
    await this.prisma.clubProfile.upsert({
      where: { id: 1 },
      create: {
        id: 1,
        name: profile?.name ?? 'FC Barcelona',
        foundedYear: profile?.foundedYear ?? null,
        stadium: profile?.stadium?.name ?? null,
        ...synced,
      },
      update: {
        foundedYear: current?.foundedYear ?? profile?.foundedYear ?? null,
        stadium: current?.stadium ?? profile?.stadium?.name ?? null,
        ...synced,
      },
    });

    // Players and their numbers in one transaction: the app never sees half a squad.
    const players = mergePlayers(squad, seasons);
    let statRows = 0;
    await this.prisma.$transaction(
      async (tx) => {
        for (const { ref, stats, ...data } of players) {
          const row = await tx.player.upsert({
            where: { providerRef: ref },
            create: { providerRef: ref, ...data, syncedAt: now },
            update: { ...data, syncedAt: now },
            select: { id: true },
          });
          for (const { competitionRef, ...numbers } of stats) {
            await tx.playerSeasonStat.upsert({
              where: {
                playerId_season_competitionRef: {
                  playerId: row.id,
                  season,
                  competitionRef,
                },
              },
              create: { playerId: row.id, season, competitionRef, ...numbers },
              update: numbers,
            });
            statRows++;
          }
        }
        // Whoever is no longer on the squad list has left (sold, loaned out, retired).
        // An empty list is a provider hiccup, not a club without players: nobody is removed.
        if (squad.length === 0) return;
        await tx.player.updateMany({
          where: {
            inSquad: true,
            providerRef: { notIn: squad.map((p) => p.ref) },
          },
          data: { inSquad: false },
        });
      },
      { timeout: 60_000 },
    );

    // A move never changes once it happened: only new ones are inserted (one INSERT).
    const { count: newTransfers } = await this.prisma.transfer.createMany({
      data: transfers.map((t) => ({
        providerKey: t.key,
        playerRef: t.playerRef,
        playerName: t.playerName,
        playerPhotoUrl: t.playerPhotoUrl,
        date: t.date,
        type: t.type,
        direction: t.direction,
        otherTeamName: t.otherTeam.name,
        otherTeamLogoUrl: t.otherTeam.crestUrl,
      })),
      skipDuplicates: true,
    });

    return {
      coach: coach?.name ?? null,
      players: players.length,
      inSquad: squad.length,
      statRows,
      newTransfers,
    };
  }
}
