# Handoff context: Steam game finder for a YouTube series

Paste this file into a new Claude Code session, or tell it to read
`steam_zero_review_finder/CONTEXT.md`.

## Who and what

- The user is a YouTuber and **not a developer**. Give plain-English steps and
  avoid jargon.
- The series is in the style of "Beating Steam's Most Refunded Game": find an
  extreme game on Steam, beat it on camera, and leave a review.
- **Current video: "Beating Steam's Oldest Game"**, featuring **Rag Doll Kung Fu**.
- Original concept, still useful later: find a game with **zero reviews**, beat
  it, and leave the first-ever review.

## What's in this folder (branch `claude/steam-zero-review-finder-lxwud3`)

- `zero_review_finder.py` is a single-file Python 3 tool whose only dependency
  is `requests`. Commands:
  - `scan [--sample N] [--source auto|applist|search] [--verify]` scans Steam and
    is resumable. Its state lives in `data/` (gitignored):
    - `applist.json` holds the app ID list and a paging cursor.
    - `checked_games.csv` has one row per checked app. It is append-only; the
      newest row per app ID wins.
    - `zero_review_games.csv` is the output.
  - `list` takes filters `--free/--paid --max-price --min-age-days --windows
    --no-early-access --search` and `--sort/--limit/--out`.
  - `roulette` shows a slot-machine animation and re-checks the pick live before
    showing it. It remembers past picks in `data/already_picked.txt`. It accepts
    the same filters plus `--open` and `--allow-repeats`.
  - `reset-history` clears the roulette history.
- `README.md` holds the plain-English instructions for the user.
- Tested in the cloud: a 1,500-game sample, interrupt and resume, `list` and
  `roulette` all worked.

## Steam endpoints (verified live in November 2026)

| Purpose | Endpoint | Key? | Notes |
|---|---|---|---|
| App list (old) | `ISteamApps/GetAppList/v2` | - | **Dead, returns 404** |
| App list | `IStoreService/GetAppList/v1` | **yes** (`STEAM_API_KEY` env var) | `include_games=true`, `max_results=50000`, page with `last_appid` |
| **Best: full game list with details** | `IStoreQueryService/Query/v1?input_json=...` | **no** | 1,000 games per call; about 141 calls covers all ~140k released games in about 5 minutes. **Must pass `"sort": 2`** (app ID order). Without it the pages overlap and about 45k games are missed. |
| Details for given IDs | `IStoreBrowseService/GetItems/v1?input_json=...` | no | Max 100 IDs per call (250 is rejected). Returns type, reviews, release, platforms, price, developer and description. |
| Reviews (old) | `store.steampowered.com/appreviews/<id>?json=1` | - | **Retired 22 Oct 2026, now 302s to the store front** |
| Reviews (new) | `IUserReviewsService/GetAppReviews/v1?appid=X` | no | `query_summary.total_reviews`. The `language` param is ignored (counts only English), so use it as a second check only. |
| Store search | `store.steampowered.com/search/results/?infinite=1&category1=998` | no | Works, but gets rate-limited (HTTP 429). Sorting gets jumbled deep into the results. Avoid it for full scans. |
| appdetails | `store.steampowered.com/api/appdetails?appids=X` | no | About 200 calls per 5 minutes, one app per call. Too slow for scans; fine for single lookups. |

Query and GetItems use this request body:

```json
{"query": {"start": 0, "count": 1000, "sort": 2,
           "filters": {"released_only": true, "type_filters": {"include_games": true}}},
 "context": {"language": "english", "country_code": "US"},
 "data_request": {"include_basic_info": true, "include_release": true,
                  "include_platforms": true, "include_reviews": true}}
```

