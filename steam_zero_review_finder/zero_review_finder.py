#!/usr/bin/env python3
"""
Steam Zero-Review Game Finder
=============================

Finds games on Steam that have exactly ZERO user reviews, so you can be the
first person to review one.

Quick start (see README.md for the full, plain-English guide):

    python zero_review_finder.py scan --sample 300     # small test run
    python zero_review_finder.py scan                  # full scan (resumable)
    python zero_review_finder.py list --paid --max-price 5 --min-age-days 90
    python zero_review_finder.py roulette --min-age-days 30 --windows

Steam endpoints used (checked November 2026):

  * App list
      - IStoreService/GetAppList/v1   (needs a free Steam Web API key, read from
        the STEAM_API_KEY environment variable). Replaces the old
        ISteamApps/GetAppList/v2, which now returns 404.
      - Fallback when no key is set: the Steam store's own "Games" search
        results (store.steampowered.com/search/results), paged 100 at a time.
  * Game details + review counts, 100 games per request, no key needed
      - IStoreBrowseService/GetItems/v1
  * Double-checking a candidate really has 0 reviews, no key needed
      - IUserReviewsService/GetAppReviews/v1. Replaces the old
        store.steampowered.com/appreviews/<id>?json=1, which Valve switched off
        on 22 Oct 2026 (it now just redirects to the store front page).
  * We deliberately do NOT call store.steampowered.com/api/appdetails for every
    game: it allows only about 200 requests per 5 minutes, one game per request,
    so a full scan would take days. GetItems returns the same information in
    batches of 100.
"""

from __future__ import annotations

import argparse
import csv
import html
import json
import os
import random
import re
import sys
import time
import webbrowser
from datetime import datetime, timezone
from pathlib import Path

try:
    import requests
except ImportError:  # pragma: no cover - friendly message for non-developers
    print("This tool needs the 'requests' package.\n"
          "Install it by running:   python -m pip install requests")
    sys.exit(1)


# --------------------------------------------------------------------------
# Settings
# --------------------------------------------------------------------------

HERE = Path(__file__).resolve().parent
DATA_DIR = HERE / "data"
APPLIST_FILE = DATA_DIR / "applist.json"          # cached list of app IDs
CHECKED_FILE = DATA_DIR / "checked_games.csv"     # every game we looked at
ZERO_FILE = DATA_DIR / "zero_review_games.csv"    # the games with 0 reviews
PICKED_FILE = DATA_DIR / "already_picked.txt"     # roulette history

API_KEY_ENV = "STEAM_API_KEY"

GETAPPLIST_URL = "https://api.steampowered.com/IStoreService/GetAppList/v1/"
GETITEMS_URL = "https://api.steampowered.com/IStoreBrowseService/GetItems/v1/"
GETREVIEWS_URL = "https://api.steampowered.com/IUserReviewsService/GetAppReviews/v1/"
SEARCH_URL = "https://store.steampowered.com/search/results/"
STORE_LINK = "https://store.steampowered.com/app/{appid}/"

COUNTRY = "US"        # prices are shown in this country's currency
LANGUAGE = "english"

BATCH_SIZE = 100      # GetItems accepts 100 IDs per request (250 is rejected)
DELAY_SECONDS = 1.5   # pause between requests so we're polite to Steam
MAX_RETRIES = 6

# Steam's internal store item types (from GetItems "type" field).
STORE_TYPE_GAME = 0
STORE_TYPE_NAMES = {0: "game", 1: "demo", 3: "mod", 4: "dlc", 5: "video",
                    6: "software", 10: "hardware", 11: "soundtrack"}

# Safety net: a few non-games are still labelled "game" by Steam.
NON_GAME_NAME = re.compile(
    r"\b(demo|playtest|soundtrack|ost|dedicated server|sdk|benchmark|"
    r"wallpaper|artbook|art book)\b", re.IGNORECASE)

CSV_FIELDS = [
    "appid", "name", "store_link", "review_count", "release_date",
    "release_timestamp", "is_free", "price_usd", "original_price_usd",
    "discount_pct", "developer", "publisher", "windows", "mac", "linux",
    "early_access", "short_description", "steam_type", "status", "checked_at",
]

