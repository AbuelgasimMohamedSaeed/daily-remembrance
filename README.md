# daily-remembrance (أذكاري)

Offline Android reader for my daily wird:

- فتح الرسول (Imam Muhammad Uthman al-Mirghani): opening du'a → today's hizb → closing du'a
- The whole of Surah al-Baqarah (Madani mushaf, pages 2–49)
- Progress (streaks, last 4 weeks), word for today (Quran verses), night mode, settings

## How it is built

- `assets/index.html` — the whole app screen (HTML/CSS/JS, one file). `WEB_VERSION` inside it.
- `assets/fath/`, `assets/baqarah/`, `assets/fonts/` — pictures and fonts, always inside the APK.
- `src/.../MainActivity.java` — WebView shell. Serves assets from `https://appassets.androidplatform.net/`,
  pauses when in the background, and downloads newer `index.html` from this repo (see below).

## Releasing

Screen-only change (HTML/CSS/JS, no new pictures, fonts or Java):

1. Raise `WEB_VERSION` in `assets/index.html` and `web` in both `live.json` and `assets/live.json`.
2. Push to `main`. Installed apps download the new page on their next open — no reinstall.

App change (Java, manifest, new pictures/fonts):

1. Raise `versionCode`/`versionName` in `AndroidManifest.xml`, and set `minApk` in `live.json` to that `versionCode`
   if the page needs the new app.
2. Push to `main`. GitHub Actions builds, signs and publishes release `v<versionCode>` with `Adhkari.apk`;
   the app shows a "new version" message with a download button.

Signing needs the `KEYSTORE_PASSWORD` repository secret. `wird.jks` is protected by that password.

## Sources

- Mushaf pages: King Fahd Complex Madani mushaf, via [akram-seid/quran-hd-images](https://github.com/akram-seid/quran-hd-images).
- Word-for-today verses: Uthmani text from QuranEnc via the `quran-json` package.
- Fonts: IBM Plex Sans Arabic and Amiri (SIL Open Font License).
