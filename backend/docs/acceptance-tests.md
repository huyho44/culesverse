# Acceptance tests (backend)

Each acceptance criterion of the A01 report (Section 2.3.2 and Table 2.4.1) is checked either by an
**automated end-to-end test** (`npm run test:e2e`, real app + PostgreSQL over HTTP) or by a **manual check**
(Swagger or the Android app). Test names start with the requirement they verify.

Legend: ✅ automated · 🖐 manual · 📱 checked in the Android client (outside this repository)

## Functional requirements

| FR | Priority | Acceptance criterion (summary) | How it is verified |
|---|---|---|---|
| FR-01 | Must | Feed lists published items, newest first, with publisher, date, official label; detail shows text and source | ✅ `content.e2e-spec.ts` › FR-01 news (4 tests) |
| FR-02 | Must | A category shows only its items; milestones chronological; date/period and source shown | ✅ `content.e2e-spec.ts` › "AC: a category shows only its items…", "legends have a period instead of a date…" · `club-history.spec.ts` (every entry has a source, valid dates) · `ClubFormatTest` (date or period shown) |
| FR-03 | Could | Club overview shows name, background, summary | ✅ `content.e2e-spec.ts` › "FR-03 AC" |
| FR-04 | Must | A filter shows only matches in that state; teams, competition, kickoff, status; final score when supplied | ✅ `match.e2e-spec.ts` › "FR-04 AC", "C-02" · 📱 time-zone label |
| FR-05 | Must | Details show teams, competition, kickoff, status; a missing score is never 0–0 | ✅ `match.e2e-spec.ts` › "FR-05 AC" |
| FR-06 | Must | Each statistic for both teams; not supplied = unavailable, never 0; not started = "not available yet" | ✅ `match.e2e-spec.ts` › "FR-06 AC / C-03", "FR-06 AC: a match that has not started" · ✅ unit `api-football.mapper.spec.ts` |
| FR-07 | Must | Match page lists published highlights; opening plays or opens the source | ✅ `match.e2e-spec.ts` › "FR-07 AC", "A-16" · ✅ unit `highlight-matcher.spec.ts`, `highlight-import.service.spec.ts` · ✅ Android unit `MatchFormatTest` (video links) · 📱 playback, full screen, removed video, no connection (emulator, 2026-12-12) |
| FR-08 | Should | Timeline in match order; starters vs substitutes, formation; missing data = unavailable | ✅ `match.e2e-spec.ts` › "FR-08 AC" (2 tests) |
| FR-09 | Should | Standings of a supported competition; none = unavailable | ✅ `match.e2e-spec.ts` › "FR-09 AC" |
| FR-10 | Must | City shows only its published venues; selecting a match identifies venues screening it | ✅ `venue.e2e-spec.ts` › FR-10 (3 tests), "A-14" · ✅ Android unit `VenueFeedTest` (venues showing the match stay first when sorted by distance) · 📱 permission denied |
| FR-11 | Must | Name, address, supplied details and screenings; directions open Maps | ✅ `venue.e2e-spec.ts` › "FR-11 AC" · ✅ Android unit `VenueFeedTest` (directions link) · 📱 Google Maps opens the route |
| FR-12 | Must | Only upcoming published parties; match, venue, start time; withdrawn not listed | ✅ `venue.e2e-spec.ts` › "FR-12 AC" |
| FR-13 | Must | Count visible to all; register once (repeat does not increase); cancel decreases; attendees never listed | ✅ `venue.e2e-spec.ts` › FR-13 (3 tests) + "C-05: PARTY_STARTED" |
| FR-14 | Must | Valid review appears; second submission edits instead; empty state; hidden reviews excluded from list and average | ✅ `venue.e2e-spec.ts` › FR-14 (6 tests) · ✅ `moderation.e2e-spec.ts` › "UF-08" |
| FR-15 | Must | Register, sign in, sign out | ✅ `identity.e2e-spec.ts` (7 tests: register, duplicate, C-01, same error, rotation, logout, lockout) |
| FR-16 | Should | View and edit own profile only | ✅ `identity.e2e-spec.ts` › "FR-16" (2 tests) and "FR-16 / A-18: profile picture" (3 tests) · ✅ `venue.e2e-spec.ts` › "A-19" (3 tests: own watch parties, own reviews, counters) |
| FR-17 | Should | Visible comments with author name and time; empty state | ✅ `community.e2e-spec.ts` › "FR-17 AC" |
| FR-18 | Should | Valid submission creates one comment; whitespace rejected; a retry creates at most one | ✅ `community.e2e-spec.ts` › "FR-18 AC" (2 tests) + closed discussion |
| FR-19 | Could | Reply under parent; edit own; delete removes text; others' comments denied | ✅ `community.e2e-spec.ts` › FR-19 (3 tests) |
| FR-20 | Could | Topic comments with the same rules | ✅ `community.e2e-spec.ts` › "FR-20 AC" · ✅ "A-13: topics are ordered by latest activity…", "A-13: match threads list live, then the next week…" · ✅ unit `community-feed-rules.spec.ts` |
| FR-21 | Should | One vote per poll, repeat does not change totals; results after voting; closed poll shows results, no votes | ✅ `community.e2e-spec.ts` › FR-21 (2 tests) · ✅ "D-06 polls opened by the community job" (3 tests) · ✅ unit `auto-poll-rules.spec.ts` |
| FR-22 | Should | Story readable; registered user submits today's quiz (A-13) and sees score and explanations | ✅ `content.e2e-spec.ts` › "FR-22 daily story and daily quiz" (6 tests) · ✅ unit `quiz-grading.spec.ts`, `daily-quiz-rules.spec.ts` · 📱 `CommunityFeedTest` |
| FR-23 | Must | Report recorded with reason, enters the queue, receipt confirmed | ✅ `moderation.e2e-spec.ts` › "FR-23 AC" |
| FR-24 | Must | Queue shows content, reason, status; decision resolves; hidden content not public; members denied, state unchanged | ✅ `moderation.e2e-spec.ts` › FR-24 (4 tests, one about removing a picture) |
| FR-25 | Must | Publish with title and source; match content references an existing match; withdraw removes; official label | ✅ `admin.e2e-spec.ts` › FR-25 (5 tests) · ✅ Android unit `ContentFormTest`, `AdminRequestsTest`, `NewsLinkTest` · 📱 history and highlights: add, edit, publish, withdraw, missing source, wrong date, video preview (emulator, 2026-12-12) |
| FR-26 | Must | Venue with name, city, address; party references existing match and venue; withdraw removes; registered users see "cancelled" | ✅ `admin.e2e-spec.ts` › FR-26 (5 tests, incl. photo upload A-15) · ✅ unit `venue-photo.spec.ts` · ✅ Android unit `VenueFormTest`, `ServerImageUrlTest` · 📱 position found from the address, photo from the gallery |
| FR-27 | Should | Poll with ≥ 2 options, open and close keeping results; quiz questions managed in the bank (A-13); question without exactly one correct answer rejected | ✅ `admin.e2e-spec.ts` › FR-27 (2 tests) · ✅ unit `admin-poll-rules.spec.ts`, `daily-quiz-rules.spec.ts` |

