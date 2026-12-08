# Android Auto Preview 2 build 45

Music now browses four public libraries (TV, Radio, Podcast, QuangTube) instead of a flat TV-only list. VTV remains first in numeric order. The projection service keeps its shared media transport bound for the full Auto connection so the dashboard controls retain the active player when the media launcher icon is hidden.

QuangTube transfers from the parked iframe to native audio at the current position when driving restrictions activate. Returning to a parked projection restores the picture and playback position. Native frame recognition supplements the typed iframe transport; bundled transport version 1.2 updates existing Gecko profiles. Explicit paused/stopped state wins over stale webpage flags. Stop invalidates pending playback and does not resume merely because parking status changes.

Successful public YouTube audio sources are held in memory for five minutes (at most eight entries). Repeated transitions reuse that source; failed preparation requests a fresh source. Transient extraction failures retry once. Age restrictions remain enforced. No private source or account cookies are exported to the Auto library.

## Artifact

- Runtime source: `425d991799055b7f22d47278755248de456cc3be`
- CI: https://github.com/Quangdevil/QuangTV/actions/runs/47807391671 — successful.
- Package: `com.quangduren.quangtv.autopreview2`, version code 45.
- APK bytes: 122376706.
- SHA-256: `95443ac412bfa4dcbfca0264c0df4a8c554ef3494d795457f3ed980c039d696d`.
- Stable Preview signer; installed base APK matched the CI artifact hash after installation through KingInstaller Classic (Root/Shizuku off).

## Validation

Exact APK tested silently on Android 17 / Android Auto 17.9.664044-release with DHU Release mode and consumer receiver identity. This is emulator evidence, not a physical Ford/VF8/Fold test.

- Installed media-browser probe: four root groups; 95 TV entries, 10 radios, 9 podcasts, 80 episodes in the sampled podcast, and 16 Tube items at test time.
- No-source connect/play/pause/stop: actual audio clients 0, playback state NONE, notifications 0 throughout.
- QuangTube: parked AAudio playback → driving native AudioTrack → parked picture restored. Repeated driving transition played successfully using the recent source. Exactly one active app audio client at each playback check.
- Dashboard Tube pause/resume: the same native AudioTrack changed paused/started; returning parked after Stop remained state NONE with no active audio client.
- Radio: VOV Giao thông Hà Nội played; dashboard pause stopped its actual AudioTrack. A dashboard tap was repeated after the first UI action did not reach the expected state; the completed check verified PAUSED and zero active clients.
- Podcast: selected episode 506 played; dashboard Next changed metadata and actual playback to episode 505.
- Only Mây · Video was shown in the launcher during final runtime tests. The audio component was hidden through Customize launcher, not disabled.
- CI integration, parked sensor regression, Flutter analysis/tests and iframe transport test passed. Parked/moving sensor gate implementation was not changed.

Source/catalog/network availability remains external: first extraction can take several seconds, and restricted/unavailable videos or station URLs can still fail. No physical-vehicle compatibility guarantee is inferred from DHU. Maps in dashboard screenshots shows its own location-permission placeholder; it is unrelated to media playback.
