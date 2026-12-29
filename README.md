# Zkylight — Open-Source Family Wall Display & Self-Hosted Smart Frame

**Zkylight** is an open-source, landscape-first Android family hub and smart photo frame built with **Jetpack Compose** and **Material 3**. Designed to run smoothly on dedicated wall-mounted Android tablets — including **Google-less Android 12 displays with 2 GB RAM** (such as the Skylight 15) — without requiring Google Play Services or a paid subscription.

Unlike the similarly named branded wall calendar, Zkylight adds direct integration with **Google Photos** and **Amazon Photos** cloud storage (alongside self-hosted **Immich**), so you can display and mix photos from the cloud albums you already maintain without uploading duplicates or paying monthly storage fees.

> **Zero Hardcoded Credentials:** This public repository contains **no personal API keys, tokens, emails, or LAN hostnames**. Every integration is optional and configured directly inside the app's PIN-protected Settings (default PIN: `1234` — change on first launch!).

---

## Screenshots

| Family Dashboard (Dark) | Family Dashboard (Light) |
| :---: | :---: |
| ![Family Dashboard Dark](docs/screenshots/dashboard-dark.png) | ![Family Dashboard Light](docs/screenshots/dashboard-light.png) |

| Color-Coded Family Calendar | Chores & Star Rewards |
| :---: | :---: |
| ![Family Calendar Week View](docs/screenshots/calendar-week.png) | ![Chores and Star Rewards](docs/screenshots/chores-rewards.png) |

| Weather (24h & 7/10-Day Forecast) | Fullscreen Industrial Flip Clock |
| :---: | :---: |
| ![Weather Forecast](docs/screenshots/weather-forecast.png) | ![Fullscreen Flip Clock](docs/screenshots/flip-clock.png) |

---

## Key Features

### 1. Family Calendar (2-Way Sync, No Google Play Services Required)
- **Color-coded by family member** with filter chips and per-member Google Calendar or read-only iCal (`.ics`) linking.
- **Direct Google Calendar OAuth 2.0** (Desktop App Client ID + PKCE / Refresh Token helper included in [`keepbridge/get_google_refresh_token.py`](keepbridge/get_google_refresh_token.py)) — supports viewing and creating events right from the tablet.
- **Four toggleable, persisted views:** Week Grid (tap any day/hour slot to pre-fill event creation), Day, Month, and Event Summary list.
- **Timezone/DST Protection:** Preserves Google Calendar's exact wall-clock times on older Android devices with stale `tzdata` plus optional manual hour offset.
- **Optional Feast Calendar:** Toggleable Eastern Orthodox Old Calendar (Julian) major feasts via Orthocal API.

### 2. Multi-Source Photos, Videos & Smart Screensaver
- **Switchable & Mixable Photo Sources** in **Settings → Photo Sources** — including **Google Photos** and **Amazon Photos** storage support (missing from the similarly named branded calendar):
  - **Immich (Self-Hosted LAN):** Streams albums, `"On This Day"` memories, videos (muted by default, tap for sound), daily reshuffled random library batches, and named-person / identified-face filtering directly over LAN with no bulk downloads.
  - **Google Photos (Shared Albums):** Paste one or more `photos.app.goo.gl/...` shared album links (including auto-updating People & Pets albums) — auto-updates with zero Play Services or deprecated OAuth scopes.
  - **Amazon Photos (Shared Albums):** Paste `amazon.com` / `amazon.ca` shared album links; signed links refresh automatically every 30 minutes.
- **Smart Layout Modes:** Adaptive portrait tiling + lightweight blurred landscape fill, clean fit, crop, or tiled collage.
- **Slideshow Clock & Weather Styles:** 10 customizable photo-clock overlay styles with live preview popup, swipe navigation, tap-to-wake, and next-event indicator.
- **Fullscreen Split-Flap Flip Clock:** 5 theme-aware industrial flip-clock styles as an alternative screensaver mode.
- **Day/Night Schedule:** Keeps screen awake during active hours (e.g., `7:00 – 22:00`) and dims into Night Mode after hours.

### 3. Kids' Chores, Star Rewards & Telegram Bot Integration
- **Shared "Chores for Grabs" Board:** Kids can claim, release, and complete chores to earn stars.
- **Batch Entry:** Add multiple chores at once using comma-separated titles (in-app or via Telegram).
- **Star Redemption & History:** Convert stars into tablet screen time or cash (customizable ratio, default `300 ★ = 30 min` or `$3.00`) with full per-kid redemption history.
- **Two-Way Telegram Bot:** Sends notifications when chores are grabbed/completed or stars are redeemed, and listens for `/addchore <task>` commands from your family Telegram chat (plus optional n8n webhook support).

