# Design changes since A01

The backend is implemented against the A01 report (Chapter 2 requirements, Section 5.1 database,
Section 5.2 API). This log lists every place where the implementation differs from, or adds to, that design,
with the reason. Items marked **[spec gap]** fill in behaviour the report left open.

## 1. Database schema

| # | Change | Reason |
|---|---|---|
| D-01 | New column `matches.details_synced_at timestamptz NULL` (migration `20261201091119_match_details_synced_at`) | The sync job must know whether a match's statistics/events/lineups were fetched after the final whistle, so it fetches each finished match once more and then stops (no request is spent on data that can no longer change). |
| D-02 | New column `quiz_questions.explanation varchar(500) NULL` (migration `20261201092553_quiz_question_explanation`) | FR-22 returns "any supplied explanations" with the score; the A01 schema had no place to store them. |
| D-03 | Competition `provider_ref` is `"<league id>:<season>"` | One row per competition per season, so standings of different seasons never mix. |
| D-04 | Club information (migration `20261204165950_club_info`): new nullable `club_profile` columns (`logo_url`, `stadium_city`, `stadium_capacity`, `stadium_image_url`, `coach_name`, `coach_photo_url`, `coach_nationality`, `coach_birth_date`, `coach_since`, `club_synced_at`); new tables `players` (unique `provider_ref`, `in_squad`), `player_season_stats` (unique `player_id, season, competition_ref`; every number nullable) and `transfers` (unique `provider_key`, `direction` IN/OUT, `other_team_name` nullable); enums `player_position`, `transfer_direction` | Team decision 2026-12-04: "Club History" becomes "Club information" (profile, coach, squad, players, transfers) with charts. The data comes from API-Football once a day and is stored, so the app only reads our database (NFR-05) and works within the 8 s limit. A missing provider value stays NULL (FR-06). |
| D-05 | Match centre (migration `20261204175914_match_centre`): `matches.phase` (enum `match_phase`: FIRST_HALF … AFTER_PENALTIES), `matches.elapsed`, `matches.elapsed_extra`, `matches.home_penalties`, `matches.away_penalties`; `competitions.logo_url`; `lineup_players.player_ref`, `photo_url`, `grid` ("row:column" on the pitch); `teams.h2h_synced_at`; new table `head_to_head_matches` (unique `provider_ref`, both teams, competition name/logo, season, kick-off, score, penalties). CHECKs: elapsed ≥ 0, penalties both null or both ≥ 0, H2H teams differ, H2H scores ≥ 0 | Team decision 2026-12-05: the Fixtures tab becomes a Matches tab with a match centre (live minute, half-time/full-time, shoot-out result, competition logo, lineup on a pitch with photos, head-to-head). `status` stays the coarse state the lists filter on; `phase` is the provider's finer state. Past meetings are stored by a daily job so the app only reads our database (NFR-05). Missing values stay NULL (FR-06). |

`docs/schema.sql` and report Section 5.1.2 should be updated with D-01, D-02, D-04 and D-05.

## 2. API additions (not in the endpoint catalog, Table 5.2.2)

