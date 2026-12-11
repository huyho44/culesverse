-- CreateEnum
CREATE TYPE "poll_kind" AS ENUM ('MANUAL', 'MATCH_PREDICTION', 'MATCH_MOTM');

-- CreateEnum
CREATE TYPE "quiz_difficulty" AS ENUM ('EASY', 'MEDIUM', 'HARD');

-- AlterTable
ALTER TABLE "polls" ADD COLUMN     "kind" "poll_kind" NOT NULL DEFAULT 'MANUAL',
ALTER COLUMN "created_by" DROP NOT NULL;

-- AlterTable
ALTER TABLE "quiz_questions" ADD COLUMN     "bank_question_id" UUID;

-- AlterTable
ALTER TABLE "quizzes" ADD COLUMN     "quiz_date" DATE,
ALTER COLUMN "story_id" DROP NOT NULL;

-- CreateTable
CREATE TABLE "quiz_bank_questions" (
    "id" UUID NOT NULL,
    "prompt" VARCHAR(300) NOT NULL,
    "explanation" VARCHAR(500),
    "topic" VARCHAR(50),
    "difficulty" "quiz_difficulty" NOT NULL DEFAULT 'MEDIUM',
    "is_active" BOOLEAN NOT NULL DEFAULT true,
    "last_used_on" DATE,
    "created_by" UUID NOT NULL,
    "created_at" TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updated_at" TIMESTAMPTZ NOT NULL,

    CONSTRAINT "quiz_bank_questions_pkey" PRIMARY KEY ("id")
);

-- CreateTable
CREATE TABLE "quiz_bank_options" (
    "id" UUID NOT NULL,
    "question_id" UUID NOT NULL,
    "label" VARCHAR(200) NOT NULL,
    "is_correct" BOOLEAN NOT NULL DEFAULT false,
    "sort_order" SMALLINT NOT NULL,

    CONSTRAINT "quiz_bank_options_pkey" PRIMARY KEY ("id")
);

-- CreateIndex
CREATE UNIQUE INDEX "quizzes_quiz_date_key" ON "quizzes"("quiz_date");

-- AddForeignKey
ALTER TABLE "quiz_questions" ADD CONSTRAINT "quiz_questions_bank_question_id_fkey" FOREIGN KEY ("bank_question_id") REFERENCES "quiz_bank_questions"("id") ON DELETE SET NULL ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "quiz_bank_questions" ADD CONSTRAINT "quiz_bank_questions_created_by_fkey" FOREIGN KEY ("created_by") REFERENCES "users"("id") ON DELETE RESTRICT ON UPDATE CASCADE;

-- AddForeignKey
ALTER TABLE "quiz_bank_options" ADD CONSTRAINT "quiz_bank_options_question_id_fkey" FOREIGN KEY ("question_id") REFERENCES "quiz_bank_questions"("id") ON DELETE CASCADE ON UPDATE CASCADE;


-- ===== Written by hand: rules Prisma cannot express (change log D-06) =====

-- A poll made by the community job belongs to a match ...
ALTER TABLE "polls" ADD CONSTRAINT "polls_auto_kind_has_match"
  CHECK ("kind" = 'MANUAL' OR "match_id" IS NOT NULL);

-- ... and there is at most one of each kind per match, however often the job runs.
-- Administrators can still attach any number of MANUAL polls to a match.
CREATE UNIQUE INDEX "polls_match_kind_auto_key" ON "polls"("match_id", "kind")
  WHERE "kind" <> 'MANUAL';

-- A quiz is the quiz of a story or the daily quiz of a date, never both or neither.
ALTER TABLE "quizzes" ADD CONSTRAINT "quizzes_one_owner"
  CHECK (num_nonnulls("story_id", "quiz_date") = 1);

-- A bank question has at most one correct option (the API requires exactly one).
CREATE UNIQUE INDEX "quiz_bank_options_one_correct" ON "quiz_bank_options"("question_id")
  WHERE "is_correct";

-- Option order within a question is unique.
CREATE UNIQUE INDEX "quiz_bank_options_question_sort_key" ON "quiz_bank_options"("question_id", "sort_order");

-- Least recently used first, per difficulty (daily quiz selection).
CREATE INDEX "idx_quiz_bank_pick" ON "quiz_bank_questions"("difficulty", "last_used_on")
  WHERE "is_active";
