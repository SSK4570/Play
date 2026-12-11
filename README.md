<div align="center">

# NEX PLAYER+

### Your playlists. Your screen. Your playback.

**A modern Android IPTV player for personal M3U playlists, with EPG support and a premium dark player experience.**

[![Android](https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white)](https://www.android.com/)
[![Java](https://img.shields.io/badge/Language-Java-orange?style=for-the-badge&logo=openjdk&logoColor=white)](https://www.java.com/)
[![Media3](https://img.shields.io/badge/Playback-Android%20Media3-blue?style=for-the-badge)](https://developer.android.com/media/media3)
[![License](https://img.shields.io/badge/License-MIT-purple?style=for-the-badge)](LICENSE)

**Developed with ❤️ by [@SSK4570](https://github.com/SSK4570)**

[GitHub Repository](https://github.com/SSK4570/Play) · [Report an Issue](https://github.com/SSK4570/Play/issues) · [Releases](https://github.com/SSK4570/Play/releases)

</div>

---

## ✨ About

NEX PLAYER+ is an Android media player project built around user-provided IPTV playlists. Add an M3U/M3U8 playlist, browse channels by group, view available programme information, and play streams with AndroidX Media3.

> **NEX PLAYER+ does not include or distribute TV channels, playlists, streams, or copyrighted media. Add only playlists and content that you are authorized to access.**

## 🚀 Features

- **M3U / M3U8 providers** — add a playlist from a web URL or local file.
- **Multiple active playlists** — switch on as many providers as you like; their channels load together, and the channel list has chips to turn playlists on or off.
- **Provider management** — add, activate, deactivate, and remove saved providers.
- **Automatic provider selection** — a newly added provider is selected automatically.
- **Channel browser** — browse channel groups, channel names, and available logos.
- **Search** — find channels in your playlist.
- **EPG support** — configure an XMLTV EPG URL; the playlist `x-tvg-url` value can be used as a fallback.
- **Premium player interface** — fullscreen playback, playback controls, a themed progress line, and quality/audio controls UI.
- **Playback engine** — powered by AndroidX Media3 / ExoPlayer.
- **Picture-in-Picture** — use PiP where supported by the device and Android version.
- **Theme options** — choose from the app's available dark colour themes.
- **Android TV support** — browse groups, pick and play channels, add providers and open settings with a remote (D-pad, OK, Back and media keys).
- **Recent channels** — a channel is added to Recent when it actually starts playing, newest first.
- **Automatic GitHub builds** — GitHub Actions builds APKs and publishes a GitHub Release when the workflow succeeds.

## 🎬 Playback formats

The project includes Media3 playback modules for:

| Format / source | Module |
|---|---|
| HLS (`.m3u8`) | Media3 HLS |
| MPEG-DASH (`.mpd`) | Media3 DASH |
| SmoothStreaming | Media3 SmoothStreaming |
| RTSP | Media3 RTSP |
| Progressive media (for example MP4) | Media3 ExoPlayer |

Actual playback depends on the stream, codecs, DRM configuration, network, and device compatibility.

## 📺 Player experience

The player layout is designed around a clean, dark fullscreen presentation with:

- Channel title and playback information.
- Center play/pause and skip controls.
- Bottom timeline with the selected app theme colour.
- Quick access to player options, including quality/audio UI.
- EPG information when enabled and available from the provider.
- Buffering and playback error handling.

Some advanced stream options depend on the stream's available tracks and metadata. A control being visible does not guarantee that every stream offers that option.

## 🧰 Tech stack

- Java
- Android SDK / AndroidX
- AndroidX Media3 1.4.1
- Material Components
- RecyclerView and ConstraintLayout
- OkHttp
- Glide
- Room
- Gson
- XMLTV parsing

## 📦 App information

| Item | Value |
|---|---|
| App name | NEX PLAYER+ |
| Application ID | `com.nex.player.ssk` |
| Minimum Android | Android 5.0 (API 21) |
| Compile SDK | 35 |
| Target SDK | 35 |
| Java compatibility | Java 8 source/target; CI uses JDK 17 |
| Android Gradle Plugin | 8.3.2 |
| CI Gradle | 8.4 |

## 🛠️ Getting started

### Clone this repository

```bash
git clone https://github.com/SSK4570/Play.git
cd Play
```

### Open in Android Studio

1. Install Android Studio and JDK 17.
2. Open the cloned `Play` project folder.
3. Allow Android Studio to sync the Gradle project and install the required Android SDK components.
4. Select a phone or Android TV device/emulator and run the `app` configuration.

### Build locally

The GitHub Actions workflow uses Gradle 8.4. If Gradle 8.4 is installed locally, build a debug APK with:

```bash
gradle --no-daemon assembleDebug
```

> The repository's CI workflow installs Gradle directly, so it does not depend on a checked-in `gradle-wrapper.jar`.

## 📝 Playlist example

Use your own authorized M3U playlist. A basic entry looks like this:

```m3u
#EXTM3U
#EXTINF:-1 tvg-id="channel.id" tvg-name="Demo Channel" tvg-logo="https://example.com/logo.png" group-title="News",Demo Channel
https://example.com/live/stream.m3u8
```

The parser also recognizes common playlist metadata such as `tvg-id`, `tvg-name`, `tvg-logo`, `group-title`, `x-tvg-url`, and stream request headers where provided by the playlist.

### EPG

When adding a provider, enter its XMLTV EPG URL if one is available. The app uses the provider's EPG URL first and can fall back to the playlist's `x-tvg-url` metadata. EPG information is only shown when matching programme data is present and the EPG setting is enabled.

## 📁 Project layout

```text
Play/
├── .github/
│   └── workflows/
│       └── android-release.yml
├── app/
│   ├── build.gradle
│   └── src/main/
│       ├── java/com/nex/player/ssk/
│       │   ├── player/       # Media3 player activity
│       │   ├── provider/     # Provider management, cache, EPG parser
│       │   ├── ui/           # Home, channel list, settings and adapters
│       │   └── utils/        # Models, M3U parser, preferences and themes
│       ├── res/              # Layouts, drawables, icons and themes
│       └── AndroidManifest.xml
├── build.gradle
├── settings.gradle
├── README.md
└── LICENSE
```

## ⚠️ Disclaimer

NEX PLAYER+ is a media-player application. It does not host, provide, endorse, or verify any playlist, channel, stream, or programme. Users are responsible for the playlists and URLs they add and must ensure they have the legal right to access and use that content. The project authors are not responsible for third-party streams or user-supplied content.

## 📄 License

This project is distributed under the MIT License. See [LICENSE](LICENSE) for details.

---

<div align="center">

### MADE BY [@SSK4570](https://github.com/SSK4570) ❤️

**NEX PLAYER+** · [github.com/SSK4570/Play](https://github.com/SSK4570/Play)

</div>
