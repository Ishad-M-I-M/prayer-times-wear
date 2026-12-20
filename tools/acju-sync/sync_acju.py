#!/usr/bin/env python3
"""
Fetches all 13 zones x 12 months official Sri Lanka prayer-time PDFs linked
from https://www.acju.lk/prayer-times/ (via WordPress REST API), parses
every day's 7 timestamps into minutes since midnight, validates strict
monotonic ordering across all 366 days, and emits a compact JSON asset:

    core/src/main/assets/acju_srilanka.json
"""

from __future__ import annotations

import concurrent.futures
import datetime as dt
import json
import os
import re
import shutil
import subprocess
import sys
import urllib.request
from pathlib import Path
from typing import Dict, List, Optional, Tuple

WP_PAGE_URL = "https://www.acju.lk/wp-json/wp/v2/pages/17131"
SOURCE_PAGE_URL = "https://www.acju.lk/prayer-times/"
USER_AGENT = "Mozilla/5.0 (compatible; PrayerTimesACJUSync/1.0)"
PDF_CACHE_DIR = Path("/tmp/acju_pdfs")

REPO_ROOT = Path(__file__).resolve().parents[2]
OUTPUT_PATH = REPO_ROOT / "core" / "src" / "main" / "assets" / "acju_srilanka.json"

MONTH_MAP = {
    "jan": 1, "feb": 2, "mar": 3, "apr": 4,
    "may": 5, "jun": 6, "jul": 7, "aug": 8,
    "sep": 9, "oct": 10, "nov": 11, "dec": 12,
}

DAYS_IN_MONTH = {
    1: 31, 2: 29, 3: 31, 4: 30,
    5: 31, 6: 30, 7: 31, 8: 31,
    9: 30, 10: 31, 11: 30, 12: 31,
}

TIME_PATTERN = re.compile(r"\b(\d{1,2}):(\d{2})\s*([AaPp][Mm])\b")
DAY_TOKEN_PATTERN = re.compile(
    r"\b(?:(\d{1,2})[\s\-]+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*|"
    r"(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*[\s\-]+(\d{1,2}))\b",
    re.IGNORECASE,
)


def fetch_json(url: str) -> dict:
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=30) as resp:
        return json.loads(resp.read().decode("utf-8"))


def download_file(url: str, dest: Path) -> Path:
    if dest.exists() and dest.stat().st_size > 10_000:
        return dest
    dest.parent.mkdir(parents=True, exist_ok=True)
    req = urllib.request.Request(url, headers={"User-Agent": USER_AGENT})
    with urllib.request.urlopen(req, timeout=45) as resp:
        data = resp.read()
    tmp = dest.with_suffix(".tmp")
    tmp.write_bytes(data)
    tmp.replace(dest)
    return dest


def to_minutes(hour_s: str, min_s: str, ampm_s: str) -> int:
    hour = int(hour_s)
    minute = int(min_s)
    ampm = ampm_s.upper()
    if hour == 12:
        hour = 0 if ampm == "AM" else 12
    elif ampm == "PM":
        hour += 12
    if not (0 <= hour <= 23 and 0 <= minute <= 59):
        raise ValueError(f"Invalid time: {hour_s}:{min_s} {ampm_s}")
    return hour * 60 + minute


