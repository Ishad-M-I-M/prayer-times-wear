# Privacy Policy — Prayer Times & Prayer Arc Watch Face

**Effective date:** December 20, 2026  
**Developer:** Sa2S  
**Contact:** ishadijaz@gmail.com  
**Applications covered:**
- **Prayer Times** (Android Phone & Wear OS) — `com.sa2s.prayertimes`
- **Prayer Arc Watch Face** (Wear OS, Watch Face Format v2) — `com.sa2s.prayertimes.watchface`

---

## 1. Overview

Prayer Times and Prayer Arc Watch Face are designed with privacy first. We do **not** require account creation, do **not** display advertisements, do **not** include third-party analytics or crash-reporting SDKs, and do **not** operate any developer-controlled backend servers that collect your personal data.

## 2. Information Processed

### Location (Optional — Phone App Only)
- If you grant optional location permission (`ACCESS_COARSE_LOCATION` / `ACCESS_FINE_LOCATION`) and tap GPS location detection, the phone app uses Google Play Services (`FusedLocationProviderClient`) to read your device location **on-device** to:
  - Resolve your nearest official ACJU Sri Lanka zone when using the offline Sri Lanka dataset, or
  - Populate latitude/longitude for offline astronomical calculations, AlAdhan API queries, or a custom REST endpoint that you explicitly configure.
- Your location is never sent to Sa2S or used for tracking, profiling, or advertising. You can choose a zone or coordinates manually without granting location permission.

### Network Requests (Optional — Phone App Only)
- **Offline modes (no network required):** The bundled ACJU Sri Lanka dataset (`13` zones × `366` days) and the offline astronomical calculator run entirely on your device with no internet requests.
- **AlAdhan API:** If you select the AlAdhan prayer time source, the phone app sends your date, latitude/longitude, and calculation method directly to `https://api.aladhan.com` to retrieve monthly prayer times. AlAdhan's privacy practices are governed by its own policy.
- **Custom REST Endpoint:** If you configure a custom endpoint URL, the phone app sends requests directly to the URL you specify (along with any optional HTTP header you enter). You control what endpoint is contacted.

### On-Device Storage & Watch Sync
- Prayer preferences, reminder offsets, cached schedules, and alarm state are stored locally on your device using Android Jetpack DataStore.
- When paired with a Wear OS watch, prayer schedules and settings are transmitted directly between your phone and your watch via the **Google Wearable Data Layer API** so the watch companion works offline.

### Alarms, Notifications & Full-Screen Alerts
- The phone and Wear OS apps request permissions such as `POST_NOTIFICATIONS`, `SCHEDULE_EXACT_ALARM`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `WAKE_LOCK`, and (on Wear OS) `USE_FULL_SCREEN_INTENT` strictly to deliver timely prayer reminder notifications, haptic alerts, and full-screen prayer reminder alerts on your device.

### Prayer Arc Watch Face (`com.sa2s.prayertimes.watchface`)
- Prayer Arc Watch Face is a declarative **Watch Face Format v2** package (`hasCode="false"`) containing no executable code. It requests **no permissions**, performs **no network requests**, and collects **no data**.

## 3. Data Sharing & Sale

Sa2S does **not** collect, store on developer servers, sell, or share personal user data with third parties or data brokers.

## 4. Data Retention & Deletion

Because all settings and cached prayer times are stored locally on your device, you can delete all app data at any time by clearing the app's storage in Android Settings or uninstalling the app.

## 5. Children's Privacy

Our apps do not knowingly collect personal information from children or any other users.

## 6. Changes to This Policy

We may update this Privacy Policy as the apps evolve. Any updates will be published at this URL with an updated effective date.

## 7. Contact

If you have any questions about this Privacy Policy, please contact:

- **Developer:** Sa2S
- **Email:** ishadijaz@gmail.com
- **Repository:** https://github.com/Ishad-M-I-M/prayer-times-wear
