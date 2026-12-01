<p align="center">
  <img src="docs/images/banner.png" alt="Kick Android TV MOD" width="100%">
</p>

<h1 align="center">Kick Android TV MOD Patcher</h1>

<p align="center">
  Patch the original Kick app directly on your Android TV with your remote. No PC or root required.
</p>

<p align="center">
  <a href="https://github.com/PREMIUMSMART-MOD/kick-android-tv-mod/releases/latest/download/Kick-Android-TV-Patcher.apk"><img src="https://img.shields.io/badge/Download_the_patcher-APK-245C37?style=for-the-badge&logo=android&logoColor=83F859&labelColor=202B24" alt="Download the patcher APK"></a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Patcher-0.1.2-245C37?style=flat-square&labelColor=202B24" alt="Patcher 0.1.2">
  <img src="https://img.shields.io/badge/Kick-1.13.1_(213)-245C37?style=flat-square&labelColor=202B24" alt="Kick 1.13.1 (213)">
  <img src="https://img.shields.io/badge/Android_TV-8.0%2B-245C37?style=flat-square&labelColor=202B24" alt="Android TV 8.0+">
  <img src="https://img.shields.io/github/downloads/PREMIUMSMART-MOD/kick-android-tv-mod/total?style=flat-square&label=Release%20asset%20downloads&color=245C37&labelColor=202B24" alt="Downloads across all release assets">
</p>

<p align="center">
  <img src="docs/images/patcher.png" alt="The patcher on an Android TV box" width="92%">
</p>

## ✨ What the mod changes

| Feature | What you get |
|---|---|
| ⏱️ **Live latency** | Choose a 3, 5 or 8 s target and see the measured live offset in the player. |
| 🔀 **Automatic raids** | Follow the streamer when they raid another channel. |
| 🎚️ **Audio compressor** | Evens out loud and quiet moments, with a player button and a setting. |
| 🏷️ **Category filters** | Separate switches for Just Sleeping and ASMR. |
| 💬 **Chat hidden by default** | More room for the stream. |
| 📺 **1080p by default** | Whenever the stream offers it. |
| 📶 **Steadier streams** | Playback retries, playlist, thumbnail and viewer-count refresh fixes. |
| 🛡️ **Telemetry preferences** | Disables the analytics and crash reporting covered by the profile. |

The mod installs **next to** the official Kick app and does not change it.

<details>
<summary><b>Full list of changes in the 1.13.1 profile</b></summary>

- Target live latency of 3, 5 or 8 seconds in Preferences, and the measured live offset in the player. Actual latency depends on the stream and connection.
- Automatic raid navigation through the app's realtime connection.
- Audio compressor with a player button and a matching preference.
- Separate Just Sleeping and ASMR category filters.
- Chat hidden and 1080p selected by default where available.
- HLS retry and playlist-refresh adjustments; viewer-count and Following/thumbnail refresh improvements.
- Player mature-content confirmations skipped; telemetry consent and collection settings disabled. The Home featured preview can still show its own mature-content warning.
- MultiView keeps its own quality limits and live settings.

All changes come as one tested profile for this Kick version. Category, audio and latency controls stay inside the app.

</details>

## 🚀 Get started

1. **Install the patcher.** Download `Kick-Android-TV-Patcher.apk` on your TV (for example with the **Downloader** app or a file manager) or copy it from a USB stick, then allow installing apps from that source.
2. **Original** → **Get original APKM** opens the exact Kick 1.13.1 file on APKMirror. Download it in the TV browser.
3. **Patch** → **Open Downloads** or **Choose APKM** and pick the file. The patcher checks it, applies the changes and signs your app on the TV. On the tested Canal+ box this took about half a minute.
4. **Install** → **Install on this TV** and confirm Android's dialog. **Save a copy** keeps the APK for later.

> [!TIP]
> No file picker on your TV? Open the APKM from a file manager and choose **Kick Android TV Patcher**.

> [!IMPORTANT]
> **Keep the patcher installed.** Your mod is signed with a key that is created on this TV and stays inside the patcher. Updating the mod later needs the same key, so don't uninstall the patcher or clear its data.

