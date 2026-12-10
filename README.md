# IPTV

A simple Android IPTV player for Xtream Codes providers. Live TV and an easy-to-read guide, nothing else.

## What it does

- **Sign in once** with server, username and password, the same details you'd put in Televizo.
- **Guide:** each channel shows its logo, what's on **now** (with a progress bar and time left), and what's on **next**.
  Pick a category from the title bar, search channels, and tap ⓘ (or long-press) to see the full schedule.
- **Favourites:** add channels from the ⓘ sheet or the heart in the player, then choose "★ Favourites" as your category.
- **Player:** full-screen. Swipe up or down, or use the arrow buttons, to change channel. Tap to show what's on.
  On Android TV boxes the remote's up/down/channel buttons change channel.
- **Less buffering:**
  - Uses a larger buffer than the default.
  - Waits a bit longer after a stall before playing again, so the picture doesn't keep stuttering.
  - Retries dropped connections automatically.
  - Follows the http/https redirects many providers use.
- The channel list and guide are saved on the phone, so the app opens instantly. They update in the background once a day,
  or straight away when you tap ⋮ → *Refresh*.

If a channel won't play, try ⋮ → *Stream: HLS*. MPEG-TS is the default, which matches Televizo's "MPEG-TS (.ts)" setting.

## Install on your phone

1. Open **Releases → Latest build** in this repo on your phone and download `IPTV.apk`.
2. Open it. Android will ask you to allow installs from your browser; allow it, then tap **Install**.
3. Later builds are signed with the same key, so they install over the old one and keep your login and favourites.

Every push builds a new APK automatically with GitHub Actions (`.github/workflows/build.yml`).

## Build it yourself

You need JDK 17 and the Android SDK (or just open the folder in Android Studio):

```
./gradlew assembleRelease
# -> app/build/outputs/apk/release/app-release.apk
```

## Code layout

| File | What it is |
|---|---|
| `data/XtreamClient.kt` | Login, channel list, guide download and stream URLs (Xtream `player_api.php` / `xmltv.php`) |
| `data/XmltvParser.kt` | Streams through the XMLTV guide and keeps only the next ~2 days for your channels |
| `data/Repository.kt` | Saves channels and the guide on the phone; refreshes daily |
| `player/PlayerFactory.kt` | ExoPlayer (Media3) settings tuned for live TV |
| `MainViewModel.kt` | App state, channel changing, auto-reconnect |
| `ui/` | Sign-in, guide and player screens (Jetpack Compose) |

The signing key in `keystore/` exists only so builds can update each other. It is not secret, so don't use it for anything you publish to the Play Store.
