# daily-remembrance (أذكاري)

Offline Android reader for my daily wird:

- Today's hizb from فتح الرسول (Imam Muhammad Uthman al-Mirghani), chosen by weekday
- The whole of Surah al-Baqarah (Madani mushaf, pages 2–49)

It remembers where I stopped and checks GitHub Releases for updates.

## Release a new version

1. Raise `versionCode` (and `versionName`) in `AndroidManifest.xml`.
2. Push to `main`. GitHub Actions builds, signs and publishes release `v<versionCode>` with `Adhkari.apk`.
3. The app shows "تحديث جديد متاح" the next time it is opened.

Signing needs the `KEYSTORE_PASSWORD` repository secret. `wird.jks` is protected by that password.

Mushaf page images: King Fahd Complex Madani mushaf, via [akram-seid/quran-hd-images](https://github.com/akram-seid/quran-hd-images).