| # | Endpoint / field | Reason |
|---|---|---|
| A-01 | `GET /admin/{news,history,stories,highlights,venues,watch-parties,polls}?status=` | The catalog only has POST/PATCH, so the admin app could not find drafts again to edit and publish them (FR-25..27). Administrators only. |
| A-02 | `POST /admin/sync/{fixtures,details,standings,matches/:id}` | Run the match sync on demand (first import, demo) instead of waiting for the schedule. Administrators only. |
| A-03 | `GET /venues/{id}` → `myReview` | Per-user field (convention 5.2.1): tells the app whether to offer "write" (POST) or "edit" (PATCH /reviews/{id}). |
| A-04 | `GET /watch-parties/{id}` → `attending`, `hasStarted`, `cancelled` | `attending` is the caller's state (null for guests); `hasStarted` drives the attend button (C-05 `PARTY_STARTED`); `cancelled` implements FR-26 "registered users see it marked as cancelled". |
| A-05 | `GET /stories/*` → `myAttempt.review` (correct option + explanation per question) | Only for users who already took the quiz, so they can review it after reopening the app (one attempt per user). Nothing is revealed before an attempt. |
| A-06 | `GET /discussions/{id}/comments` → `discussion` block next to `items` | The catalog has no `GET /discussions/{id}`; the app needs the title and `isOpen` to show or hide the composer. |
| A-07 | `GET /matches/{id}` → `highlightCount`, `watchPartyCount`, `stadium` | Catalog: "match details with discussionId and counts of highlights and watch parties". Counts equal what the corresponding lists return. |
| A-08 | C-09 response → `alsoResolvedReportIds` | Shows which other pending reports on the same target the decision resolved (additive field). |
| A-09 | `GET /polls` items → `resultsVisible` | Makes explicit why `voteCount`/`totalVotes` are null before voting (FR-21). |
| A-10 | `POST /admin/news-import` and a 30-minute news import job | FR-01 asks for *sourced* club news. Headlines, a short summary, an image link and the link to the original are read from four feeds (club news sitemap, The Guardian, Sports Mole, Ara) so the feed looks like other sports apps; the full article stays on the publisher's site. Administrators only. |
| A-11 | `GET /club` → `logoUrl`, `stadiumCity`, `stadiumCapacity`, `stadiumImageUrl`, `coach`, `syncedAt`; new `GET /club/squad`, `GET /club/players/{id}`, `GET /club/transfers?direction=IN\|OUT`; `POST /admin/sync/club` and a daily club sync job (04:00 Vietnam time) | Club information tab (D-04). `/club/squad` returns in one response everything the overview draws: the squad in position order with season totals, players per position and the top 5 per metric (goals, assists, appearances, minutes, rating). Public, like `/club`. The admin trigger runs the sync now (about 6 provider requests); provider problems return 503, a running sync 409. |
| A-12 | Match lists and `GET /matches/{id}` → `phase`, `liveMinute { elapsed, extra }` (only while LIVE), `penalties`, `competition.logoUrl`; `GET /matches/{id}` → `goals { home[], away[] }` (scorer, minute, extra, type); lineups → `photoUrl`, `grid`; new `GET /matches/{id}/h2h` (`{ matchId, available, summary { played, homeWins, draws, awayWins }, meetings[] }`, the last 10 meetings before kick-off); `POST /admin/sync/h2h` and a daily H2H job (04:30 Vietnam time) | Match centre (D-05, M-07). All fields are additive, so older app builds keep working. `goals` is worked out from the stored events; an own goal is listed under the team it counted for. H2H is public like the other match sections; the admin trigger returns `{ opponents, due, synced, stoppedBy }`, 503 on provider problems and 409 while running. |

## 3. Behaviour decisions

### Content
- **[spec gap]** `GET /history` returns `{ items, nextCursor: null }` in one page: history has tens of rows.
- **[spec gap]** "Today's story" is the newest published story whose `publishDate` ≤ today in **Vietnam time (UTC+7)**; future stories stay hidden until their day.
- News with a null `publisher` or `publishedAt` (allowed by 5.1.2) are still listed, after the dated ones (NFR-04 "unavailable" state).
- Imported news is **published at once** by default, like other sports apps (team decision 2026-12-04); an administrator can withdraw any item (FR-25). `NEWS_AUTO_PUBLISH=false` saves it as `DRAFT` instead. It keeps the source's own `publishedAt`. An article whose `source_url` is already stored (any status) is never imported again, so a withdrawn item does not come back. The club's sitemap has no picture or summary, so they are read from the article's Open Graph (link-preview) tags.

- Club information (A-11): the season shown is `FOOTBALL_SEASON`. A player's season totals add up the competitions that supplied a number (a total is null when none did); the season rating is the competitions' ratings weighted by appearances. Rating leaders need at least 5 appearances. Former players who played this season still count for the leaders but are not listed in the squad (`in_squad = false`).
- Club sync: everything is fetched before anything is written, so a provider failure keeps yesterday's data. The profile keeps the name, founding year and stadium name already stored (seed/admin) and only adds the provider's extra facts. The head coach is the coach whose open spell at the club started last. Provider ratings outside 1–10 (e.g. "0") are stored as null. Transfers are only inserted, never changed; a move repeated by the provider within 7 days (same player, direction and club) is stored once, with the earliest date.

