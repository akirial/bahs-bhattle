# Steam Zero-Review Game Finder

Finds games on Steam with **exactly zero user reviews**, so you can play one and
leave the first-ever review. It also has a "roulette" mode that picks one game at
a time with a spinning animation, which looks good on camera.

## One-time setup

1. **Install Python.** Go to https://www.python.org/downloads/ and install the
   latest version. On Windows, **tick "Add Python to PATH"** on the first screen
   of the installer.
2. **Open a terminal in this folder.**
   - Windows: open the `steam_zero_review_finder` folder in File Explorer, click
     the address bar, type `cmd` and press Enter.
   - Mac: right-click the folder in Finder, then choose *Services → New Terminal at Folder*.
3. **Install the one thing the script needs.** Type this and press Enter:

   ```
   python -m pip install -r requirements.txt
   ```

   (On a Mac, use `python3` instead of `python` in every command here.)

## Step 1: test run (about 1 minute)

```
python zero_review_finder.py scan --sample 300
```

This checks 300 games and prints each zero-review game it finds. If you see
names scrolling by and **"Done."** at the end, everything works.

## Step 2: full scan (about 1 to 2 hours)

```
python zero_review_finder.py scan
```

- You can **close it or press Ctrl+C at any time.** Run the same command again
  and it continues where it stopped.
- Results are saved in the `data` folder:
  - `zero_review_games.csv` lists every zero-review game. It opens in Excel or
    Google Sheets.
  - `checked_games.csv` lists every game that was checked, so it never has to
    re-check one.
- To start over with fresh data later, delete the `data` folder.

## Step 3: browse the results

```
python zero_review_finder.py list --min-age-days 365 --windows
```

Filters you can mix and match (they work with `list` and `roulette`):

| Filter | What it does |
|---|---|
| `--free` | only free games |
| `--paid` | only paid games |
| `--max-price 5` | only games costing $5 or less |
| `--min-age-days 90` | only games released at least 90 days ago |
| `--windows` | only games that run on Windows |
| `--no-early-access` | skip Early Access games |
| `--search horror` | only games with "horror" in the name or description |

Extra options for `list`:
- `--sort oldest`, `--sort newest`, `--sort price` or `--sort name` changes the order.
- `--limit 0` shows every match.
- `--out my_list.csv` saves the matches to a file.

## Step 4: roulette (for the camera)

```
python zero_review_finder.py roulette --min-age-days 180 --windows --max-price 10 --open
```

- It spins, lands on one game, and **re-checks with Steam right then** that the
  game still has 0 reviews.
- Press **Enter** to spin again, or type **q** and press Enter to quit.
- `--open` opens the game's store page in your browser.
- It remembers what it already picked, so you won't get the same game twice. To
  forget that history:

  ```
  python zero_review_finder.py reset-history
  ```

**Tip:** make the terminal window big and the font large before recording.

## Optional: a free Steam API key (makes the scan more complete)

Without a key, the tool lists games through Steam's store search. That works, and
it's what the test run used. With a key, it uses Steam's official app list instead.

1. Log in at https://steamcommunity.com/dev/apikey. Your Steam account must
   have spent at least $5 on Steam.
2. For "Domain Name" type anything, for example `localhost`. Click Register, then
   copy the key.
3. Set it in the terminal **before** running the scan:
   - Windows: `set STEAM_API_KEY=your_key_here`
   - Mac/Linux: `export STEAM_API_KEY=your_key_here`

   This lasts until you close that terminal window.
4. Keep the key private: don't show it on camera or paste it anywhere public.

## Good to know

- **Always look at the store page before filming.** Steam's review numbers can
  lag a little, and someone could review the game minutes before you do.
- Prices are current US prices, including any sale.
- DLC, soundtracks, demos, tools, software and videos are skipped automatically.
  Games that aren't released yet are skipped too.
- The script pauses between requests and retries automatically if Steam slows
  it down, so you don't need to do anything when you see a "retrying" message.

## Technical notes (Steam endpoints, November 2026)

| Purpose | Endpoint | Key? |
|---|---|---|
| App list | `IStoreService/GetAppList/v1` (the old `ISteamApps/GetAppList/v2` now returns 404) | yes |
| App list fallback | `store.steampowered.com/search/results` (Games category) | no |
| Details and review counts, 100 per call | `IStoreBrowseService/GetItems/v1` | no |
| Second review check | `IUserReviewsService/GetAppReviews/v1` (Valve switched off the old `store.steampowered.com/appreviews/<id>?json=1` on 22 Oct 2026) | no |

`appdetails` is not used. It allows only about 200 calls per 5 minutes, one game
per call, which would make a full scan take days.
