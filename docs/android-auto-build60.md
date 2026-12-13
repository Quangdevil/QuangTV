# Auto Preview 2 build 60 — phone Tube background playback and autocomplete

QuangTube on the phone now defaults to background playback independently of the TV setting. It stores an explicit choice under `quangtube_background_audio`, exposes a headphones toggle beside the current video title, and keeps the player control's setting synchronized. The existing same-controller media-service path is registered during the visible inactive transition, before Home/screen lock fully backgrounds the Activity. Private playback remains excluded. Notification Stop must remain stopped on return.

Phone search now uses a native Flutter autocomplete overlay with debouncing, history/live suggestions, tap-to-search and a fill-only arrow. Request generations reject old results, URL input is excluded, and request failures fall back to local search history. The suggestion transport is shared by the phone module and Auto bridge. A bounded queue explicitly completes replaced native channel requests instead of abandoning pending Dart replies.

The AA MediaBrowserService/MediaSession and projection components were retained. No code disables either capability or attempts to hide a component globally.

## Exact artifact

- Source: `eae36608b49ac590ca40e7028db4c47126385c8a`.
- CI: https://github.com/Quangdevil/QuangTV/actions/runs/49087810509 (success).
- Package `com.quangduren.quangtv.autopreview2`, version 60.
- APK size 122433123 bytes.
- SHA-256 `f930321c6493563d99f450df3062f300192240631d8737644138d6f71c78d24d`.
- Stable Preview signer verified; installed APK matched the exact CI bytes after KingInstaller Classic update.

## Phone checks on the exact APK

Silent Android 17 emulator; no host volume changes or microphone recordings. No real Samsung/Ford/VF8 device was connected.

- Typed `nhac tre` into the actual phone field with the keyboard open. The overlay showed `nhạc trẻ`, `nhạc trẻ remix`, `nhạc trên xe`, etc. Tapped `nhạc trẻ` and received real search results.
- Selected a public Miu Music Tube video. Native video/audio played and the always-visible headphones button read `Phát nền: Bật` without enabling the old global preference.
- Pressed Home: the attached media session published PLAYING with one active native AudioTrack.
- Set the emulator to sleep; `dumpsys power` reported `mWakefulness=Asleep`. Actual reported player position advanced from 35788 to 97391 ms (61603 ms), with one active audio client throughout the sampled checks.
- Opened the actual notification shade and tapped its Stop control: active app audio clients became 0. Reopened the app: still 0, no automatic restart. A generic shell media-key dispatch did not target this session, so that was not treated as a notification-control test.
- Toggled background playback off through the visible button. A later independent instrumentation read confirmed `flutter.quangtube_background_audio=false`; cleanup restored true.
- An additional playback attempt after closing/reopening the video failed to resolve from YouTube, as did a second public test URL. Consequently, quiet states from that failed source were not used as evidence of off-policy playback. These external source-resolution failures are not fixed by this release; background playback was verified against the successfully decoded public video above.

## Hidden icon / three-card dashboard check

Android Auto 17.9.664044-release, Release mode, silent consumer DHU with the 960-pixel application viewport. Only emulator preferences were changed.

1. Hid `Mây · Video` in Customize launcher and reconnected: it disappeared from the grid. With both QuangTV entries hidden, a test MediaBrowser client started VTV1; the dashboard still displayed VTV1 and its media controls. Pause and resume worked. This test client held the service connection explicitly and was stopped afterwards.
2. Restored `Mây · Video` while leaving `Mây · Điều khiển phát` in Hidden Apps, then reconnected again. Opened Mây Video normally, selected VTV1 from its moving-state audio list, and returned to the three-card dashboard. VTV1 remained visible; tapping the dashboard Pause and Play controls produced PAUSED/0 active audio and PLAYING/1 active audio respectively. This second check used the ordinary car UI, not the test playback client.
3. On final DHU disconnect, no app audio clients remained active. The Media control entry stayed at its original hidden preference and the Video entry was restored visible.

An instrumentation force-stop during the first diagnostic test required opening the phone app before the projection UI could be relaunched. The final ordinary-UI check was performed after that recovery. The Google Maps location-permission placeholder in dashboard screenshots is unrelated to the media result. App crash buffer was empty.

Local focused tests: 15 phone autocomplete/media ownership/public-library tests passed, including debounce, fill-only, selection, stale responses, URL exclusion and Stop ownership. Native/Flutter compilation, integration patch repeatability, parked-state checks, typed iframe controls, saved-volume, skip-button and ad-policy regression checks also passed in preflight/CI.

These checks support hiding only the media launcher entry while retaining its backend service. They do not establish every Android Auto version/head-unit behavior or eliminate YouTube source/provider restrictions, Samsung battery policies, or long-duration background limitations.