### 4. Optional Toggleable Modules
Every secondary module can be toggled ON or OFF in **Settings → Display** (hiding its nav rail button, Dashboard cards, and background sync):
- **Lists & Google Keep Bridge (`keepbridge/`):** Bidirectional Google Keep checklists synced via the included lightweight Python FastAPI bridge — or disable completely if you don't use checklists.
- **Weather Forecast (Open-Meteo):** Live current conditions, 24-hour strip, 7–10 day forecast, UV/wind/humidity/sunrise arc, and worldwide city search (no API key required).
- **Kids Drawing Pad:** Simple touch paint canvas for kids; drawings rotate into the Dashboard & slideshow for 3 days before auto-pruning.
- **Rockies Ski Resort Webcams & Snowfall:** Optional live webcam grid + 24h snowfall/depth for 9 Canadian Rockies ski resorts (off by default in the public build; refreshes only while open).
- **Home Server Services & Media Strip:** Live health indicators + PIN-protected embedded LAN dashboard WebView (theme-synced to Light/Dark mode) and optional "What's New" strips for **Emby** and **BookOrbit**.

### 5. Kid-Safe Kiosk & 2 GB RAM Engineering
- **Home Launcher Capable:** Can be set as the Android default Home app so the tablet boots straight into Zkylight.
- **Kid Lock Mode:** Hold the Lock button for 5 seconds to pin the tablet to a single screen (e.g., Photos or Drawing) with configurable toddler-proof unlock challenges (Swipe Up + Hold 5s, Hold 5s, 1-2-3 Sequence, Simple Math, or Parent PIN).
- **Hidden Parent PIN:** PIN-protected settings and destructive actions with a 3-minute unlock session.
- **5 Built-In Themes + Configurable Brand Logo Icon:** Skylight Light, Midnight Dark, Warm Sand, Nordic Forest, and Ocean Breeze.
- **Memory-Disciplined for 2 GB Tablets:** Strict 16 MB `RGB_565` Coil bitmap cache, downscaled blur backdrops, bounded 10 MB ExoPlayer video buffers, and automatic off-tab WebView reclamation (~85–110 MB PSS in steady state).

---

## Repository Structure

```text
Zkylight/
├── app/                         # Android Jetpack Compose tablet application (Kotlin)
│   └── src/main/java/com/example/zkylight/
│       ├── data/                # Local store, Immich, CloudPhotos, Google Calendar, Keep, Weather, Ski Cams, Media
│       ├── model/               # State & configuration data classes
│       └── ui/
│           ├── components/      # FlipClockOverlay, ClockWeatherPill, PIN & Unlock dialogs
│           ├── screens/         # Dashboard, Calendar, Chores, Lists, Photos, Draw, Weather, SkiCams, Services, Settings
│           └── theme/           # 5 Material 3 light & dark theme palettes
├── keepbridge/                  # Optional bare-metal Python FastAPI bridge for Google Keep sync
│   ├── app.py                   # FastAPI server + gkeepapi sync engine
│   ├── get_keep_token.py        # One-time Google Keep master token helper
│   ├── get_google_refresh_token.py  # One-time PC helper for Google Calendar OAuth refresh token
│   ├── install_and_run.sh       # Bare-metal Linux installer (no Docker required)
│   ├── zkylight-hub.service     # systemd service unit template
│   ├── .env.example             # Configuration template (copy to .env — never commit .env)
│   └── README.md                # Keep Bridge setup guide
└── docs/screenshots/            # Sanitized showcase screenshots
```

---

## Quick Start

### 1. Build the Android APK
Requirements: **JDK 17+**, **Android SDK (API 35/36)**.

```bash
# Linux / macOS
./gradlew :app:assembleRelease

# Windows PowerShell
.\gradlew.bat :app:assembleRelease
```

The compiled APK is generated at:
`app/build/outputs/apk/release/app-release.apk`