def extract_pdf_links(html: str) -> Dict[Tuple[str, int], str]:
    raw_links = re.findall(r'https?://[^\s"\'<>]+\.pdf', html, flags=re.IGNORECASE)
    unique_links = sorted(set(raw_links))

    mapping: Dict[Tuple[str, int], str] = {}
    for url in unique_links:
        filename = url.rsplit("/", 1)[-1]
        lower = filename.lower()
        if "ramadaan" in lower or "ramadan" in lower:
            continue

        z_match = re.match(r"^(\d{2})\.\-", filename)
        if not z_match:
            continue
        zone_id = z_match.group(1)
        if not (1 <= int(zone_id) <= 13):
            continue

        # Pattern 1: "..._01_001.pdf" (Hanafi-labelled filenames)
        m_match = re.search(r"_(\d{2})_\d{3}\.pdf$", filename, flags=re.IGNORECASE)
        if not m_match:
            # Pattern 2: "01.-Colombo-1.pdf" .. "13.-Hambantota-12.pdf"
            m_match = re.search(r"-(\d{1,2})\.pdf$", filename, flags=re.IGNORECASE)
        if not m_match:
            print(f"[WARN] Could not parse month from filename: {filename}", file=sys.stderr)
            continue

        month = int(m_match.group(1))
        if not (1 <= month <= 12):
            continue

        key = (zone_id, month)
        if key in mapping:
            print(f"[WARN] Duplicate PDF for zone {zone_id} month {month}: {filename}", file=sys.stderr)
        mapping[key] = url

    return mapping


def parse_pdf_text(pdf_path: Path, zone_id: str, month: int) -> Dict[str, List[int]]:
    proc = subprocess.run(
        ["pdftotext", "-raw", str(pdf_path), "-"],
        capture_output=True,
        text=True,
        check=True,
    )
    text = proc.stdout

    # Fallback to default mode if -raw yields too few matches
    parsed = _extract_days_from_text(text, zone_id, month)
    if len(parsed) < DAYS_IN_MONTH[month]:
        proc2 = subprocess.run(
            ["pdftotext", str(pdf_path), "-"],
            capture_output=True,
            text=True,
            check=True,
        )
        parsed2 = _extract_days_from_text(proc2.stdout, zone_id, month)
        if len(parsed2) > len(parsed):
            parsed = parsed2

    return parsed


def _extract_days_from_text(text: str, zone_id: str, month: int) -> Dict[str, List[int]]:
    results: Dict[str, List[int]] = {}
    matches = list(DAY_TOKEN_PATTERN.finditer(text))
    for i, m in enumerate(matches):
        if m.group(1) is not None:
            day = int(m.group(1))
            mon_abbr = m.group(2).lower()[:3]
        else:
            mon_abbr = m.group(3).lower()[:3]
            day = int(m.group(4))
        mon = MONTH_MAP.get(mon_abbr)
        if mon != month:
            continue
        if not (1 <= day <= DAYS_IN_MONTH[month]):
            continue

        start = m.end()
        end = matches[i + 1].start() if i + 1 < len(matches) else min(len(text), start + 300)
        chunk = text[start:end]
        times = TIME_PATTERN.findall(chunk)
        if len(times) < 7:
            continue

        row = [to_minutes(h, mn, ap) for (h, mn, ap) in times[:7]]
        key = f"{month:02d}-{day:02d}"
        results[key] = row

    return results


def fix_known_minor_typo(zone_id: str, date_key: str, row: List[int]) -> Tuple[List[int], Optional[str]]:
    # Check if strictly increasing
    if all(row[i] < row[i + 1] for i in range(6)):
        return row, None

    # Attempt simple AM/PM flip repair only if a single column is out by +/- 12h
    repaired = list(row)
    notes: List[str] = []
    for idx in range(7):
        val = repaired[idx]
        low = repaired[idx - 1] if idx > 0 else -1
        high = repaired[idx + 1] if idx < 6 else 1440
        if not (low < val < high):
            for delta in (720, -720):
                cand = val + delta
                if 0 <= cand < 1440 and low < cand < high:
                    repaired[idx] = cand
                    notes.append(f"col{idx} {val}->{cand}")
                    break

    if all(repaired[i] < repaired[i + 1] for i in range(6)):
        return repaired, f"Auto-repaired AM/PM typo ({', '.join(notes)})"

    return row, f"NON-MONOTONIC row for zone {zone_id} {date_key}: {row}"


def process_one(item: Tuple[Tuple[str, int], str]) -> Tuple[str, int, Dict[str, List[int]]]:
    (zone_id, month), url = item
    dest = PDF_CACHE_DIR / f"z{zone_id}_m{month:02d}.pdf"
    download_file(url, dest)
    days = parse_pdf_text(dest, zone_id, month)
    return zone_id, month, days


