# One car playback session

The video entry and the Android Auto media controls now share the Gecko player. Driving restrictions hide the browser but do not suspend its media. Returning to parked reveals the same page. There is no second URL decoder or automatic audio channel reselection during that transition.

## One launcher icon

Android Auto discovers projection and media services separately. Keep `Mây · Video` checked and uncheck `Mây · Điều khiển phát` in **Android Auto → Customize launcher**, then reconnect. This standard phone preference cannot be changed by the APK. The media service remains registered and supplies dashboard playback controls even when its launcher entry is hidden. This was verified after reconnecting the consumer-model DHU.

## Runtime evidence, build 30

The exact CI artifact from run 47654290713 was installed through KingInstaller Classic, with Root/Shizuku disabled. Installed bytes matched SHA256 `66e07d6861d2634139183d322360be2d109faf8e46e5e879d67842c46429d688`. Recorded installer: `com.android.vending`; initiating installer: `com.google.android.packageinstaller`.

The emulator ran Android 17 / Android Auto 17.9.664044, AA Application Mode Release. DHU used the consumer model, synthetic parked/restriction/speed inputs, dummy audio output, and the emulator had no audio device. No real vehicle or phone was connected.

- Native idle MediaBrowser connect/play-without-source/pause/stop: state NONE, zero notifications for all four stages.
- VTV1 video played while parked. Shared media session reported PLAYING with VTV1 metadata.
- With restriction `all` and speed 10, browser imagery was hidden; the same player owner UUID remained `89c709d7-7620-4d2a-9394-c286a1522cb8`. Android AudioPlaybackConfiguration remained `state:started` for the app UID/process. This checks actual audio output state, not merely a claimed PLAYING flag; speaker output was deliberately disabled.
- Dashboard pause changed that owner to playing=false and advanced position from 18050 to 86074 ms. Resume restored playing=true with the same owner. The private legacy Flutter player remained NONE.
- Returning to parked showed VTV1 video without a channel selection or page reload.
- Reconnecting after hiding the media launcher entry left only one QuangTV/Mây launcher icon and retained the functioning VTV1 dashboard card.
- Audio-only channel selection changed to VTV2 while restricted; audio output remained started. Returning to parked displayed VTV2 video. Channel titles with different resolutions were normalized before selection.
- The build-30 audio list used dark text on dark background; the final candidate corrects row color and size, and enables media transport-button flags.

## Checks and limits

Java compilation, manifest patch idempotency, parked monitor lifecycle cases, five channel-message tests (normalization, cancellation, replacement, bounded retries, invalid messages), CI Flutter analysis/tests, packaged manifest/classes/signature verification, and native emulator lifecycle regression are required before release.

Private content retains its existing auto-lock behavior. Third-party sites can apply their own playback/background restrictions; this is not a promise that all Tube or browser media can play in the background. The parked gate remains fail-closed. This is a sideloaded preview, not Google Play approval. Ford and VF8 hardware behavior still requires a real-car check.

## Final release: build 31

Exact CI run 47656203492, source 7893092, APK SHA256 `148382b25e68c69b3dfd4bc19dc600fcfddf761bd84c467dc4c852a44fc039de`, 122731022 bytes. Installed through KingInstaller Classic; installed bytes matched. The unchanged Preview 2 signer was verified.

Repeated on this exact artifact: idle connect/play/pause/stop all NONE and zero notifications; one launcher entry after update; VTV1 parked video → moving audio; VTV2 selection while moving → VTV2 video when parked; readable white audio-channel rows; dashboard pause/resume changed the actual Android audio output between paused/started. All playback stages retained owner `f878a960-3ba2-48b2-b6e5-f5f8f3e3e8e7`. Dashboard pause recorded position 83764 ms, compared with 4017 ms on selecting VTV2; resume kept the same player. Media stop left the session STOPPED/inactive. Crash log was empty. Speaker output remained disabled throughout.

The release includes the exact tested APK and a ZIP of the final screenshots, sanitized service/audio state observations, idle probe output, installer/byte-match record, and machine-checked result.json.