> **Release Signing:** Out of the box, `:app:assembleRelease` falls back to your local debug keystore so you can sideload immediately. For your own signed production builds, create a gitignored `keystore.properties` in the project root with `storeFile`, `storePassword`, `keyAlias`, and `keyPassword` (or set `ZKYLIGHT_KEYSTORE_PATH`, `ZKYLIGHT_KEYSTORE_PASSWORD`, `ZKYLIGHT_KEY_ALIAS`, and `ZKYLIGHT_KEY_PASSWORD` environment variables).

### 2. Sideload onto an Android Tablet (ADB — No Custom Launcher Needed)
You do **not** need to install a separate third-party launcher on your Skylight display. Simply unlock ADB / enable **Wireless Debugging** using the method documented by [dinewby88/SkylightMaxCalendarADB](https://github.com/dinewby88/SkylightMaxCalendarADB), connect over Wi-Fi, and push your custom `.apk` directly:

```bash
# Pair & connect over Wireless Debugging (see dinewby88/SkylightMaxCalendarADB for device steps)
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell am start -n com.example.zkylight/.MainActivity
```

*(Zkylight also includes built-in Android Home status if you want to set it directly as the default startup app in Android Settings.)*

### 3. First-Run Configuration
1. Tap **Settings** (bottom-left) and unlock with the default PIN **`1234`** — immediately change your PIN via **Change PIN**.
2. **Profiles:** Edit or add your family members (Parents & Kids) with custom colors and emojis.
3. **Calendar:** Connect a Google Cloud *Desktop App* OAuth client (or run `python keepbridge/get_google_refresh_token.py` on a PC and paste the refresh token), or link any `.ics` URL.
4. **Photo Sources:** Enable **Immich** (enter your LAN URL + API key), **Google Photos** (paste shared album link), **Amazon Photos** (paste shared album link), or mix multiple sources.
5. **Display:** Choose your theme, weather city, screensaver mode (Photo Slideshow or Flip Clock), and toggle optional modules (**Lists**, **Kids Drawing**, **Weather**, **Ski Cams**) on or off.
6. **Optional Keep Bridge:** Follow [`keepbridge/README.md`](keepbridge/README.md) to run the bare-metal Google Keep sync bridge on any Raspberry Pi or Linux mini-PC on your LAN.

---

## Development Milestones & Summary of Changes

Built iteratively from initial prototype to a full multi-module family wall hub (**10 UI modules**, **12+ service integrations**, **5 themes**, **10 photo-clock styles**, **5 flip-clock styles**):

- **Core Hub & Calendar:** Landscape navigation rail, Home launcher support, 4 persisted calendar views (Week, Day, Month, Summary), slot-tap event creation, 2-way Google Calendar OAuth without Play Services, DST-safe wall-clock parsing, and optional Orthodox Old Calendar feasts.
- **Multi-Source Photos & Screensaver:** On-demand Immich streaming (albums, videos, `"On This Day"`, daily random reshuffle, named-person/face filtering), Google Photos & Amazon Photos shared album syncing, adaptive portrait tiling + blur fill, customizable clock overlays, and fullscreen industrial split-flap Flip Clock.
- **Chores, Lists & Kids Experience:** Shared chores board with comma-separated batch creation, star-to-time/cash redemptions + history, two-way Telegram Bot (`/addchore` + alerts), optional Google Keep Bridge (`keepbridge/`) with toggleable Lists module, 3-day rotating Kids Drawing pad, and toddler-proof Kid Lock Mode.
- **Weather, Ski Cams & Home Server:** Open-Meteo 24h & 10-day Weather module with city search, optional Canadian Rockies Ski Resort webcams + 24h snowfall, theme-synced embedded LAN dashboard, Emby & BookOrbit "What's New" strips, and 2 GB RAM stability hardening.

---

## Credits & Acknowledgements

- Huge thanks to **[dinewby88/SkylightMaxCalendarADB](https://github.com/dinewby88/SkylightMaxCalendarADB)** — running and sideloading custom Android apps like Zkylight directly onto Skylight wall displays via ADB/Wireless Debugging is all possible thanks to their method and guide.

---

## Support the Project

If Zkylight helps your family or brings new life to your wall display, consider buying me a coffee:

[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20Me%20a%20Coffee-FFDD00?style=for-the-badge&logo=buy-me-a-coffee&logoColor=black)](https://buymeacoffee.com/pavlosla)
👉 **[https://buymeacoffee.com/pavlosla](https://buymeacoffee.com/pavlosla)**

---

## License

Released under the [MIT License](LICENSE).
