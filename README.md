# Map Wrapped (Android)

Turn your Google Maps Timeline into a **Spotify Wrapped-style** interactive story—100% on-device.

## 1. How to get your Google Maps Timeline

Because Google moved Timeline to on-device storage, you export it directly from your phone instead of Google Takeout:

### Android
1. Open the system **Settings** app (not Google Maps).
2. Tap **Location** → **Location services** → **Timeline**.
3. Tap **Export Timeline data**.
4. Confirm and save `Timeline.json` (e.g. to **Downloads**).

### iPhone (iOS)
1. Open **Google Maps** → tap your **profile picture** → **Your Timeline**.
2. Tap the **⋯** menu → **Location & privacy settings**.
3. Tap **Export Timeline data** and save `location-history.json`.

> The app also supports legacy Google Takeout `Semantic Location History` JSON files (`timelineObjects`).

## 2. What the app includes
- **Zero-upload privacy:** parses your JSON locally using Android's file picker (`OpenDocument`).
- **Demo mode:** tap **Preview with Demo Data** to test the story immediately.
- **Year selector:** view **All Time** or pick a specific year.
- **7-slide Wrapped story** (swipe or tap left/right edges):
  1. Intro summary
  2. Total distance & % around Earth
  3. Transport mode breakdown (animated bars)
  4. Longest single trip
  5. Top 5 most visited places
  6. Monthly travel rhythm bar chart, busiest day & longest streak
  7. Travel persona + **Share My Wrapped**

## 3. Open & run
Open this folder in **Android Studio** (JDK 17, Android SDK 35), let Gradle sync, and press **Run** on an emulator or Android device (API 26+).

```bash
# Run unit tests (once Android Studio / JDK 17 is installed)
./gradlew test
```
