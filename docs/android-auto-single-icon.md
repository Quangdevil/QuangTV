# One Mây launcher, retained media session

The Preview manifest no longer advertises QuangCarMediaService through the MediaBrowserService discovery action. QuangAutoService remains the Mây · Video projection entry. The application still explicitly binds its media backend, which exposes the existing active MediaSession; no playback engine was duplicated or removed. The automotive media/projection descriptor and exported service component remain.

An isolated manifest-only trial based on Preview 62, signed with the existing Preview signer, was installed only in the Android 17 emulator. Original Google DHU, Android Auto 17.9.664044, Release developer mode: the launcher displayed one Mây · Video entry and no Mây · Điều khiển phát entry. After launching Video normally and playing VTV1, the dashboard exposed its media card. Dashboard pause changed the shared session to PAUSED and stopped its active audio output; resume changed it to PLAYING with one active audio output. Screenshots: [launcher](android-auto-single-icon-evidence/launcher.png), [dashboard](android-auto-single-icon-evidence/dashboard.png).

This does not force AA's media-provider choice. After a fresh connection with no active QuangTV session, AA can show another installed media app until Mây is opened and plays. It does not remove weather or insert a Vietmap dashboard widget. The user's AA 18.1.664444, Samsung and vehicle still require a hardware check. The manifest-only trial APK is not a release artifact; the production candidate is rebuilt from source and separately verified before OTA publication.

Automatic phone video PiP is removed. Background playback and car controls are retained; no global Android Auto/Spotify startup preference is changed.

## Rebuilt release candidate 66

CI run 49224211289 built source `fb1e6289759208bf8469c5303833ec10dbee6dea`. The rebuilt APK passed package/minified-class/stable-signer checks both in CI and on Mac; SHA-256 `774e21e34f9284c99953e22268d46d04b7bd7b0127af66b064ecf98f3098c58e`. Installed in the Android 17 emulator as versionCode 66. AA 17.9 Release/DHU showed one Mây · Video launcher; opening it and playing VTV1 produced the dashboard media card. Its pause/resume controls changed the shared MediaSession to PAUSED and PLAYING respectively. [Candidate launcher](android-auto-single-icon-evidence/build66-launcher.png), [candidate dashboard](android-auto-single-icon-evidence/build66-dashboard.png). Maps location access was disabled in this test device; navigation and actual driving were not part of this test.
