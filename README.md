# Pulse Audio (Android)

An offline-first Android audio player built with **Kotlin**, **Jetpack Compose (Material 3)**, and **AndroidX Media3 (ExoPlayer + MediaSessionService)** designed for Samsung Galaxy phones (Android 8.0 to Android 15+).

## Installable APK
- **Direct Download**: [Download PulseAudio-1.0.0.apk (9.4 MB)](https://github.com/biswaranjanpati/pulse-audio-android/raw/main/releases/PulseAudio-1.0.0.apk)
- File: `releases/PulseAudio-1.0.0.apk` (9.4 MB, APK Signature Scheme v2)
- Package: `com.pulseaudio.player`
- Min SDK: `26` (Android 8.0 Oreo)
- Target SDK: `35` (Android 15)

## Features
- **Finds all audio files on device**: Scans `MediaStore.Audio.Media` *without* filtering out non-music files, so songs, call recordings, voice notes, downloads, and WhatsApp audio (`.opus`, `.m4a`, `.mp3`, `.flac`, `.wav`, `.ogg`, `.aac`, `.amr`, etc.) are all discovered.
- **Hidden folder & direct file support**: Use the **⋮** menu → **Add folder** to scan `.nomedia` or app-specific folders (like WhatsApp Voice Notes), or **Open audio file directly**. Also registers as an `audio/*` viewer from Samsung My Files.
- **Full playback controls**: Background playback via `MediaSessionService`, Samsung One UI lock-screen & notification controls, seek bar, ±10s skip, shuffle, repeat (Off / All / One), playback speed (0.75x–2.0x), and sleep timer (10–60 min).
- **Library organization**: Search, sort (Newest, Title, Artist, Duration, Size), category chips (All, Music, Recordings, WhatsApp, Downloads, Other), Folders, Artists, Favorites, Playing Queue, and detailed file info dialog.

## Installing on Your Samsung Phone
1. Download/transfer `PulseAudio-1.0.0.apk` to your Samsung phone.
2. Open **My Files** → **Downloads** and tap `PulseAudio-1.0.0.apk`.
3. If prompted, enable **Install unknown apps** for **My Files**.
4. If Samsung **Auto Blocker** is turned on (`Settings → Security and privacy → Auto Blocker`), temporarily turn it off to install the sideloaded APK (you can turn it back on right after installation).
5. Open **Pulse Audio** and grant **Music and audio** permission (and **Notifications** for lock-screen/background media controls).

## Rebuilding from Source
```bash
cd /home/antigravity/PulseAudio
gradle assembleRelease --no-daemon
```
Output APK: `app/build/outputs/apk/release/app-release.apk`