## Non-functional requirements (backend part)

| NFR | What the backend guarantees | How it is verified |
|---|---|---|
| NFR-02/03 | Lists are cacheable (stable cursors, `lastSyncedAt`); errors are machine-readable codes | ✅ pagination tests in each e2e file · 📱 offline cache and retry |
| NFR-04 | Missing values are `null` (never 0 or ""), timestamps are UTC ISO 8601 | ✅ FR-01, FR-05, FR-06 tests above |
| NFR-05 | No secret in the repository or the Docker image; provider key only on the server | 🖐 `git ls-files` contains no `.env`; `.dockerignore` excludes `.env`; image check `ls -a /app` |
| NFR-06 | Identity and role checked on every protected write; rejected requests change nothing | ✅ `identity` (FR-16), `venue` (review owner), `community` (FR-19), `moderation` (FR-24), `admin` (NFR-06) |
| NFR-01, 07, 08+ | Response time on device, permissions, platform | 📱 Android client |

## Manual checks with Swagger (smoke test before a demo)

Run `npx prisma db seed`, start the API, open `http://localhost:3000/api/docs`.

| # | Step | Expected |
|---|---|---|
| M-01 | `GET /health` | `{ "status": "ok" }` |
| M-02 | `POST /auth/login` as `fan1@culesverse.local`, Authorize | 200, token pair |
| M-03 | `GET /news`, `GET /matches?status=upcoming`, `GET /venues?city=Ho Chi Minh City` | Seeded data, `{ items, nextCursor }` |
| M-04 | `PUT /watch-parties/{id}/attendance` twice | `attendeeCount` increases once |
| M-05 | Sign in as `moderator@…`, `GET /moderation/reports` | Pending seeded reports |
| M-06 | Sign in as `admin@…`, `GET /admin/news?status=DRAFT` | The seeded draft |
| M-07 | Same request as fan1 | 403 `FORBIDDEN` |
| M-08 | `GET /quizzes/today` (guest), then as fan1 `POST /quizzes/{id}/attempts` | 5 questions without answers; then score + explanations; a second POST is 409 `ALREADY_ATTEMPTED` |
| M-09 | As admin `POST /admin/polls/auto`, then `GET /polls` | Counts of opened polls; prediction / MOTM polls with `kind` and a `match` card |
| M-10 | `GET /discussions?type=MATCH`, `GET /discussions?type=TOPIC` | Live/upcoming match threads first; topics by latest comment, with `latestComment` |
| M-11 | As admin `POST /admin/highlight-import` twice, then `GET /matches?status=completed` | First call: `created` > 0 with the real fixtures; second: 0. Matches with a video have `highlightCount` 1 |

## Counts (last run)

- Unit tests: `npm test` → 30 files, 215 tests.
- End-to-end tests: `npm run test:e2e` → 7 files, 100 tests.
- Android unit tests: `gradlew testDebugUnitTest` in `android/` → 13 classes, 71 tests.
