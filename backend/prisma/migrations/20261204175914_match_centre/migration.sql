-- CreateEnum
CREATE TYPE "match_phase" AS ENUM ('FIRST_HALF', 'HALF_TIME', 'SECOND_HALF', 'BREAK_TIME', 'EXTRA_TIME', 'PENALTIES', 'SUSPENDED', 'FULL_TIME', 'AFTER_EXTRA_TIME', 'AFTER_PENALTIES');

-- AlterTable
ALTER TABLE "competitions" ADD COLUMN     "logo_url" TEXT;

-- AlterTable
ALTER TABLE "lineup_players" ADD COLUMN     "grid" VARCHAR(10),
ADD COLUMN     "photo_url" TEXT,
ADD COLUMN     "player_ref" VARCHAR(50);

-- AlterTable
ALTER TABLE "matches" ADD COLUMN     "away_penalties" SMALLINT,
ADD COLUMN     "elapsed" SMALLINT,
ADD COLUMN     "elapsed_extra" SMALLINT,
ADD COLUMN     "home_penalties" SMALLINT,
ADD COLUMN     "phase" "match_phase";

-- AlterTable
ALTER TABLE "teams" ADD COLUMN     "h2h_synced_at" TIMESTAMPTZ;

-- CreateTable
CREATE TABLE "head_to_head_matches" (
    "id" UUID NOT NULL,
    "provider_ref" VARCHAR(50) NOT NULL,
    "home_team_id" UUID NOT NULL,
    "away_team_id" UUID NOT NULL,
    "competition_name" VARCHAR(100) NOT NULL,
    "competition_logo_url" TEXT,
    "season" VARCHAR(20) NOT NULL,
    "kickoff_at" TIMESTAMPTZ NOT NULL,
    "home_score" SMALLINT NOT NULL,
    "away_score" SMALLINT NOT NULL,
    "home_penalties" SMALLINT,
    "away_penalties" SMALLINT,

    CONSTRAINT "head_to_head_matches_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "head_to_head_matches_provider_ref_key" ON "head_to_head_matches"("provider_ref");

-- CreateIndex
CREATE INDEX "idx_h2h_teams_kickoff" ON "head_to_head_matches"("home_team_id", "away_team_id", "kickoff_at");

-- AddForeignKey
ALTER TABLE "head_to_head_matches" ADD CONSTRAINT "head_to_head_matches_home_team_id_fkey" FOREIGN KEY ("home_team_id") REFERENCES "teams"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "head_to_head_matches" ADD CONSTRAINT "head_to_head_matches_away_team_id_fkey" FOREIGN KEY ("away_team_id") REFERENCES "teams"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- Hand-written: CHECK constraints Prisma cannot express (same convention as the init migration).
ALTER TABLE "matches"
  ADD CONSTRAINT "chk_matches_elapsed" CHECK ("elapsed" IS NULL OR "elapsed" >= 0),
  ADD CONSTRAINT "chk_matches_penalties" CHECK (
    ("home_penalties" IS NULL) = ("away_penalties" IS NULL)
    AND COALESCE("home_penalties", 0) >= 0 AND COALESCE("away_penalties", 0) >= 0
  );

ALTER TABLE "head_to_head_matches"
  ADD CONSTRAINT "chk_h2h_teams" CHECK ("home_team_id" <> "away_team_id"),
  ADD CONSTRAINT "chk_h2h_scores" CHECK ("home_score" >= 0 AND "away_score" >= 0);
