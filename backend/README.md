# CulesVerse – Backend

REST API of **CulesVerse**, an FC Barcelona fan app (HCMUT · Mobile Application Development · CC02 · Group 13).
It serves sourced club news and history, fixtures with statistics and highlights, venue and watch-party
suggestions, match discussions, polls, daily story quizzes, reporting/moderation and content administration.
The Android client consumes this API.

|               |                                                                              |
| ------------- | ---------------------------------------------------------------------------- |
| Framework     | NestJS 12 (TypeScript, strict, ESM)                                          |
| Database      | PostgreSQL 16 (Docker) with Prisma 6                                         |
| Auth          | JWT access token (HS256, 15 min) + rotating opaque refresh token (30 days)   |
| Football data | API-Football v3, behind a `FootballProvider` interface, synced on a schedule |
| Tests         | Vitest: unit tests + end-to-end tests against a real database                |
| API docs      | Swagger UI at `/api/docs` (not exposed in production)                        |

The API follows Section 5.2 of the A01 report: base path `/api/v1`, one error format
`{ "error": { "code", "message", "details"? }, "requestId" }`, cursor pagination `{ items, nextCursor }`,
ISO 8601 UTC timestamps, and `null` (never 0) for values that were not supplied.
Differences from the A01 design are listed in [docs/design-changes.md](docs/design-changes.md).

---

## 1. Requirements

