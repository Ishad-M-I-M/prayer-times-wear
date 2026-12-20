# Prayer Times — Android Phone & Wear OS

Android companion app, Wear OS companion app, Prayer Tile, Complication providers, and declarative **Watch Face Format (WFF v2)** watch face built with Kotlin & Jetpack Compose.

## Features

- **Sri Lanka (ACJU Official Offline Dataset)**: All **13 ACJU solar zones × 366 days** (`4,758` validated entries including `Feb 29`) parsed from [acju.lk/prayer-times](https://www.acju.lk/prayer-times/) and bundled offline in `core/src/main/assets/acju_srilanka.json` (`187 KB`). Supports Shafi'i & Hanafi Asr and ACJU apartment elevation adjustments.
- **Global & Custom Endpoints**:
  - **AlAdhan API** with local monthly caching
  - **Custom REST Endpoint** with URL templating (`{lat}`, `{lng}`, `{date}`, `{zone}`, `{method}`), optional HTTP header, JSONPath field mapping, and live test/preview
  - **Offline Astronomical Calculator** fallback (NOAA/Meeus solar formulas)
- **Watch Face (`Prayer Arc` — WFF v2, `hasCode="false"`)**:
  - Zero-wakeup live countdown via `ComplicationDataTimeline` + `TimeDifferenceComplicationText`
  - Ambient/Always-On Display (AOD) mode with low-OPR strokes
  - 4 user-selectable color themes (`Emerald`, `Midnight Gold`, `Minimal Mono`, `Desert Sand`)
  - Per-region tap actions: **Date → Calendar**, **Clock → Clock/Alarms**, **Prayer/Alert pills → Prayer Times**, **Battery → Battery Settings**
- **Smart Reminders & Sync**:
  - Per-prayer pre-reminder offsets, exact-time alerts, Friday Jumu'ah mode, and configurable watch haptics
  - `Watch First` routing suppresses duplicate phone alerts when a Wear OS watch is connected
  - 14-day schedule & settings synced via Wearable Data Layer so the watch works standalone offline

## Modules

| Module | Package / Application ID | Purpose |
| :--- | :--- | :--- |
| `:core` | `com.prayertimes.core` | Shared models, ACJU loader & zone resolver, AlAdhan/custom/offline providers, timeline & alarm engine |
| `:mobile` | `com.sa2s.prayertimes` | Android phone app (Material 3, 4 tabs: Today, Reminders, Source, Watch) |
| `:wear` | `com.sa2s.prayertimes` | Wear OS companion app, 3 Complication providers, Prayer Tile, exact alarms & haptics |
| `:watchface` | `com.sa2s.prayertimes.watchface` | Declarative Watch Face Format v2 package (0 `.dex` files) |
| `tools/acju-sync/` | Python 3 | Reproducible ACJU PDF ingestion & validation script |

## Local Development

```bash
# Run unit tests (including full 13×366 ACJU dataset validation)
./gradlew :core:testDebugUnitTest

# Build debug APKs
./gradlew :mobile:assembleDebug :wear:assembleDebug :watchface:assembleDebug

# Build release AABs (uses release keystore if SIGNING_KEYSTORE_PATH env var is set)
./gradlew :mobile:bundleRelease :wear:bundleRelease :watchface:bundleRelease
```

### Refreshing ACJU Data

```bash
python3 tools/acju-sync/sync_acju.py
```

Requires `python3` and `pdftotext` (`poppler-utils`).

## Google Play Publishing & CI/CD

- **CI (`.github/workflows/ci.yml`)**: Runs unit tests, builds debug APKs, and enforces 0 `.dex` files in the WFF watch face on pushes/PRs to `main`.
- **Play Release (`.github/workflows/release-play-store.yml`)**: Triggered by pushing a `v*` tag (e.g. `v1.0.0`). Builds signed release AABs with monotonic per-module `versionCode`s, verifies WFF compliance, uploads to Google Play **Internal Testing** (`internal` / `wear:internal`), and publishes a GitHub Release.

See [docs/PLAY_STORE_RELEASE.md](docs/PLAY_STORE_RELEASE.md) for the one-time Google Play Console & GitHub Secrets setup checklist.
