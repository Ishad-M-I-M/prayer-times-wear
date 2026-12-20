# Google Play Store Release Setup

The tag-triggered release workflow (`.github/workflows/release-play-store.yml`) builds and uploads all three release bundles whenever you push a semantic version tag like `v1.0.0`:

| Module | Package Name | `versionCode` formula | Default Play Track |
| :--- | :--- | :--- | :--- |
| `:mobile` | `com.sa2s.prayertimes` | `VERSION_CODE_BASE * 10 + 1` | `internal` |
| `:wear` | `com.sa2s.prayertimes` | `VERSION_CODE_BASE * 10 + 2` | `wear:internal` |
| `:watchface` | `com.sa2s.prayertimes.watchface` | `VERSION_CODE_BASE * 10 + 3` | `wear:internal` |

*(For `v1.0.0`, `VERSION_CODE_BASE` is `100009` → `:mobile=1000091`, `:wear=1000092`, `:watchface=1000093`.)*

---

## One-Time Setup Checklist

### 1. Generate an Upload Keystore (keep it backed up safely!)

```bash
keytool -genkeypair -v \
  -keystore upload-keystore.jks \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -alias upload
```

Base64-encode it for GitHub Secrets:

```bash
base64 -w 0 upload-keystore.jks > upload-keystore.b64.txt
```

> **Never commit `upload-keystore.jks` or `upload-keystore.b64.txt` to git.**

### 2. Create Apps in Google Play Console

Because Watch Face Format (WFF) packages must be separate apps (`hasCode="false"`), create **two** apps in Play Console:

1. **Prayer Times** (`com.sa2s.prayertimes`)
   - Go to **Test and release → Advanced settings → Form factors → Add new form factor → Wear OS**.
   - Opt in to Wear OS distribution and complete the required Wear OS screenshots/store listing details.
2. **Prayer Arc Watch Face** (`com.sa2s.prayertimes.watchface`)
   - Go to **Test and release → Advanced settings → Form factors → Add new form factor → Wear OS**.
   - Complete the required watch face screenshots/store listing details.

> **Important Note on Package Names**: Google Play requires globally unique `applicationId`s. If `com.sa2s.prayertimes` or `com.sa2s.prayertimes.watchface` is already claimed by another developer, update `applicationId` in `mobile/build.gradle.kts`, `wear/build.gradle.kts`, `watchface/build.gradle.kts`, `wear/src/main/AndroidManifest.xml` (`SAFE_WATCH_FACES`), `watchface/src/main/res/raw/watchface.xml` (`primaryProvider`), and `WearSyncContract.kt` (`WATCH_FACE_PACKAGE`) before your first upload.

### 3. Perform the First Manual AAB Upload

Google Play's API rejects automated uploads until **each app/track has been initialized once via the Play Console web UI**:

1. Build signed AABs locally with your new keystore:
   ```bash
   export SIGNING_KEYSTORE_PATH="/path/to/upload-keystore.jks"
   export SIGNING_STORE_PASSWORD="..."
   export SIGNING_KEY_ALIAS="upload"
   export SIGNING_KEY_PASSWORD="..."
   ./gradlew :mobile:bundleRelease :wear:bundleRelease :watchface:bundleRelease
   ```
2. Upload manually once to:
   - `com.sa2s.prayertimes` → **Internal testing (Phone)** (`mobile-release.aab`)
   - `com.sa2s.prayertimes` → **Internal testing (Wear OS)** (`wear-release.aab`)
   - `com.sa2s.prayertimes.watchface` → **Internal testing (Wear OS)** (`watchface-release.aab`)
3. Save them as drafts (or roll out to internal testers).

### 4. Create a Google Play Developer API Service Account

1. Open **Google Cloud Console** linked to your Play Console account.
2. Enable the **Google Play Android Developer API**.
3. Create a **Service Account** (e.g. `github-play-deployer`) and download a **JSON key**.
4. In **Google Play Console → Users and permissions → Invite new users**, add the service account's email address and grant **Release to testing tracks** (and **Manage store presence / Releases** as needed) on both apps.

### 5. Add GitHub Repository Secrets & Optional Variables

Go to **GitHub Repo → Settings → Secrets and variables → Actions**:

#### Required Secrets
| Secret Name | Value |
| :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | Single-line base64 contents of `upload-keystore.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias (e.g. `upload`) |
| `ANDROID_KEY_PASSWORD` | Key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Full raw JSON contents of the Google Cloud service account key |

#### Optional Secrets (only if `:watchface` uses a different keystore)
- `WATCHFACE_KEYSTORE_BASE64`
- `WATCHFACE_KEYSTORE_PASSWORD`
- `WATCHFACE_KEY_ALIAS`
- `WATCHFACE_KEY_PASSWORD`

#### Optional Repository Variables
| Variable Name | Default | Description |
| :--- | :--- | :--- |
| `PLAY_RELEASE_STATUS` | `draft` | Change to `completed` once Play Console app setup/review requirements are finished |
| `PLAY_CHANGES_NOT_SENT_FOR_REVIEW` | `false` | Set to `true` if Google Play asks you to defer review submission |
| `PUBLISH_WEAR` | `true` | Set to `false` to skip uploading `:wear` |
| `PUBLISH_WATCHFACE` | `true` | Set to `false` to skip uploading `:watchface` |
| `WATCHFACE_PLAY_TRACK` | `wear:internal` | Change to `internal` if your Watch Face app uses the default track instead of `wear:internal` |

---

## Publishing a New Release

```bash
git tag v1.0.0
git push origin v1.0.0
```

Supported tag formats:
- `v1.0.0` (final release)
- `v1.0.0-alpha.1`, `v1.0.0-beta.1`, `v1.0.0-rc.1` (pre-releases with ordered `versionCode`s)

You can also run the workflow manually from **GitHub → Actions → Release to Google Play → Run workflow** to pick a specific track (`internal` / `alpha` / `beta` / `production`) or toggle `draft` vs `completed`.
