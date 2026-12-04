-- CreateEnum
CREATE TYPE "player_position" AS ENUM ('GOALKEEPER', 'DEFENDER', 'MIDFIELDER', 'ATTACKER');

-- CreateEnum
CREATE TYPE "transfer_direction" AS ENUM ('IN', 'OUT');

-- AlterTable
ALTER TABLE "club_profile" ADD COLUMN     "club_synced_at" TIMESTAMPTZ,
ADD COLUMN     "coach_birth_date" DATE,
ADD COLUMN     "coach_name" VARCHAR(100),
ADD COLUMN     "coach_nationality" VARCHAR(60),
ADD COLUMN     "coach_photo_url" TEXT,
ADD COLUMN     "coach_since" DATE,
ADD COLUMN     "logo_url" TEXT,
ADD COLUMN     "stadium_capacity" INTEGER,
ADD COLUMN     "stadium_city" VARCHAR(100),
ADD COLUMN     "stadium_image_url" TEXT;

-- CreateTable
CREATE TABLE "players" (
    "id" UUID NOT NULL,
    "provider_ref" VARCHAR(50) NOT NULL,
    "name" VARCHAR(100) NOT NULL,
    "full_name" VARCHAR(150),
    "shirt_number" SMALLINT,
    "position" "player_position",
    "nationality" VARCHAR(60),
    "birth_date" DATE,
    "birth_place" VARCHAR(100),
    "height_cm" SMALLINT,
    "weight_kg" SMALLINT,
    "photo_url" TEXT,
    "injured" BOOLEAN NOT NULL DEFAULT false,
    "in_squad" BOOLEAN NOT NULL DEFAULT false,
    "synced_at" TIMESTAMPTZ NOT NULL,

    CONSTRAINT "players_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "player_season_stats" (
    "id" UUID NOT NULL,
    "player_id" UUID NOT NULL,
    "season" SMALLINT NOT NULL,
    "competition_ref" VARCHAR(50) NOT NULL,
    "competition_name" VARCHAR(100) NOT NULL,
    "competition_logo_url" TEXT,
    "appearances" SMALLINT,
    "starts" SMALLINT,
    "minutes" INTEGER,
    "goals" SMALLINT,
    "assists" SMALLINT,
    "yellow_cards" SMALLINT,
    "red_cards" SMALLINT,
    "rating" DECIMAL(4,2),

    CONSTRAINT "player_season_stats_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "transfers" (
    "id" UUID NOT NULL,
    "provider_key" VARCHAR(150) NOT NULL,
    "player_ref" VARCHAR(50) NOT NULL,
    "player_name" VARCHAR(100) NOT NULL,
    "player_photo_url" TEXT,
    "date" DATE NOT NULL,
    "type" VARCHAR(50),
    "direction" "transfer_direction" NOT NULL,
    "other_team_name" VARCHAR(100),
    "other_team_logo_url" TEXT,

    CONSTRAINT "transfers_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "players_provider_ref_key" ON "players"("provider_ref");

-- CreateIndex
CREATE INDEX "idx_players_squad" ON "players"("in_squad", "position");

-- CreateIndex
CREATE INDEX "idx_player_stats_season" ON "player_season_stats"("season");

-- CreateIndex
CREATE UNIQUE INDEX "player_season_stats_player_id_season_competition_ref_key" ON "player_season_stats"("player_id", "season", "competition_ref");

-- CreateIndex
CREATE UNIQUE INDEX "transfers_provider_key_key" ON "transfers"("provider_key");

-- CreateIndex
CREATE INDEX "idx_transfers_feed" ON "transfers"("direction", "date" DESC);

-- AddForeignKey
ALTER TABLE "player_season_stats" ADD CONSTRAINT "player_season_stats_player_id_fkey" FOREIGN KEY ("player_id") REFERENCES "players"("id") ON DELETE CASCADE ON UPDATE CASCADE;
