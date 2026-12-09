# Auto Preview 2 build 59 — artwork rows, compact player and typed suggestions

The car audio browser replaces full-width transport buttons and plain text rows with a compact layout inspired by music players. Public Tube items have square thumbnails, one-line ellipsized titles, author/duration where supplied, and a trailing play affordance. A persistent mini player shows current artwork/title and Previous/Play/Pause/Next/Stop. TV, Radio, Podcast and history use the same row structure with source placeholders when artwork is absent. All main tasks, history, search and fullscreen fit in the tested viewport's top bar. Native artwork loading is bounded, cached, size-limited and off the UI thread.

Android Auto Search now provides suggestions after two characters with a 300 ms debounce, using Mây's existing public Tube suggestion API. Selection submits that suggestion. Request generations reject stale responses; queued requests are bounded and URLs are excluded. Parked Private/browser input is not sent to Tube suggestions. Android Auto owns the keyboard and blocked it during the moving-state test; the app does not override that restriction.

The Gecko extension (1.5) uses the union of Mây Cloudflare's advertising host snapshot and the existing Preview list. It also adapts Mây's ad-slot marker policy to remove dynamic advertising containers, protecting media-player ancestors, real dialogs, menus, forms and verification/consent controls. YouTube uses explicit display-ad selectors so the player and skip button remain intact. This does not disable every original script as the Cloudflare static-page mode does. It is not a guarantee of ad-free YouTube or removal of advertisements embedded in a stream.

## Artifact

- Runtime source: `9ec01f09488876860ca9d70d4117907842788404`.
- CI: https://github.com/Quangdevil/QuangTV/actions/runs/48312937083 (success).
- Package `com.quangduren.quangtv.autopreview2`, version code 59.
- APK bytes: 122422223.
- SHA-256: `5f94a1588f1d080538a89b3082375dbdc7c279e4aa7933713f274364fe8c9a05`.
- Stable Preview signer; installed base matched the exact CI APK. Recorded installer `com.android.vending`, initiating installer `com.google.android.packageinstaller` after KingInstaller Classic update.
- Packaged volume/control/skip/advertising scripts matched source and extension manifest version 1.5.

## Exact APK verification

Testing was silent: Android 17 emulator `-no-audio`, DHU consumer receiver `SDL_AUDIODRIVER=dummy`, Android Auto 17.9.664044-release / Release mode. No real Ford/VF8/Samsung device was connected. No microphone recording occurred.

- Opened the app: shared state NONE, active app audio clients 0.
- Moving Tube list rendered real thumbnails, compact rows and mini player. Selected a known public history video and confirmed native AudioTrack playback.
- Moving-state Search displayed Android Auto's “Park to use the keyboard”. After setting parked state, the native keyboard appeared.
- Typed `nhac` by tapping actual DHU keyboard keys: suggestions included `nhạc remix`, `nhạc chill`. Changed the text to `nhac tre`: suggestions changed to `nhạc trẻ`, `nhạc trẻ remix`, `nhạc trẻ 2026`.
- Tapped `nhạc trẻ`: the search overlay closed and 19 actual results appeared with thumbnails, authors and durations. Long titles ended in ellipses rather than wrapping through the list.
- Returned to moving state and selected the first result: real native audio playback, matching selected title/artist/artwork. Mini-player Pause stopped active playback; Play resumed at the saved position; Next selected and played the second result (Ness Remix).
- TV list 95, Radio 10, Podcast 9 and podcast episodes 80 rendered in the same row layout. Opened nested podcast episodes and switched back to TV while the current Tube audio continued.
- Opened a known public Tube history item while parked and manually pressed YouTube Play: real picture and Gecko AAudio playback; saved volume remained 26%. The new page-cleaner scripts did not prevent playback.
- Switched back to moving: image hidden and playback transferred to native AudioTrack. Quit DHU while playing without Stop: active app audio clients 0. Crash buffer empty.

Preflight/CI checks passed: native Java compilation, Flutter analysis and ten media-library tests (including artwork/artist/duration propagation), repeatable integration patch, parked-state regression, typed car control/trusted-origin tests, volume/stale-state/mute tests, visible skip-button fixture, Cloudflare host-boundary/cosmetic/player/dialog protection fixture and proxy connector fail-closed regression.

Limitations: no measured ad-removal percentage or guaranteed live YouTube ad was used; controlled ad fixtures and packaged code were checked. The keyboard UI is Android Auto's own interface and can vary by host. Real-car behavior and third-party VPN policy remain hardware checks. Music-player layout is an adaptation, not a pixel-identical reproduction of YouTube Music. Some source items have no author/duration/artwork and retain labeled placeholders. Existing short source/buffering interruptions can still occur during the video/audio handoff.
