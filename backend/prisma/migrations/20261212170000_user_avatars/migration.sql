-- CreateTable
CREATE TABLE "user_avatars" (
    "user_id" UUID NOT NULL,
    "mime_type" VARCHAR(50) NOT NULL,
    "data" BYTEA NOT NULL,
    "created_at" TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT "user_avatars_pkey" PRIMARY KEY ("user_id")
);

-- AddForeignKey
ALTER TABLE "user_avatars" ADD CONSTRAINT "user_avatars_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "users"("id") ON DELETE CASCADE ON UPDATE CASCADE;

-- avatar_url used to accept any link sent to PATCH /me. From now on it holds only the path of an
-- uploaded picture and every user sees it, so links to other servers are cleared. The app never had
-- a screen to set one.
UPDATE "users" SET "avatar_url" = NULL WHERE "avatar_url" IS NOT NULL;
