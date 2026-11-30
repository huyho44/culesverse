-- Business rules Prisma cannot express in schema.prisma.
-- Paste this at the END of the first migration file
-- (prisma/migrations/<timestamp>_init/migration.sql) before applying it.

-- Matches: a team cannot play itself
ALTER TABLE "matches" ADD CONSTRAINT "matches_teams_differ"
  CHECK ("home_team_id" <> "away_team_id");

-- Club profile is a single row
ALTER TABLE "club_profile" ADD CONSTRAINT "club_profile_single_row" CHECK ("id" = 1);

-- Watch party capacity must be positive when set
ALTER TABLE "watch_parties" ADD CONSTRAINT "watch_parties_capacity_positive"
  CHECK ("capacity" IS NULL OR "capacity" > 0);

-- Review rating 1..5 (FR-14)
ALTER TABLE "venue_reviews" ADD CONSTRAINT "venue_reviews_rating_range"
  CHECK ("rating" BETWEEN 1 AND 5);

-- MATCH discussions have a match, TOPIC discussions do not (FR-17, FR-20)
ALTER TABLE "discussions" ADD CONSTRAINT "discussions_type_match"
  CHECK (("type" = 'MATCH') = ("match_id" IS NOT NULL));

-- Comment text is not blank (UC-27)
ALTER TABLE "comments" ADD CONSTRAINT "comments_content_not_blank"
  CHECK (length(btrim("content")) > 0);

-- A report targets exactly one comment or review (FR-23)
ALTER TABLE "reports" ADD CONSTRAINT "reports_one_target"
  CHECK (num_nonnulls("comment_id", "review_id") = 1);

-- A user reports the same content only once (FR-23)
CREATE UNIQUE INDEX "uq_report_comment" ON "reports" ("reporter_id", "comment_id")
  WHERE "comment_id" IS NOT NULL;
CREATE UNIQUE INDEX "uq_report_review" ON "reports" ("reporter_id", "review_id")
  WHERE "review_id" IS NOT NULL;

-- Fast lookup of today's published story
CREATE INDEX "idx_stories_date" ON "stories" ("publish_date" DESC)
  WHERE "status" = 'PUBLISHED';