# Status values stored in checked_games.csv
ST_OK = "ok"                  # released game, review count known
ST_NOT_GAME = "not_game"      # DLC / soundtrack / tool / demo etc.
ST_UNRELEASED = "coming_soon"
ST_UNAVAILABLE = "unavailable"  # delisted, region-locked, or not on the store


# --------------------------------------------------------------------------
# Pretty printing (works in Windows Terminal, macOS Terminal, Linux)
# --------------------------------------------------------------------------

if os.name == "nt":
    os.system("")  # enables colour codes in the Windows console

USE_COLOR = sys.stdout.isatty() and not os.environ.get("NO_COLOR")


def c(text, code):
    return f"\033[{code}m{text}\033[0m" if USE_COLOR else str(text)


def bold(t): return c(t, "1")
def green(t): return c(t, "32")
def yellow(t): return c(t, "33")
def cyan(t): return c(t, "36")
def dim(t): return c(t, "2")
def magenta(t): return c(t, "35")


def say(msg=""):
    print(msg, flush=True)


# --------------------------------------------------------------------------
# HTTP with polite delays and retries
# --------------------------------------------------------------------------

SESSION = requests.Session()
SESSION.headers["User-Agent"] = "zero-review-finder/1.0 (personal hobby script)"
_last_request = 0.0


class SteamError(Exception):
    pass


def http_get(url, params, *, expect_json=True, delay=None):
    """GET with a delay between calls and exponential back-off on errors."""
    global _last_request
    delay = DELAY_SECONDS if delay is None else delay
    wait = 5.0
    for attempt in range(1, MAX_RETRIES + 1):
        gap = time.time() - _last_request
        if gap < delay:
            time.sleep(delay - gap)
        _last_request = time.time()
        try:
            r = SESSION.get(url, params=params, timeout=40, allow_redirects=False)
        except requests.RequestException as e:
            problem = f"network error ({e.__class__.__name__})"
        else:
            if r.status_code == 200:
                if not expect_json:
                    return r.text
                try:
                    return r.json()
                except ValueError:
                    problem = "Steam sent back something that isn't JSON"
            elif r.status_code in (401, 403):
                raise SteamError(
                    f"Steam refused the request (HTTP {r.status_code}). "
                    "If you set STEAM_API_KEY, check that the key is correct.")
            elif r.status_code == 400:
                raise SteamError("Steam rejected the request (HTTP 400).")
            elif r.status_code == 429:
                retry_after = r.headers.get("Retry-After")
                wait = max(wait, float(retry_after) if retry_after and
                           retry_after.isdigit() else 60.0)
                problem = "rate limited by Steam (HTTP 429)"
            else:
                problem = f"HTTP {r.status_code}"
        if attempt == MAX_RETRIES:
            raise SteamError(f"Gave up after {MAX_RETRIES} tries: {problem}")
        say(yellow(f"   ! {problem} - waiting {wait:.0f}s and retrying "
                   f"(try {attempt + 1}/{MAX_RETRIES})"))
        time.sleep(wait)
        wait = min(wait * 2, 300)


# --------------------------------------------------------------------------
# Step 1: get the list of games
# --------------------------------------------------------------------------

def load_applist():
    if APPLIST_FILE.exists():
        return json.loads(APPLIST_FILE.read_text(encoding="utf-8"))
    return {"source": None, "complete": False, "cursor": None, "appids": []}


def save_applist(state):
    tmp = APPLIST_FILE.with_suffix(".tmp")
    tmp.write_text(json.dumps(state), encoding="utf-8")
    tmp.replace(APPLIST_FILE)