def main() -> int:
    print(f"Fetching ACJU WordPress page metadata: {WP_PAGE_URL}")
    page_data = fetch_json(WP_PAGE_URL)
    html = page_data["content"]["rendered"]
    links = extract_pdf_links(html)
    print(f"Discovered {len(links)} monthly PDFs (expected 156 = 13 zones x 12 months).")

    missing_pdfs = []
    for z in range(1, 14):
        for m in range(1, 13):
            if (f"{z:02d}", m) not in links:
                missing_pdfs.append((f"{z:02d}", m))
    if missing_pdfs:
        print(f"[ERROR] Missing PDFs: {missing_pdfs}", file=sys.stderr)
        return 1

    PDF_CACHE_DIR.mkdir(parents=True, exist_ok=True)
    zones_data: Dict[str, Dict[str, List[int]]] = {f"{z:02d}": {} for z in range(1, 14)}

    with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
        futures = [pool.submit(process_one, item) for item in sorted(links.items())]
        done_count = 0
        for fut in concurrent.futures.as_completed(futures):
            zone_id, month, days = fut.result()
            done_count += 1
            if len(days) != DAYS_IN_MONTH[month]:
                print(
                    f"[WARN] Zone {zone_id} Month {month:02d}: parsed {len(days)}/{DAYS_IN_MONTH[month]} days",
                    file=sys.stderr,
                )
            zones_data[zone_id].update(days)
            if done_count % 26 == 0 or done_count == len(links):
                print(f"Progress: {done_count}/{len(links)} PDFs processed")

    # Strict validation
    errors: List[str] = []
    warnings: List[str] = []
    for z in range(1, 14):
        zid = f"{z:02d}"
        ordered_zone: Dict[str, List[int]] = {}
        for m in range(1, 13):
            for d in range(1, DAYS_IN_MONTH[m] + 1):
                dk = f"{m:02d}-{d:02d}"
                if dk not in zones_data[zid]:
                    errors.append(f"Missing day: zone {zid} {dk}")
                    continue
                row, note = fix_known_minor_typo(zid, dk, zones_data[zid][dk])
                if note:
                    if note.startswith("NON-MONOTONIC"):
                        errors.append(note)
                    else:
                        warnings.append(f"Zone {zid} {dk}: {note}")
                ordered_zone[dk] = row
        zones_data[zid] = ordered_zone

    for w in warnings:
        print(f"[WARN] {w}", file=sys.stderr)

    if errors:
        print(f"[ERROR] Validation failed with {len(errors)} error(s):", file=sys.stderr)
        for e in errors[:30]:
            print(f"  - {e}", file=sys.stderr)
        return 2

    payload = {
        "version": 1,
        "sourceUrl": SOURCE_PAGE_URL,
        "generatedAt": dt.datetime.now(dt.timezone.utc).isoformat(timespec="seconds"),
        "zones": zones_data,
    }

    OUTPUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT_PATH.write_text(
        json.dumps(payload, separators=(",", ":"), ensure_ascii=True),
        encoding="utf-8",
    )
    size_kb = OUTPUT_PATH.stat().st_size / 1024.0
    print(f"SUCCESS: Wrote {OUTPUT_PATH} ({size_kb:.1f} KB)")
    print(f"Verified: 13 zones x 366 days = {13 * 366} entries, {len(warnings)} auto-repaired typos.")

    # Quick spot check for Zone 01 Colombo Jan 1
    z01_jan1 = zones_data["01"]["01-01"]
    print(f"Spot check Zone 01 (Colombo) 01-01: {z01_jan1}")

    # Clean up temp PDF cache
    if PDF_CACHE_DIR.exists():
        shutil.rmtree(PDF_CACHE_DIR, ignore_errors=True)
        print("Cleaned up /tmp/acju_pdfs")

    return 0


if __name__ == "__main__":
    raise SystemExit(main())
