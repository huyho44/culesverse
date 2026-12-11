import { Prisma } from '@prisma/client';
import { MATCH_SUMMARY_SELECT, toMatchSummary } from '../match/match.mapper.js';
import { matchBackground } from './community-feed-rules.js';

/**
 * The match a poll or a discussion belongs to, as in GET /matches (contract C-02: teams with
 * crests, competition with its logo, kick-off, status, score), plus backgroundUrl (change log
 * A-13). Only the pure mapper of the Match module is reused; its module is not imported.
 */
export const MATCH_CARD_SELECT = {
  ...MATCH_SUMMARY_SELECT,
  stadium: true,
} satisfies Prisma.MatchSelect;

export type MatchCardRow = Prisma.MatchGetPayload<{
  select: typeof MATCH_CARD_SELECT;
}>;

export interface ClubStadium {
  stadium: string | null;
  stadiumImageUrl: string | null;
}

export const CLUB_STADIUM_SELECT = {
  stadium: true,
  stadiumImageUrl: true,
} satisfies Prisma.ClubProfileSelect;

export function toMatchCard(m: MatchCardRow, club: ClubStadium | null) {
  return {
    ...toMatchSummary(m),
    stadium: m.stadium,
    backgroundUrl: matchBackground(m.stadium, club),
  };
}
