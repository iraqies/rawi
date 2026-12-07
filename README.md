<div align="center">

<img src="docs/banner.svg" alt="Rawi - on-device transcription and translation" width="100%"/>

# Rawi · راوي

**A mobile version of a little family Python script that transcribes French video and translates it to Arabic.**

[![Android CI](https://github.com/iraqies/rawi/actions/workflows/android.yml/badge.svg)](https://github.com/iraqies/rawi/actions/workflows/android.yml)
[![Latest release](https://img.shields.io/github/v/release/iraqies/rawi?color=5B3DE0)](https://github.com/iraqies/rawi/releases)
![Material 3 Expressive](https://img.shields.io/badge/Material%203-Expressive-E0578F)
![On-device](https://img.shields.io/badge/Privacy-100%25%20on--device-3EE0C6)

</div>

---

## What it does

Rawi turns a French video (or any audio file, or the microphone) into a timestamped transcript and a French → Arabic translation, entirely on the phone.

| | |
|---|---|
| 🎬 **File transcription** | Import `mp4`, `ts`, `mkv`, `mp3`, `wav`, … - the audio track is decoded on-device and transcribed with Vosk. |
| 🎙 **Live transcription** | Speak into the mic and watch words appear in real time with an animated waveform. |
| 🌍 **On-device translation** | French → Arabic (or English) with ML Kit. The language model downloads once, then works offline. |
| 💾 **Saved library** | Every transcription is stored in a local database with search, per-segment timestamps and swipe-to-delete with undo. |
| 📤 **Export & share** | Share a clean `.txt` (original + translation) to any app, or copy it to the clipboard. |
| 🎨 **Material 3, Expressive style** | Vivid theme and motion, dynamic color, animated waveforms, springy transitions, wavy progress. |

## Screens

- **Home** - hero card to import a video or go live, plus your recent transcriptions
- **Processing** - animated progress while the audio is decoded, transcribed and translated in a background worker
- **Live** - streaming recognition with an animated microphone waveform and word-by-word text
- **Detail** - original / translation / both views, per-segment timestamps, retry translation, share, copy, delete
- **Library** - search everything you have saved
- **Settings** - theme, dynamic color, target language

## How it works

```
 video / audio ──► MediaExtractor + MediaCodec ──► mono 16 kHz PCM ──► Vosk (FR) ──► segments
                                                                                      │
                                                     ML Kit translate (FR → AR) ◄────┘
                                                                                      │
                                                                       Room database ─┴──► UI (Compose)
```

- **Speech recognition:** Vosk (`vosk-android`) with the small French model, bundled in the APK and unpacked on first launch.
- **Translation:** ML Kit on-device translation, so nothing ever leaves the device.
- **Background work:** WorkManager with a foreground notification, so a long video keeps transcribing while you do something else.
- **UI:** Kotlin + Jetpack Compose with Material 3 in the Expressive design language (bold shapes, springy motion, wavy progress indicators), Navigation Compose, Room, DataStore.

## Install

Grab the APK from the [latest release](https://github.com/iraqies/rawi/releases/latest) and open it on an Android phone (Android 8.0+, arm64 or armv7). You may need to allow installing apps from your browser or file manager the first time.

Everything is built and signed by GitHub Actions - no local toolchain needed.

## Build it yourself

```bash
# Needs JDK 17 and the Android SDK (compileSdk 36), plus Gradle 8.13+ or a wrapper
mkdir -p app/src/main/assets
curl -L -o app/src/main/assets/model-fr.zip https://alphacephei.com/vosk/models/vosk-model-small-fr-0.22.zip
gradle assembleRelease
```

Or just open the project in Android Studio and run it on a device.

## Privacy

No analytics, no accounts, no network calls with your media or text. Audio and transcripts stay in the app's private storage; the only network use is the one-time ML Kit translation model download.

## Project layout

```
app/src/main/java/com/iraqies/rawi/
├── audio/        # MediaCodec decoding, resampling, Vosk engine, live capture
├── data/         # Room database, repositories, DataStore settings
├── translate/    # ML Kit translation wrapper
├── work/         # WorkManager workers (transcription + translation)
├── ui/           # Compose screens, components and the Expressive-style Material 3 theme
└── util/         # formatting, sharing
```

## License

[MIT](LICENSE) - made with ♥ for Dad.