def fetch_applist(source, sample=None):
    """Download (or resume downloading) the list of game app IDs.

    Returns a list of app IDs. Progress is saved after every page so an
    interrupted download picks up where it stopped.
    """
    state = load_applist()
    key = os.environ.get(API_KEY_ENV, "").strip()

    if source == "auto":
        source = "applist" if key else "search"
    if source == "applist" and not key:
        raise SteamError(
            f"--source applist needs a Steam Web API key in the {API_KEY_ENV} "
            "environment variable (see README.md), or use --source search.")

    if state["source"] not in (None, source):
        say(dim(f"   (switching app list source from {state['source']} to "
                f"{source}; starting the list fresh)"))
        state = {"source": None, "complete": False, "cursor": None, "appids": []}
    state["source"] = source
    seen = set(state["appids"])

    if state["complete"]:
        say(f"   Using saved app list: {len(state['appids']):,} games "
            f"(delete {APPLIST_FILE.name} to refresh it).")
        return state["appids"]

    if state["appids"]:
        say(f"   Resuming app list download ({len(state['appids']):,} so far)...")

    if source == "applist":
        say("   Source: IStoreService/GetAppList (official list, games only)")
        while True:
            params = {"key": key, "include_games": "true", "include_dlc": "false",
                      "include_software": "false", "include_videos": "false",
                      "include_hardware": "false", "max_results": 50000}
            if state["cursor"]:
                params["last_appid"] = state["cursor"]
            data = http_get(GETAPPLIST_URL, params).get("response", {})
            apps = data.get("apps", [])
            for a in apps:
                if a["appid"] not in seen:
                    seen.add(a["appid"])
                    state["appids"].append(a["appid"])
            state["cursor"] = data.get("last_appid", state["cursor"])
            more = data.get("have_more_results") and apps
            state["complete"] = not more
            save_applist(state)
            say(f"   ...{len(state['appids']):,} games listed")
            if not more or (sample and len(state["appids"]) >= sample):
                break
    else:
        say("   Source: Steam store search, 'Games' category "
            "(no API key set - this works, it's just slower)")
        start = state["cursor"] or 0
        total = None
        while True:
            params = {"query": "", "start": start, "count": 100,
                      "sort_by": "Released_DESC", "category1": 998,  # 998 = Games
                      "infinite": 1, "cc": COUNTRY.lower(), "l": LANGUAGE}
            data = http_get(SEARCH_URL, params)
            total = data.get("total_count") or total or 0
            ids = [int(x) for x in re.findall(r'data-ds-appid="(\d+)"',
                                              data.get("results_html", ""))]
            for i in ids:
                if i not in seen:
                    seen.add(i)
                    state["appids"].append(i)
            start += 100
            state["cursor"] = start
            state["complete"] = not ids or start >= total
            save_applist(state)
            if (start // 100) % 20 == 0 or state["complete"]:
                say(f"   ...{len(state['appids']):,} of ~{total:,} games listed")
            if state["complete"] or (sample and len(state["appids"]) >= sample):
                break

    return state["appids"]


# --------------------------------------------------------------------------
# Step 2: look up details + review counts in batches
# --------------------------------------------------------------------------

def get_items(appids):
    """Call GetItems for up to 100 app IDs. Splits the batch if Steam balks."""
    req = {
        "ids": [{"appid": int(a)} for a in appids],
        "context": {"language": LANGUAGE, "country_code": COUNTRY},
        "data_request": {"include_basic_info": True, "include_release": True,
                         "include_platforms": True, "include_reviews": True},
    }
    try:
        data = http_get(GETITEMS_URL, {"input_json": json.dumps(req)})
    except SteamError:
        if len(appids) <= 1:
            raise
        half = len(appids) // 2
        return get_items(appids[:half]) + get_items(appids[half:])
    return data.get("response", {}).get("store_items", [])


def review_count_from_item(item):
    rv = item.get("reviews") or {}
    counts = [s.get("review_count") for s in rv.values() if isinstance(s, dict)]
    counts = [n for n in counts if isinstance(n, int)]
    return max(counts) if counts else 0


def cents(v):
    try:
        return f"{int(v) / 100:.2f}"
    except (TypeError, ValueError):
        return ""


def parse_item(item, now):
    appid = item.get("appid") or item.get("id")
    row = {k: "" for k in CSV_FIELDS}
    row.update(appid=appid, store_link=STORE_LINK.format(appid=appid),
               checked_at=now.strftime("%Y-%m-%d %H:%M"))

    if item.get("success") != 1 or not item.get("name"):
        row["status"] = ST_UNAVAILABLE
        return row

    stype = item.get("type")
    info = item.get("basic_info") or {}
    rel = item.get("release") or {}
    plat = item.get("platforms") or {}
    buy = item.get("best_purchase_option") or {}

    ts = rel.get("steam_release_date") or rel.get("original_release_date") or 0
    free = bool(item.get("is_free"))

    row.update(
        name=item["name"],
        steam_type=STORE_TYPE_NAMES.get(stype, str(stype)),
        review_count=review_count_from_item(item),
        release_timestamp=ts or "",
        release_date=(datetime.fromtimestamp(ts, timezone.utc).strftime("%Y-%m-%d")
                      if ts else ""),
        is_free="yes" if free else "no",
        price_usd="0.00" if free else cents(buy.get("final_price_in_cents")),
        original_price_usd="0.00" if free else cents(
            buy.get("original_price_in_cents") or buy.get("final_price_in_cents")),
        discount_pct=buy.get("discount_pct", "") or "",
        developer=", ".join(d.get("name", "").strip() for d in info.get("developers", [])),
        publisher=", ".join(p.get("name", "").strip() for p in info.get("publishers", [])),
        windows="yes" if plat.get("windows") else "no",
        mac="yes" if plat.get("mac") else "no",
        linux="yes" if plat.get("steamos_linux") else "no",
        early_access="yes" if item.get("is_early_access") else "no",
        short_description=" ".join(
            html.unescape(info.get("short_description", "")).split()),
    )

    if stype != STORE_TYPE_GAME or NON_GAME_NAME.search(item["name"]):
        row["status"] = ST_NOT_GAME
    elif rel.get("is_coming_soon") or (ts and ts > now.timestamp()):
        row["status"] = ST_UNRELEASED
    else:
        row["status"] = ST_OK
    return row


def confirm_zero_reviews(appid):
    """Second opinion from IUserReviewsService/GetAppReviews.

    Returns the number of reviews it reports (0 means confirmed), or None if
    Steam didn't answer.
    """
    try:
        data = http_get(GETREVIEWS_URL, {"appid": appid, "num_per_page": 1})
    except SteamError:
        return None
    summary = (data.get("response") or {}).get("query_summary")
    if not summary:
        return None
    return int(summary.get("total_reviews") or 0)


# --------------------------------------------------------------------------
# CSV helpers
# --------------------------------------------------------------------------

def read_csv(path):
    if not path.exists():
        return []
    with path.open(newline="", encoding="utf-8") as f:
        return list(csv.DictReader(f))


def append_csv(path, rows):
    new = not path.exists()
    with path.open("a", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=CSV_FIELDS, extrasaction="ignore")
        if new:
            w.writeheader()
        w.writerows(rows)
        f.flush()
        os.fsync(f.fileno())


def write_csv(path, rows):
    tmp = path.with_suffix(".tmp")
    with tmp.open("w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=CSV_FIELDS, extrasaction="ignore")
        w.writeheader()
        w.writerows(rows)
    tmp.replace(path)


def latest_rows():
    """All checked rows, keeping only the newest entry per app ID."""
    rows = {}
    for r in read_csv(CHECKED_FILE):
        rows[r["appid"]] = r
    return list(rows.values())


def zero_review_rows():
    return [r for r in latest_rows()
            if r["status"] == ST_OK and r["review_count"] == "0"]


def rebuild_zero_file():
    rows = sorted(zero_review_rows(), key=lambda r: r["name"].lower())
    write_csv(ZERO_FILE, rows)
    return rows


# --------------------------------------------------------------------------
# Filters
# --------------------------------------------------------------------------

def add_filter_args(p):
    g = p.add_argument_group("filters")
    price = g.add_mutually_exclusive_group()
    price.add_argument("--free", action="store_true", help="only free games")
    price.add_argument("--paid", action="store_true", help="only paid games")
    g.add_argument("--max-price", type=float, metavar="DOLLARS",
                   help="only games costing at most this much (USD, current price)")
    g.add_argument("--min-age-days", type=int, metavar="DAYS",
                   help="only games released at least this many days ago")
    g.add_argument("--windows", action="store_true",
                   help="only games that run on Windows")
    g.add_argument("--no-early-access", action="store_true",
                   help="skip Early Access games")
    g.add_argument("--search", metavar="WORD",
                   help="only games whose name or description contains WORD")


def apply_filters(rows, a):
    now = time.time()
    out = []
    for r in rows:
        free = r["is_free"] == "yes"
        try:
            price = float(r["price_usd"]) if r["price_usd"] else None
        except ValueError:
            price = None
        if a.free and not free:
            continue
        if a.paid and free:
            continue
        if a.max_price is not None and not free and (price is None or price > a.max_price):
            continue
        if a.min_age_days is not None:
            ts = int(r["release_timestamp"] or 0)
            if not ts or (now - ts) / 86400 < a.min_age_days:
                continue
        if a.windows and r["windows"] != "yes":
            continue
        if a.no_early_access and r["early_access"] == "yes":
            continue
        if a.search:
            hay = (r["name"] + " " + r["short_description"]).lower()
            if a.search.lower() not in hay:
                continue
        out.append(r)
    return out


def describe_price(r):
    if r["is_free"] == "yes":
        return green("Free")
    if not r["price_usd"]:
        return dim("price not listed")
    s = f"${r['price_usd']}"
    if r["discount_pct"] and r["original_price_usd"] != r["price_usd"]:
        s += dim(f" (normally ${r['original_price_usd']}, -{r['discount_pct']}%)")
    return s


def days_ago(r):
    ts = int(r["release_timestamp"] or 0)
    return int((time.time() - ts) // 86400) if ts else None


# --------------------------------------------------------------------------
# Commands
# --------------------------------------------------------------------------

def cmd_scan(a):
    DATA_DIR.mkdir(exist_ok=True)
    started = time.time()

    say(bold("\nStep 1/2: getting the list of games on Steam"))
    appids = fetch_applist(a.source, sample=a.sample)

    checked = {r["appid"] for r in read_csv(CHECKED_FILE)}
    todo = [x for x in appids if str(x) not in checked]
    if a.sample:
        already = len([x for x in appids[:a.sample] if str(x) in checked])
        todo = todo[:max(0, a.sample - already)]
        say(f"   Test run: checking {a.sample} games "
            f"({already} already done earlier).")

    say(bold(f"\nStep 2/2: checking review counts "
             f"({len(todo):,} to go, {len(checked):,} already done)"))
    if not todo:
        say("   Nothing left to check.")
    else:
        mins = len(todo) / BATCH_SIZE * (DELAY_SECONDS + 1.0) / 60
        say(dim(f"   Rough time estimate: {mins:.0f} minute(s). "
                "You can press Ctrl+C at any time; run the same command "
                "again to resume."))

    found = 0
    done = 0
    try:
        for i in range(0, len(todo), BATCH_SIZE):
            batch = todo[i:i + BATCH_SIZE]
            now = datetime.now(timezone.utc)
            items = get_items(batch)
            by_id = {(it.get("appid") or it.get("id")): it for it in items}
            rows = []
            for appid in batch:
                it = by_id.get(appid) or {"appid": appid, "success": 0}
                row = parse_item(it, now)
                if (a.verify and row["status"] == ST_OK
                        and row["review_count"] == 0):
                    n = confirm_zero_reviews(appid)
                    if n:
                        row["review_count"] = n
                rows.append(row)
                if row["status"] == ST_OK and row["review_count"] == 0:
                    found += 1
                    if a.sample:
                        say(f"   {green('0 reviews:')} {row['name']} "
                            f"{dim('(' + str(appid) + ')')}")
            append_csv(CHECKED_FILE, rows)
            done += len(batch)
            if not a.sample:
                pct = 100 * done / len(todo)
                say(f"   {done:,}/{len(todo):,} checked ({pct:.1f}%) - "
                    f"{found:,} zero-review games found this run")
    except KeyboardInterrupt:
        say(yellow("\n   Stopped. Progress is saved - run the same command "
                   "again to continue."))
    except SteamError as e:
        say(yellow(f"\n   Steam problem: {e}\n   Progress is saved - try the "
                   "same command again in a few minutes to continue."))

    zero = rebuild_zero_file()
    all_rows = latest_rows()
    status_counts = {}
    for r in all_rows:
        status_counts[r["status"]] = status_counts.get(r["status"], 0) + 1
    say(bold("\nDone."))
    say(f"   Checked so far:  {len(all_rows):,} apps "
        f"({status_counts.get(ST_OK, 0):,} released games, "
        f"{status_counts.get(ST_NOT_GAME, 0):,} non-games skipped, "
        f"{status_counts.get(ST_UNRELEASED, 0):,} not out yet, "
        f"{status_counts.get(ST_UNAVAILABLE, 0):,} unavailable)")
    say(f"   Zero-review games: {green(f'{len(zero):,}')}  ->  {ZERO_FILE}")
    say(dim(f"   Time taken: {(time.time() - started) / 60:.1f} min"))
    say("\n   Next: try   python zero_review_finder.py roulette --min-age-days 30")


def cmd_list(a):
    rows = apply_filters(zero_review_rows(), a)
    if not rows:
        say("No games match. Run a scan first, or loosen the filters.")
        return
    key = {"name": lambda r: r["name"].lower(),
           "price": lambda r: float(r["price_usd"] or 0),
           "oldest": lambda r: int(r["release_timestamp"] or 0),
           "newest": lambda r: -int(r["release_timestamp"] or 0)}[a.sort]
    rows.sort(key=key)
    for r in rows[:a.limit] if a.limit else rows:
        age = days_ago(r)
        say(f"{bold(r['name'])}  {dim('#' + r['appid'])}")
        say(f"   {describe_price(r)} | released {r['release_date'] or '?'}"
            f"{f' ({age} days ago)' if age is not None else ''} | "
            f"by {r['developer'] or '?'} | Windows: {r['windows']}")
        if r["short_description"]:
            say(dim(f"   {r['short_description'][:200]}"))
        say(cyan(f"   {r['store_link']}"))
    say(f"\n{len(rows):,} matching game(s)"
        + (f", showing {min(a.limit, len(rows))}" if a.limit else ""))
    if a.out:
        write_csv(Path(a.out), rows)
        say(f"Saved to {a.out}")


def spin_animation(names, final):
    """Slot-machine style spin that slows down and lands on `final`."""
    if not sys.stdout.isatty():
        return
    steps = 28
    width = max(len(final), 40)
    for i in range(steps):
        name = final if i == steps - 1 else random.choice(names)
        line = f"  >>  {name[:width]:<{width}}  <<"
        sys.stdout.write("\r" + (magenta(line) if i < steps - 1 else bold(green(line))))
        sys.stdout.flush()
        time.sleep(0.03 + (i / steps) ** 3 * 0.45)
    sys.stdout.write("\n")


def show_card(r, live_count):
    age = days_ago(r)
    bar = "=" * 64
    say(cyan(bar))
    say(bold(f"  {r['name']}"))
    say(cyan(bar))
    say(f"  App ID:       {r['appid']}")
    say(f"  Price:        {describe_price(r)}")
    say(f"  Released:     {r['release_date'] or '?'}"
        + (f"  ({age:,} days ago)" if age is not None else ""))
    say(f"  Developer:    {r['developer'] or '?'}")
    plats = [p for p, k in (("Windows", "windows"), ("Mac", "mac"), ("Linux", "linux"))
             if r[k] == "yes"]
    say(f"  Platforms:    {', '.join(plats) or '?'}")
    if r["early_access"] == "yes":
        say(f"  Note:         {yellow('Early Access')}")
    status = (green("0 reviews - confirmed just now!") if live_count == 0
              else yellow("0 reviews (couldn't re-check live)"))
    say(f"  Reviews:      {status}")
    if r["short_description"]:
        say("")
        words, line = r["short_description"].split(), "  "
        for w in words:
            if len(line) + len(w) > 66:
                say(line)
                line = "  "
            line += w + " "
        say(line)
    say("")
    say(cyan(f"  {r['store_link']}"))
    say(cyan(bar))


def cmd_roulette(a):
    pool = apply_filters(zero_review_rows(), a)
    picked = set()
    if PICKED_FILE.exists() and not a.allow_repeats:
        picked = set(PICKED_FILE.read_text(encoding="utf-8").split())
        pool = [r for r in pool if r["appid"] not in picked]
    if not pool:
        say("No games match. Run a scan first, loosen the filters, or use "
            "--allow-repeats / --reset-history.")
        return
    say(dim(f"{len(pool):,} zero-review games in the pool"
            + (f" ({len(picked)} already picked before, skipped)" if picked else "")))
    names = [r["name"] for r in pool]

    while pool:
        r = random.choice(pool)
        pool.remove(r)
        say(bold("\nSpinning the Steam roulette...\n"))
        # Re-check live: someone may have reviewed it since the scan.
        fresh = get_items([int(r["appid"])])
        row = parse_item(fresh[0], datetime.now(timezone.utc)) if fresh else None
        live = confirm_zero_reviews(r["appid"])
        if row is None or row["status"] != ST_OK or row["review_count"] != 0 \
                or (live or 0) > 0:
            if row and row["status"] == ST_OK:
                n = max(row["review_count"] or 0, live or 0)
                row["review_count"] = n
                append_csv(CHECKED_FILE, [row])  # remember it's no longer zero
                say(dim(f"   (skipped '{r['name']}': it has {n} review(s) now)"))
            else:
                say(dim(f"   (skipped '{r['name']}': no longer available)"))
            continue
        for k in CSV_FIELDS:  # use the freshest price/description
            if row.get(k) not in ("", None):
                r[k] = str(row[k])
        spin_animation(names, r["name"])
        say("")
        show_card(r, live)
        if not a.allow_repeats:
            with PICKED_FILE.open("a", encoding="utf-8") as f:
                f.write(r["appid"] + "\n")
        if a.open:
            webbrowser.open(r["store_link"])
        if not sys.stdin.isatty():
            return
        try:
            ans = input(dim("\nPress Enter to spin again, or type q then Enter "
                            "to quit: ")).strip().lower()
        except (EOFError, KeyboardInterrupt):
            return
        if ans.startswith("q"):
            return
    say("That was the last game in the pool!")


def cmd_reset_history(a):
    if PICKED_FILE.exists():
        PICKED_FILE.unlink()
    say("Roulette history cleared - every game can come up again.")


# --------------------------------------------------------------------------
# Main
# --------------------------------------------------------------------------

def main(argv=None):
    p = argparse.ArgumentParser(
        description="Find Steam games with ZERO user reviews.",
        formatter_class=argparse.RawDescriptionHelpFormatter,
        epilog="Run  python zero_review_finder.py <command> --help  for "
               "the options of each command.")
    sub = p.add_subparsers(dest="command", required=True)

    s = sub.add_parser("scan", help="scan Steam and save results to CSV")
    s.add_argument("--sample", type=int, metavar="N",
                   help="test run: only check the first N games")
    s.add_argument("--source", choices=["auto", "applist", "search"], default="auto",
                   help="where the game list comes from: 'applist' (needs "
                        "STEAM_API_KEY), 'search' (no key), or 'auto' (default: "
                        "applist if a key is set, otherwise search)")
    s.add_argument("--verify", action="store_true",
                   help="double-check every zero-review game with a second Steam "
                        "API during the scan (slower; roulette always re-checks)")
    s.set_defaults(func=cmd_scan)

    l = sub.add_parser("list", help="show zero-review games from the saved scan")
    add_filter_args(l)
    l.add_argument("--sort", choices=["name", "price", "oldest", "newest"],
                   default="oldest")
    l.add_argument("--limit", type=int, default=25,
                   help="how many to show (0 = all, default 25)")
    l.add_argument("--out", metavar="FILE.csv",
                   help="also save the filtered list to this CSV file")
    l.set_defaults(func=cmd_list)

    r = sub.add_parser("roulette", help="pick random zero-review games, one at a time")
    add_filter_args(r)
    r.add_argument("--open", action="store_true",
                   help="open the picked game's store page in your browser")
    r.add_argument("--allow-repeats", action="store_true",
                   help="allow games that were already picked before")
    r.set_defaults(func=cmd_roulette)

    h = sub.add_parser("reset-history", help="forget which games roulette already picked")
    h.set_defaults(func=cmd_reset_history)

    a = p.parse_args(argv)
    DATA_DIR.mkdir(exist_ok=True)
    try:
        a.func(a)
    except SteamError as e:
        say(yellow(f"Steam problem: {e}"))
        sys.exit(1)
    except KeyboardInterrupt:
        say("\nStopped.")


if __name__ == "__main__":
    main()
