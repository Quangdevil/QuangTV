# Android Auto Preview 2 build 26 — 2026-12-03

APK source: `43a42d4` ([successful build](https://github.com/Quangdevil/QuangTV/actions/runs/47109782611)). Release: [auto-preview2-build26](https://github.com/Quangdevil/QuangTV/releases/tag/auto-preview2-build26). Package remains `com.quangduren.quangtv.autopreview2`; the stable Preview 2 certificate remains `fe45d5905899b7a0ee9bc8ed358dd03cc2600d8cf87531a95d298e4ee5e1c9c7`.

APK SHA-256: `d24ccd7b22474be55a00acde4c6b04b95beaa190ea3343f9c9420e32b0da4e1b`; 122723374 bytes. The base APK read back after KingInstaller installation matches the exact CI artifact.

## Idle notification regression

The installed build 25 reproduced the user's complaint through an actual Android MediaBrowser/MediaController: connected without a source was state 0/no notifications, but a Play command without a source changed to PLAYING (3) and created one ongoing notification. The source marked Play as successful unconditionally and configured notifications ongoing with foreground retained on pause.

Build 26 on the same Android 17 emulator passed the Connect / Play without source / Pause / Stop sequence: all four states remained 0 and notifications remained 0. Stop clears metadata/queue, state follows the actual player, stale pending source work is invalidated on Stop/Pause, and paused media notifications are not forced ongoing. The portable regression is `scripts/test_auto_idle_lifecycle.py`; run it with JAVA_HOME and ANDROID_HOME pointing to the SDK/JDK, against an installed Preview 2 on an emulator. It refuses physical-device serials and does not select or play media.

Dart analysis has zero issues. The lifecycle, public media catalog and release-selection tests pass (11); the Java parked-monitor regression covers delayed connection, retries, absent/invalid samples, movement and reconnect. A production-only port of the lifecycle fix is tracked in [PR #6](https://github.com/Quangdevil/QuangTV/pull/6), with a separate passing analysis/lifecycle test. Production/latest remains build 216; this preview release does not update the normal package.

## Installer, video and destinations

Testing used Android Auto 17.9.664044, an Android 17 ARM64 emulator, host GPU and the consumer-model DHU comparison described in the earlier consumer-install report. An ordinary shell installation showed only QuangTV · Âm thanh. Installing the identical APK in official KingInstaller 2.5 Classic with Root OFF/Shizuku OFF recorded initiating `com.google.android.packageinstaller` and installing `com.android.vending`. Reconnecting the consumer-model DHU exposed Mây · Video.

Opening Mây · Video showed all six native destinations: QuangTV, QuangTube, Podcast, Radio, Private and Browser. VTV1 rendered clean moving frames fullscreen within the AA application area. A video-only ROI (400,180)-(1000,520), excluding the AA clock and controls, changed by mean RGB absolute difference 64.1573; the frames were visually inspected. The page reported an actual adaptive source of 480p; catalog labels 720p/1080p are not decoder-resolution claims. QuangTube recommendations loaded; the separate native Gecko browser home opened. This does not establish availability of every channel, YouTube video, private library or podcast source.

Sending standard simulated DHU movement restrictions/speed hid the video behind the parked-only message. Clearing the simulated movement restored the page; the fullscreen exit restored the six-button rail. No unknown state is treated as parked and no parked override was added. Crash buffer was empty in this run. Media was muted to 0%, the emulator used `-no-audio` and DHU used `SDL_AUDIODRIVER=dummy`; no speaker listening or microphone test is claimed.

Actual Samsung/One UI 9/VF8 operation remains unverified. A consumer-model DHU reduces the standard developer-model admission exemption but is still an emulator. Installer identity does not constitute Google approval, and no installer can manufacture a missing parked signal from a physical head unit.

## OTA and first installation

The previous build 25 APK lived under `aa-parked-fix-preview1`, outside the `auto-preview2-buildN` pattern consumed by the updater. Build 26 uses the matching tag and asset name. The installed app's own update screen read GitHub metadata and reported current `1.3.0-auto-preview2+26`. Release asset size/digest match the verified APK, and production/latest was checked to remain `quangtv-v1.3.0-build216`.

Build 26 verifies the downloaded archive again before installation and hands Preview 2 updates explicitly to installed `com.example.kinginstaller` via a read-granted FileProvider URI. Missing KingInstaller is an actionable error and does not silently fall back to the ordinary installer; the downloaded APK is retained. The packaged manifest contains the corresponding package-visibility query. The code compiled in CI; this run verified the update check and manual Classic installation, not a future 26→27 OTA installation.

**Bootstrap:** download build 26 and select it in official KingInstaller Classic (Root/Shizuku off), confirm Update over Preview 2, and reconnect AA. Do not uninstall. Older updaters cannot retroactively use the new handoff; perform this first update manually through KingInstaller. Future updates still need the Android/KingInstaller confirmation UI. Maintainer guidance currently recommends Classic for Samsung Android 16/17; Shizuku is not universally preferable. Do not claim successful physical installation or real-car video from these emulator results.

![Video entry after Classic installation](android-auto-build26/launcher.png)
![All six destinations](android-auto-build26/tasks.png)
![Moving VTV1 video fullscreen](android-auto-build26/video.png)
![Movement gate](android-auto-build26/moving-blocked.png)
![QuangTube](android-auto-build26/tube.png)
![Native browser home](android-auto-build26/browser.png)