Useful fields in the response:
- `type`: 0 game, 4 DLC, 6 software, 10 hardware, 11 soundtrack.
- `reviews.summary_filtered.review_count` covers all languages.
- `release.steam_release_date`, `release.original_release_date` and `release.is_coming_soon`.
- `platforms.windows` and `platforms.vr_support.vrhmd_only` (true means VR-only).
- `is_free`.
- `best_purchase_option.final_price_in_cents` and `original_price_in_cents`.
- `basic_info.developers[].name` and `basic_info.short_description`.
- `related_items.parent_appid`, which marks alternate editions.

## Gotchas found: false "0 reviews" hits

- Alternate editions and legacy entries share reviews with the main game but
  show 0. Examples: Jagged Alliance 2 Gold (1620) and Oblivion GOTY Deluxe 2009
  (900883). Filter them out when any of these hold:
  - `related_items.parent_appid` is set;
  - the short description is empty;
  - the game is not free and has no price;
  - the name matches add-on, DLC or bundle.
- **Total War: Shogun 2 (34330) showed 0 in GetItems but actually has about 22,800
  reviews.** Always re-check finalists with GetAppReviews and the store page HTML
  ("No user reviews"). For the age gate, send cookies `birthtime=0`,
  `wants_mature_content=1` and `lastagecheckage=1-0-1900`.
- About 545 zero-review games are VR-only; the user doesn't want those.

## TODO: suggested next change to the tool (not done yet)

1. Make `IStoreQueryService/Query` (with `sort: 2`) the default no-key source.
   That turns the full scan from 1 to 2 hours into about 5 minutes.
2. Add a `vr_only` column and a `--no-vr` filter.
3. Add the false-hit filters above, and re-check with GetAppReviews before
   writing results.
4. Optionally add an `oldest` command that sorts by `steam_release_date` or
   `original_release_date`.

## Research results (from a full scan of all 140,414 released games)

**The oldest game by date added to Steam is Rag Doll Kung Fu (app 1002). This
is the chosen game for the video.**
- Added 12 Oct 2005. Its store page says "THE FIRST EVER NON VALVE GAME TO
  APPEAR ON THE STEAM PLATFORM!"
- By Mark Healey, who later co-created LittleBigPlanet.
- $0.99, 83 reviews, Windows only, no achievements.
- Single-player rounds with Kung Fu movie cutscenes; that's what to "beat".
- Built for Windows 98/XP, so test that it runs on modern Windows before filming.
- Steam lists Half-Life (1998) as the oldest, but Valve backdated its own games;
  Steam launched in 2003. Use this as the video's hook.
- After it: Darwinia (Dec 2005), Dangerous Waters, Space Empires IV Deluxe
  (Feb 2006), Red Orchestra: Ostfront (Mar 2006). These are possible sequel
  episodes.

**The oldest by original release date** is Solo Flight (1983, $0.90, 16 reviews).
Also from the 1980s: Decision in the Desert (1985, 5 reviews) and Sorcerer Lord
(1987, 3 reviews). Ignore "Aeve: Zero Gravity", whose "1970" date is a placeholder.

**The oldest with zero reviews (non-VR, triple-checked)** is Man Alive (May 2015,
Early Access, likely abandoned). The oldest full release with zero reviews is
Save the Creatures (Oct 2015, $1.99).

## Video plan: "Beating Steam's Oldest Game"

1. **Hook:** "Steam says the oldest game is Half-Life... but Steam didn't exist
   until 2003." Reveal Rag Doll Kung Fu.
2. **History:** 2005, a solo developer, $0.99, 83 reviews in 21 years.
3. **Getting a 2005 game to run**, if it fights back.
4. **Playthrough** of the single-player mode and cutscenes.
5. **The win**, then leave review #84 on camera.
6. **Tease the next episode** with Darwinia.

**Thumbnail** in the style of "Beating Steam's Most Refunded Game": stacked
Steam-style cards reading "Added Oct 12, 2005", "First non-Valve game on
Steam", "83 reviews in 21 years" and "$0.99", with the big caption "steam's
oldest game". The user is making the thumbnail themselves.