### Match
- **[spec gap]** Tabs: `POSTPONED` is listed under *upcoming*, `CANCELLED` under *completed* (with a null score).
- **[spec gap]** Events and lineups use the C-03 shape `{ matchId, available, … }` so the app can show "unavailable" (FR-08); highlights use the list shape `{ items, nextCursor: null }`.
- Statistics: `available: false` before kick-off, and also when the provider supplied none.
- A competition whose standings come back empty from the provider (cups) is marked `has_standings = false` automatically.
- Head-to-head (A-12): opponents are the clubs Barça meets this season. An opponent's meetings are fetched again when never fetched, when a meeting has finished since the last fetch, or after 30 days; one daily run uses at most one request per due opponent (250 ms apart) and stops at the first provider error. A meeting decided on penalties counts as a draw in the summary (the shoot-out result is shown next to it). Seed matches are never synced.

### Venues and watch parties
- **[spec gap]** Venues are ordered by name; with `matchId`, venues screening that match come first (C-04). The app re-orders by distance on the device.
- **[spec gap]** `nextScreening` prefers the party for the selected match.
- Watch-party `capacity` is shown but not enforced: FR-13 says registration is a non-binding intention, and C-05 has no "full" error.
- FR-14 says a later submission "replaces the earlier one"; per C-06 a second POST returns `409 ALREADY_REVIEWED` and the user edits with `PATCH /reviews/{id}` (team decision recorded in A01 notes).
- A review hidden by a moderator can be neither edited (404) nor replaced (409).

### Community
- **[spec gap]** Replies are one level deep: the parent must be a visible top-level comment of the same discussion (400 `INVALID_PARENT`).
- **[spec gap]** A deleted or hidden top-level comment stays as a placeholder (`content: null`, `author: null`) only if it still has visible replies.
- **[spec gap]** Reusing a `clientRequestId` in another discussion returns `409 CONFLICT` instead of silently ignoring the new comment.
- **[spec gap]** Editing a comment in a closed discussion returns `409 DISCUSSION_CLOSED`; deleting is always allowed. `DELETE /comments/{id}` returns 204 and is idempotent.
- A repeated vote (same or another option) returns `409 ALREADY_VOTED`. An `OPEN` poll whose `closesAt` has passed is treated as `CLOSED` everywhere.
- One quiz attempt per user (`409 ALREADY_ATTEMPTED`); scoring is done on the server.

### Moderation
- Moderation routes accept the **MODERATOR** role only (catalog "Access: Moderator", NFR-06); administrators get 403.
- A decision (HIDE or DISMISS) also resolves the other pending reports on the same target, each with its own decision row.
- Reporting content that is hidden, deleted or missing returns 404 (C-08 "must be visible to the reporter").

### Administration
- Every created item starts as `DRAFT`; `PATCH {"status"}` publishes or withdraws it. Nothing is deleted.
- The required "source" of a news item (FR-25) is its `publisher`.
- Polls go `DRAFT → OPEN → CLOSED` only; options can change only while `DRAFT`; a closed poll is frozen (FR-27 "retains its results").
- A quiz cannot be replaced or removed once someone has taken it (409).
- A watch party's `startsAt` and a poll's `closesAt` must be in the future.

### Identity
- Five failed sign-ins for an email within 15 minutes return `429 RATE_LIMITED` (team decision).

## 4. Technical