> [!WARNING]
> Seeing **"A different signing key is already installed"**? The installed mod uses a different signing key. The patcher stops here and preserves your installation. To update it in place, use the same signing key as before. Uninstalling the mod removes its local data.

## 📦 Supported original

- **App:** Kick: Live Streaming **for Android TV**
- **Version:** **1.13.1** (build 213)
- **Variant:** arm64-v8a + armeabi-v7a · 320 dpi · Android 8.0+
- **File:** `.apkm` with the base APK and three splits, each checked by SHA-256

[Open the exact variant on APKMirror](https://www.apkmirror.com/apk/kick-live-streaming/kick-live-streaming-android-tv/kick-live-streaming-android-tv-1-13-1-release/kick-live-streaming-android-tv-1-13-1-android-apk-download/). Other versions are rejected before anything changes.

## 🔄 Updates

The patcher checks for updates when you open it. **Update ready** appears when a newer build is available. Select **Updates** to check immediately. When Kick releases a new version, wait for the matching patcher update, then repeat steps 2–4.

## 📸 Screenshots

| Player | Preferences |
|:---:|:---:|
| <img src="docs/images/player.png" alt="Player with the measured live offset and audio controls" width="100%"> | <img src="docs/images/settings.png" alt="Preferences in the patched app" width="100%"> |

The player and preferences images were captured on Kick 1.11.0. [Screenshot details](docs/SCREENSHOTS.md).

<details>
<summary><b>❓ FAQ</b></summary>

**Why not a ready-made mod APK?** Releases distribute the patcher APK. The supported Kick APKM is supplied separately. You download the original yourself and the patcher modifies it on your TV.

**Does it need internet?** Only to download the original and patcher updates. Patching runs on the TV.

**Which devices?** The patcher requires Android 8.0 or newer. The full TV workflow was tested on a Canal+ Android TV box running Android 10. Google TV hardware has not been separately verified.

**Will it replace my Kick app?** No. The mod installs next to the official app.

</details>

<details>
<summary><b>🛠️ For developers</b></summary>

`app/` is the native Java Android TV application, built against SDK 35, minimum API 26. Internet access is used for patcher update metadata and the patcher APK; original Kick files are processed locally. `apksig` 8.7.2 signs the output with APK Signature Scheme v2 and aligns stored libraries to 16 KB. This alignment does not change the ELF compatibility of upstream libraries.

`maintainer/` contains release-preparation tools, not a PC patcher for end users:

```text
python maintainer/prepare_profile.py --apkm ORIGINAL.apkm --tested-mod LOCALLY_TESTED_MOD.apk --out app/assets/profile
python tests/verify_profile.py --apkm ORIGINAL.apkm --tested-mod LOCALLY_TESTED_MOD.apk
python maintainer/build.py --debug
```

The profile contains per-entry copy instructions, compressed binary deltas and original mod additions. It contains no complete Kick APK or input modules. The decoder operates on files and streams rather than holding the complete APK in memory. Source hashes and reconstructed entry hashes are checked; the signed APK is verified again before it becomes the installable result.

The build uses JDK 11+, Android SDK 35 and build-tools 35.0.0. Override local paths with `--sdk` and `--jdk`. The dependency is fetched from Google's Maven repository if absent and its SHA-256 is pinned. For a signed release, provide your own keystore with `--signing-keystore` and its password through `PATCHER_STORE_PASSWORD`. Keystores are excluded from source control. The default development signing key must not be presented as a release key.

Profiles, publishing and test results: [docs/UPDATES.md](docs/UPDATES.md) · [docs/TESTING.md](docs/TESTING.md) · [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md)

</details>

---

<sub>Unofficial project, not affiliated with or endorsed by Kick. Kick's name and app belong to their owners. Patcher source: Apache License 2.0 · Audio compressor and icons keep their original attribution, see [THIRD-PARTY-NOTICES.md](THIRD-PARTY-NOTICES.md).</sub>
