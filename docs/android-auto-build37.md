# QuangTV Auto Preview 2 — build 37

## Phone background playback

Open a video in native QuangTube or TV. Tap the video to reveal controls, then choose **Phát nền**. The enabled label is **Nền: Bật**. The preference is saved. Home and screen-off keep the same native player under media foreground-service controls; foreground return retains the same source/position. Stop does not restart when returning to the app. Private content has no background option.

Preview now includes the current production native Tube/browser modules. The phone player uses its own lifecycle policy with `allowBackgroundPlayback`; the media handler observes/controls that actual Media3/VLC controller. There is no background URL reopen or second decoder. This preserves source headers, volume and position automatically, avoiding a second YouTube request that could time out.

## Exact artifact

- Source: `ae9e0991756e4e683b3607add6ded6b77eb2de3a`.
- CI: https://github.com/Quangdevil/QuangTV/actions/runs/47676122327 (successful).
- Package: `com.quangduren.quangtv.autopreview2`, version code 37.
- APK: 122358910 bytes; SHA256 `c9c28a34679e36ef8debf07a7cae6cf197bd79cc7ff38c95a4231efec523a81e`.
- Existing Preview 2 signer verified. KingInstaller Classic installed bytes matched the artifact. Installer recorded `com.android.vending`, initiator `com.google.android.packageinstaller`.

## Runtime verification on Android 17

The exact APK was tested on the QuangAuto17 arm64 emulator. All playback was silent at the host: emulator `-no-audio`, DHU dummy output. Actual Android audio state was inspected; no microphone or speaker recording was used.

1. Native no-source browser connect/play/pause/stop: zero actual active audio clients, state NONE, zero notifications at every stage. Phone video does not autoplay from a headless Auto catalog connection.
2. Native QuangTube loaded its live public catalog and played the real YouTube video “Lược sử khám phá khoa học của loài người | Tengaria | Thế Giới”.
3. Home, screen-off, and return retained the exact same Android AudioTrack: piid 55, session 73, process 5159. Output remained `state:started`. The media session was PLAYING while backgrounded. Foreground video progressed from the observed 1% to 3%, with no source reload. The background preference remained enabled across APK update.
4. Media Stop changed that track to paused. Foreground return and another Home transition kept it paused; no autoplay restart occurred.
5. Android Auto 17.9.664044 in Release mode, consumer-model DHU: single launcher entry preserved after the standard launcher setting; all six Mây tasks remained present. VTV1 played parked. Simulated restrictions/speed hid video while the same Gecko owner and audio output remained active. Parked return restored picture. The parked gate source files were unchanged.
6. Crash log was empty.

Dart analysis, state/ownership/no-source/Auto/OTA tests, manifest idempotency, native Java compilation, and APK manifest/classes/signer verification passed. The separate Android 14 minified fixture lifecycle suite is still running at https://github.com/Quangdevil/QuangTV/actions/runs/47679085594 and is not represented as passed. Its common phone build recipe now retains notification drawables, matching the retention already present in the exact Auto APK tested above.

## Limits

No physical Fold, Ford, or VF8 was connected. Third-party stream availability can vary. Video remains blocked on a moving Android Auto display; a rear display mirroring the driver display is not an independent passenger video output. Production QuangTV's release channel is unchanged.