| # | Change | Reason |
|---|---|---|
| T-01 | NestJS **12** (ESM) with **Vitest**, instead of NestJS 11 with Jest | The project was scaffolded with the current Nest CLI. |
| T-02 | Football data from **API-Football**, season **2026** (2026/27) on the **Pro plan**; development used season 2024 on the free plan | The free plan only serves 2022–2024; the team bought the Pro plan (until 2027-01-04) to show the current season (report Table 4.4.1 to be updated). The provider sits behind `FootballProvider`, so another source can replace it. |
| T-03 | Scheduled sync off by default (`SYNC_ENABLED=false`) | Developers restarting the server never spend provider quota; production turns it on. |
| T-04 | `prisma` CLI is a runtime dependency | The Docker container applies pending migrations at start-up (`prisma migrate deploy`). |
| T-05 | Deployed on **Azure Container Apps** (Consumption, East Asia, one replica always running; image in Azure Container Registry) with **Neon** (free PostgreSQL); the Android release build (1.3+) points at `https://culesverse-api.icystone-0cd24900.eastasia.azurecontainerapps.io/api/v1/`. Until 2026-12-11 the API ran on **Render** (free Docker web service, app 1.2) | The existing Dockerfile runs unchanged on both, and both give HTTPS (NFR-05). Render free slept after 15 minutes idle and took about a minute to wake, so the first request after a pause exceeded the 8 s app timeout and the scheduled sync did not run while asleep. Azure (paid from the Azure for Students credit, a few USD per month) keeps one replica running: no cold start, and the `@Cron` jobs (FR-05 live scores, news import) really run. `max replicas = 1` so the scheduled jobs never run twice. Neon was kept, so no data was moved. Steps: `docs/deploy-azure.md`. |
| T-06 | Sync timings for the Pro plan: fixtures every hour, live/just-finished match details every minute, standings every 3 hours; backfill up to 40 matches per call with 250 ms between requests | The Pro plan allows 7,500 requests/day and 300/minute (free: 100/day, 10/minute). The schedule uses under 200 a day and keeps a live score at most one minute old (FR-05). |

## 5. Android client

| # | Change | Reason |
|---|---|---|
| M-01 | Manual dependency injection (`AppContainer` in `CulesApp.kt`) instead of Hilt; ViewModels call the repository interfaces directly (no use-case classes) | Small team and app: one file shows every object the app creates, and the domain layer (models + repository interfaces) still keeps the UI away from Retrofit and Room. ViewModels take interfaces, so tests can pass fakes. |
| M-02 | The last selected city is remembered by the venue cache (`cached_venues.city`), not a separate DataStore key | Report 5.1.4 keeps "venues of the last selected city"; storing the city with those rows means the Venues screen reopens on that city offline without a second store that could disagree. |
| M-03 | `sync_state.last_success_at` / `last_attempt_at` are epoch milliseconds (SQLite INTEGER) | SQLite has no timestamp type; the values are only compared and shown as "x min ago". |
| M-04 | `cached_matches` key is (`list_key`, `id`) with `list_key` = upcoming / live / completed | One saved first page per Fixtures tab; a match that moved to another tab can still be in the older copy of its previous tab. |
| M-05 | One 8-second OkHttp `callTimeout` for every request (NFR-03), reported as error code `TIMEOUT` | Covers connect, token refresh and reading the body together, so no screen waits longer than 8 s before offering Retry. |
| M-06 | The News tab's "Club History" tab is now **"Club"**: sections Overview (stadium, crest, coach card, squad-by-position bar, season leaders chart), Squad (photo grid by position), Transfers (arrivals/departures) and History (the former tab, unchanged); a new Player screen (`player/{id}`) with bio, season tiles, rating meter and per-competition bars and table. Charts are plain Compose layouts (no chart library) | Team decision 2026-12-04 (A-11, D-04). History (FR-02) and the profile (FR-03) stay; the rest adds the club information. Chart rules: one hue for one series, legend for two or more, numbers always printed and also listed in a table; the 4 position colours were checked with a colour-blind palette validator. |
| M-07 | The **Fixtures** tab is now **Matches** (Upcoming / Live / Completed): cards with both crests, kick-off time in the centre before the match, the score with a pulsing live dot and minute ("67′", "45+2′"), "HT" or "FT". The match page has a blue header (competition logo, kick-off, crests, score and state, scorers per side, or kick-off time and countdown) and seven tabs: Overview (key moments, four stats, highlights, watch parties), Key events (timeline with an icon per event type), Stats (comparison bars), Lineup (both elevens on one pitch with photos and numbers, substitutes below), Standings (both clubs highlighted), H2H (summary bar and last meetings) and Comments (the match discussion inline). Live pages and lists refresh every 30 s while on screen; the score briefly glows when it changes. Room cache version 2 | Team decision 2026-12-05 (D-05, A-12). Replaces the separate Fixtures/Match/Standings screens' layout; FR-05..FR-09 and FR-16/17 keep their acceptance criteria. Polling stops when the app is in the background (`repeatOnLifecycle(STARTED)`) and only runs while a match is live or within 5 minutes before / 3 hours after kick-off, so it costs no requests otherwise. Home/away are told apart by colour **and** side, never colour alone. |
