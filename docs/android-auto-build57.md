# Auto Preview 2 build 57 — Mây tabs, Tube volume and proxy routing

The car activity uses a horizontal Mây task bar, with matching dark/mint audio controls. TV, Tube, Podcast, Radio, Private and Browser fit across the tested 960-pixel app viewport; history/search and the app fullscreen action share the scrollable bar. Entering a moving state opens the active public audio source list in the same video activity. Video/browser surfaces stay gated while moving. Source selection, Previous/Next and Stop remain available there.

The bundled Gecko extension remembers the Mây Tube volume, sends typed iframe volume/mute commands and prevents stale iframe values from resetting the range control. This applies to the Mây Tube page, not the car's hardware volume. The extension now also clicks visible, enabled YouTube Skip Ad buttons inside YouTube frames. Additional advertising hostnames are blocked. This is best effort; unskippable or stream-integrated ads are not guaranteed removed.

Proxy settings add an opt-in physical-network socket route. When both the proxy and this setting are enabled, Android resolves the proxy hostname on a validated non-VPN network and binds the upstream socket to that network. Only the proxy uplink is bound; the process is not globally rebound. A failed connection does not fall back to a different route. VPN policy/lockdown can forbid bypass. This is not a universal VPN bypass and does not route unrelated applications or UDP/WebRTC.

## Exact artifact

- Runtime source: `e8272bd3c62762ade97bc6b64a206ebe3520e999`.
- CI: https://github.com/Quangdevil/QuangTV/actions/runs/48215470275 (success).
- Package `com.quangduren.quangtv.autopreview2`, version code 57.
- Size: 122414768 bytes.
- SHA-256: `be2ae02e99ab3ed91ea0d3480fc9ab066f33c16e5c5435dc7183b01b256816be`.
- Stable Preview signer; installed base APK bytes matched the CI artifact.
- Installed through KingInstaller Classic 2.5, Root/Shizuku off: recorded installer `com.android.vending`, initiating installer `com.google.android.packageinstaller`.
- Packaged extension version 1.4; volume/control/skip scripts matched repository source.

## Verification

All emulator and DHU media testing was silent: emulator `-no-audio`, DHU `SDL_AUDIODRIVER=dummy`. Android 17 and Android Auto 17.9.664044-release, DHU consumer receiver in Release mode. No physical Ford/VF8/Samsung device was connected. No microphone recording occurred.

Exact build 57:

- Native library: four roots; TV 95, Radio 10, Podcast 9 (first show's episodes 80), Tube 18.
- No saved source: connect/play/pause/stop each left active audio clients 0 and notifications 0.
- Parked Tube: a real video picture and one active Gecko AAudio client. Changed the slider from 70% to 26%, kept playing, then opened a new Tube page and the same history item; the slider remained 26%.
- Moving transition: video hidden, Tube audio continued through native AudioTrack at the saved position and the Tube list appeared automatically.
- Selected another Tube item in the same activity while moving: metadata changed to the selected title and native audio played.
- Selected VTV1, used Next to select/play VTV2, then selected/played Radio VOV Giao thông Hà Nội. Podcast list also rendered in the same activity.
- Disconnected DHU while Radio was playing without pressing Stop: actual app audio clients dropped to 0.
- Physical socket setting saved and remained checked after reopening settings. With it enabled and the proxy on, the installed APK connected to an emulator-host HTTP proxy fixture and returned HTTP 200 in 13 ms. This proves the route code works on an available non-VPN emulator network; an active third-party VPN/lockdown policy was not tested.
- Crash buffer empty after these checks.

Automated checks passed: integration patch test, parked-state regression, three Node suites (typed car controls/trusted senders, saved volume/stale events/mute, visible skip button), Java custom connector/fail-closed test, Flutter analysis/tests, APK manifest/Dex/signer verification. The standalone proxy regression also passed authenticated HTTP/SOCKS5, remote DNS, HTTPS CONNECT, ranged downloads, scoped redirect cookies, nested HLS/key URLs and overload isolation.

No actual advertisement was guaranteed to appear in the live YouTube test. The skip behavior was verified with controlled visible/disabled/hidden button fixtures and by checking the packaged iframe script. Real-car compatibility and VPN policy need confirmation on the user's hardware. A brief buffering gap can still occur during the video-to-native-audio handoff.
