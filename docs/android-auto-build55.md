# Auto Preview 2 build 55 — audio controls, disconnect and history

The moving-state task buttons now open public audio libraries rather than ignoring the tap. The audio list fills the available viewport and remains visible after selecting a track, with Previous/Next and category navigation. Voice play requests resolve TV/radio names before falling back to Tube search. The app explicitly includes the compatibility media browser client needed to search the existing audio service.

Paused car players are retained. Tube Play from a hidden video view transfers to native audio instead of sending an ineffective iframe command. Leaving an actively playing Tube video also requests audio handoff. Source ownership is committed before restoring the parked picture so delayed legacy callbacks cannot take over the session. Pending voice/skip selections are invalidated by Stop/disconnect.

The projection service stops the shared car player when Android Auto unbinds or destroys it. Tube history persists the public video ID, real title and playback position. A parked history selection opens the official iframe and seeks once it begins playing; YouTube may require a further Play tap. Audio history selections resume through the native player. Preparing the audio source while the visible video plays reduces extraction delay, but changing decoders/network buffering can still cause a short interruption.

## Artifact

- Runtime source: `31036cada74b44cfd8d8423c8029540a7a1ffe6a`.
- Successful CI: https://github.com/Quangdevil/QuangTV/actions/runs/48055470972.
- Package: `com.quangduren.quangtv.autopreview2`, version code 55.
- APK: 122382090 bytes.
- SHA-256: `e2cd47d73f4c7cb262bd2779793c65a6d7b9e9c5c25a4c0dd4bbb94ce861fc0f`.
- Stable Preview signer; the installed base APK matched these exact CI bytes after KingInstaller Classic installation, Root/Shizuku off.

## Verification and limits

Testing was silent, on Android 17 / Android Auto 17.9.664044-release, DHU Release mode with consumer receiver identity. No physical Ford/VF8/Samsung hardware was connected. No microphone audio was captured.

Exact build 55 checks:

- No saved source: connect/play/pause/stop left actual audio clients 0, state NONE and notifications 0.
- Recognized-text voice action `VTV1`: selected VTV1, played, paused, resumed and stopped; final active audio and notification counts were 0. This tests `onPlayFromSearch`, not speech recognition.
- History survived update and a cold process restart: the selected video resumed from 28.348 seconds (first recorded playing state 28.390 seconds), after a user Play gesture in YouTube.
- Paused the video, opened the three-card dashboard, then pressed Play: a native AudioTrack started at 48.998 seconds, following the parked pause at 48.975 seconds.
- Disconnected DHU while audio was playing, without pressing Stop: no active app audio clients remained. Cold history still contained the played video at 75.259 seconds.
- History retained the real video names rather than replacing them with the iframe's generic “Video YouTube” label.

Additional UI regressions on builds 53/54, whose navigation/search/disconnect code is unchanged in 55 (55 only adjusts history title preservation): parked Android Auto keyboard appeared; moving-state TV list selected VTV1 and Next selected/played VTV2; moving-state Tube list selected another video and played its audio; disconnect stopped both TV and Tube playback. Build 54 established the hidden-view native-resume fix repeated on build 55.

Flutter analysis/tests, integration patch test, parked-sensor regression and typed iframe/microphone-delegation test passed. The parked video gate was not relaxed. Keyboard availability while driving is controlled by Android Auto. The app's Tube microphone delegates to Android Auto search UI; actual car microphone recognition/Google services remain unverified. Maps permission placeholders in dashboard screenshots are unrelated to the media checks.