- **Node.js 24** (`node -v`) and npm
- **Docker Desktop** (for PostgreSQL)
- Optional: an [API-Football](https://www.api-football.com/) key, only for importing real fixtures

## 2. Run it locally (development)

All commands run in this `backend/` folder (PowerShell or any shell).

```powershell
# 1. Start PostgreSQL (container "culesverse-db", host port 5434)
docker compose up -d

# 2. Configuration: copy the example and fill in the secrets
Copy-Item .env.example .env      # macOS/Linux: cp .env.example .env
```

Edit `.env`:

| Variable              | What to put                                                                                                                   |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------- |
| `JWT_ACCESS_SECRET`   | a random string of at least 32 characters, e.g. `node -e "console.log(require('crypto').randomBytes(48).toString('base64'))"` |
| `SEED_ADMIN_PASSWORD` | the password of the seeded staff and fan accounts (at least 8 characters)                                                     |
| `FOOTBALL_API_KEY`    | optional; leave empty to work with seed data only                                                                             |
| `FOOTBALL_SEASON`     | `2026` (season 2026/27) with the API-Football Pro plan; `2024` on the free plan (it only serves 2022–2024)                     |
| `SYNC_ENABLED`        | keep `false` in development (every scheduled run spends provider quota)                                                       |
| `NEWS_IMPORT_ENABLED` | `true` to read the news feeds every 30 minutes; `false` in development                                                        |
| `NEWS_AUTO_PUBLISH`   | `true` (default): imported news is published at once; `false`: it waits as a draft for an admin                               |
| `HIGHLIGHT_IMPORT_ENABLED` | `true` to look for new match highlights on the club's YouTube channel every 30 minutes; `false` in development            |
| `AUTO_POLLS_ENABLED`  | `true` (default): open prediction / player-of-the-match polls every 10 minutes from our own database (no provider calls)      |

```powershell
# 3. Install, create the tables, generate the Prisma client, load demo data
npm ci
npx prisma migrate deploy
npx prisma generate
npx prisma db seed

# 4. Start the API in watch mode
npm run start:dev
```

Open **http://localhost:3000/api/docs** (Swagger) or check **http://localhost:3000/api/v1/health**.

### Demo accounts (created by the seed)

All use the password from `SEED_ADMIN_PASSWORD`.

| Email                                       | Role      | Use it to                                         |
| ------------------------------------------- | --------- | ------------------------------------------------- |
| `admin@culesverse.local`                    | ADMIN     | manage content (`/admin/...`), run the match sync |
| `moderator@culesverse.local`                | MODERATOR | review reports (`/moderation/...`)                |
| `fan1@culesverse.local`, `fan2@…`, `fan3@…` | USER      | comment, vote, review, attend watch parties       |

In Swagger: call `POST /api/v1/auth/login`, copy `accessToken`, click **Authorize**.

### Real fixtures from API-Football (optional)

With `FOOTBALL_API_KEY` set, sign in as admin and call (each costs provider quota):

| Endpoint                                    | Effect                                               | Requests          |
| ------------------------------------------- | ---------------------------------------------------- | ----------------- |
| `POST /api/v1/admin/sync/fixtures`          | imports FC Barcelona's fixtures of `FOOTBALL_SEASON` | 1                 |
| `POST /api/v1/admin/sync/standings`         | imports the tables of those competitions             | 1 per competition |
| `POST /api/v1/admin/sync/matches/{matchId}` | statistics, events and lineups of one match          | 1                 |
| `POST /api/v1/admin/sync/backfill`          | details of up to 40 finished matches that lack them (under a minute; repeat until `remaining` is 0) | 1 per match |
| `POST /api/v1/admin/sync/h2h`               | last 10 meetings with each opponent of this season that is due (H2H tab) | 1 per due opponent |

With `SYNC_ENABLED=true` the same jobs run on a schedule: fixtures every hour, live and
just-finished matches every minute, standings every 3 hours, club information once a day
(04:00) and head-to-head once a day (04:30, only opponents never fetched, with a new meeting,
or older than 30 days) – under 250 provider requests a day.

The match page reads `GET /api/v1/matches/{id}` (now with `phase`, `liveMinute`, `penalties`
and `goals`) and `GET /api/v1/matches/{id}/h2h`; the app refreshes a live match every 30 s.

### Club information (squad, players, transfers)

`POST /api/v1/admin/sync/club` (admin, about 6 provider requests) imports the club's crest, stadium,
head coach, the current squad with photos, every player's numbers in `FOOTBALL_SEASON` and the transfer
history. The app shows them in *News › Club* (an administrator also has an *Update club data now* button
there). With `SYNC_ENABLED=true` it runs every day at 04:00 Vietnam time. Until the first run the
Club tab shows the seed profile and history only.

### News import

`POST /api/v1/admin/news-import` (admin) reads Barça headlines from the club's news sitemap, The Guardian,
Sports Mole and Ara (`src/content/news-import/news-sources.ts`). Each new article is stored with its
title, a short summary, image link, publisher, publish time and the link to the original; links already
stored are skipped. Items are published at once (withdraw one from the app's *Manage news* screen);
with `NEWS_AUTO_PUBLISH=false` they wait there as drafts. With `NEWS_IMPORT_ENABLED=true` the import runs every 30 minutes.

### Highlights

`POST /api/v1/admin/highlight-import` (admin) gives finished matches their highlights from FC Barcelona's YouTube
channel (`src/match/highlights/`). A video is attached only when the clubs, sides and score in its title match the
result. Only the link is stored; the app plays it in YouTube's embedded player. With `HIGHLIGHT_IMPORT_ENABLED=true`
the import runs every 30 minutes. It needs the real fixtures: the seed's made-up matches have no video on the channel,
so the seed adds one sample video instead.

### Community automation

- **Daily quiz**: `GET /api/v1/quizzes/today` builds the day's quiz (Vietnam date) from the question bank on its
  first call: 5 questions, 2 easy / 2 medium / 1 hard, the least recently used first. The seed loads 60 questions;
  administrators manage the bank with `/api/v1/admin/quiz-questions`.
- **Automatic polls**: a prediction poll opens for each scheduled match of the next 7 days and a
  player-of-the-match poll once a match is finished (from our lineup). It runs at start-up and every 10 minutes
  while `AUTO_POLLS_ENABLED=true`; `POST /api/v1/admin/polls/auto` (admin) runs it at once.

## 3. Run the whole backend in Docker

```powershell
docker compose --profile app up -d --build
```

This builds the API image (`Dockerfile`), starts it next to the database, applies pending migrations and
serves the API on port 3000 (`API_PORT=3100` changes the host port). Seed demo data with
`docker compose exec api node prisma/seed.ts`. Stop with `docker compose --profile app down`.

### Production deployment (Azure Container Apps + Neon)

The same image runs at **https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/**
(health: `/api/v1/health`). Step-by-step setup, updates and troubleshooting: [docs/deploy-azure.md](docs/deploy-azure.md).

| Part | Service | Settings |
|---|---|---|
| Database | Neon (free Postgres) | direct (not pooled) connection string with `sslmode=require` |
| Image | Azure Container Registry `culesverse` (Basic) | `culesverse-api:<git short commit>`, built and pushed from a developer machine |
| API | Azure Container App `culesverse-api` (Consumption, region East Asia) | 0.25 vCPU / 0.5 GiB, ingress on port 3000, HTTP redirected to HTTPS, min = max = **1 replica** |

Variables: `NODE_ENV=production`, `PORT=3000`, `FOOTBALL_SEASON`, `SYNC_ENABLED`, `NEWS_IMPORT_ENABLED`,
`HIGHLIGHT_IMPORT_ENABLED`, and
`DATABASE_URL`, `JWT_ACCESS_SECRET` (at least 32 random characters), `FOOTBALL_API_KEY` as references to
Container App secrets. They are entered in the Azure portal only, never committed. Migrations run when the
container starts. One replica always runs, so the API never sleeps and the scheduled jobs run; there is never a
second replica, because each one would run the scheduled sync and news import again.

Until version 1.3 of the app is released, the earlier Render service (`https://culesverse.onrender.com`) still
serves version 1.2 from the same Neon database, with its scheduled jobs turned off.

Production holds **real data only**: the administrator and moderator accounts, the club profile, and what the sync
imports from API-Football. News, history, stories and venues are created by the admin (`/admin/...`).
The database is prepared once from a developer machine (a new PowerShell window, closed afterwards).
`reset-production.ts` empties every table except the migration history, so it asks for the database
host again:

```powershell
$env:DATABASE_URL = "<Neon connection string>"
$env:SEED_ADMIN_PASSWORD = "<strong password>"; $env:SEED_MODERATOR_PASSWORD = "<another strong password>"
npx prisma migrate deploy
node prisma/reset-production.ts --confirm=<host of the Neon connection string>
```

Then sign in as `admin@culesverse.local` and call `admin/sync/fixtures`, `admin/sync/standings`,
`admin/sync/club`, `admin/sync/backfill` (repeat until `remaining` is 0) and `admin/sync/h2h`. Do not run `prisma/seed.ts` against production:
it adds the fake demo users, matches and posts.

The daily quiz needs its question bank. Load the 60 questions once, from the same PowerShell window
(`DATABASE_URL` still set). It deletes nothing and skips questions already in the bank, so it is safe to
run again, e.g. after new questions are added to `prisma/quiz-bank.ts`:

```powershell
npm run quiz-bank:load -- --dry-run
npm run quiz-bank:load
```

The questions are recorded as created by `admin@culesverse.local` (`--admin=<email>` for another
administrator). Until the bank has questions, `GET /quizzes/today` returns 404 and the app hides the quiz.

The History section of the Club tab (FR-02) is empty until its content is loaded. From the same window, once; it
deletes and changes nothing and skips entries already there (same category and title):

```powershell
npm run club-history:load -- --dry-run
npm run club-history:load
```

The 56 entries and their sources are in `prisma/club-history.ts`. No deploy or migration is needed for them to
appear in the app.

In production Swagger is off (`/api/docs` returns 404) and plain HTTP is redirected to HTTPS by the
Container Apps ingress (301).

## 4. Tests

```powershell
npm test            # unit tests (pure business rules), no database needed
npm run test:e2e    # end-to-end tests: real app + PostgreSQL, over HTTP
npm run lint        # oxlint (type-aware)
```

- **Unit tests** sit next to the code (`src/**/*.spec.ts`): grading quizzes, poll lifecycle, rating rounding,
  statistic mapping, sync rules, validation of request bodies...
- **End-to-end tests** (`test/*.e2e-spec.ts`) run against their own database `culesverse_test`
  (created and migrated automatically; override with `TEST_DATABASE_URL`). The development data is never touched.
  Test names start with the requirement they check (e.g. `FR-13 AC: registering twice counts once`).
- [docs/acceptance-tests.md](docs/acceptance-tests.md) maps every acceptance criterion to its automated test
  or to a manual check.

## 5. Project structure

```
src/
  app.module.ts, app.setup.ts, main.ts   root module; prefix, validation, error format (shared with tests)
  common/        auth guards & decorators, errors, pagination, validation, admin helpers
  config/        environment validation (the server refuses to start with a bad .env)
  identity/      register, login, refresh, logout, profile, picture         FR-15, FR-16
  content/       news, history, club, daily stories (+ admin)                FR-01..03, FR-22, FR-25, FR-27
  match/         fixtures, match centre, standings, highlights (+ admin)     FR-04..09, FR-25
    sync/        FootballProvider, API-Football adapter, scheduled sync      Phase 7
  venue/         venues, reviews, watch parties, attendance (+ admin)        FR-10..14, FR-26
  community/     discussions, comments, polls, quiz attempts (+ admin polls) FR-17..22, FR-27
  moderation/    reports, moderator queue, decisions                        FR-23, FR-24
prisma/          schema.prisma, migrations/, seed.ts
test/            end-to-end tests and their helpers
docs/            design changes, acceptance test mapping
```

Each module owns its tables. Moderation does not write comments or reviews itself: it calls the services
exported by the Community and Venue modules (report Table 4.5.1).

### Working with the database

- After pulling: `npx prisma migrate deploy` then `npx prisma generate`.
- Changing the schema: edit `prisma/schema.prisma`, run `npx prisma migrate dev --name <change>`,
  commit the schema and the new migration folder. Never edit a committed migration.

## 6. Security notes

- No secret is committed: `.env` is ignored by Git and by the Docker build; `.env.example` has empty values.
- Passwords are hashed with bcrypt (12 rounds); refresh tokens are stored as SHA-256 hashes, rotated on
  every use, and a reused token revokes all sessions. Five failed sign-ins in 15 minutes return 429.
- Every route requires a valid token unless marked public; roles are checked on the server for every
  moderation and administration request (NFR-06).
- The football provider key stays on the server; only the backend calls API-Football (NFR-05).

## 7. Use of AI tools

This backend was developed with the help of an AI coding assistant, **Claude (Anthropic) in Claude Code**.

- **What the assistant did:** proposed the implementation of each phase (modules, services, DTOs,
  database queries, seed data, the sync job, Dockerfile), wrote unit and end-to-end tests, ran them, and
  explained the code, the design choices and the spec deviations.
- **What the team did:** wrote the requirements and the design (A01 report: FRs, API contracts, database
  schema), decided the scope and the behaviour where the spec was open, reviewed every change, ran the
  tests and the Swagger checks, and made every commit.
- The team is responsible for the submitted code and is able to explain every part of it.
