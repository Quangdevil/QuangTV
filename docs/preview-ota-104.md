# Preview 104

Source d0c1141003665ab2e83894359cc3d9dfacd85ab0, candidate 50216793736, relay 50217588121. APK 122450460 bytes, SHA-256 cc7f3a0084a7451b2f6afb8429f827a8f8ad5a6869c250ecfc280639fe7a6461. The installed APK matched byte for byte. Stable signer, package, minified projection checks and CI passed.

Android 17 emulator, AA 17.9 Release, no-audio and DHU dummy audio. [QuangTube](preview104-evidence/tube-controls.png) passed ±15 seconds through the app and Android media commands. Its slider selected approximately 3:05. The [37-minute Podcast](preview104-evidence/podcast-scrubbed.png) passed ±15 seconds and scrubbing through native audio on the final APK.

Build 102 reproduced paused video when AA allowed it while native audio remained CONNECTING. The final APK [started video again](preview104-evidence/parked-restore.png) at the preserved position without another tap. Native audio returned to NONE. Host restriction and motion signals still govern access to video. VF8 and Samsung AA 18.1 were outside this test.

Connection sampling with build 100 enabled and disabled captured the first AA screen at about 1.5 seconds in two trials each. Optional media restoration was inactive and QuangTV had no PID at the first capture in the enabled samples. The measurement uses warm emulator connections. The final build removes synchronous writes for sensor diagnostics and suppresses identical messages. Source loading still depends on the network and YouTube.

The [manual Vietmap screen](preview104-evidence/vietmap-manual.png) was checked on build 102. Vietmap login and settings automation were removed. The opt-in QuangTV playback restoration remains separate. In a simulated GSM call on build 102, the Podcast paused and STREAM_VOICE_CALL stayed at 3 before and during the call. Physical call loudness was outside the test. No crash entries on the final APK.

The tested APK was published to Preview. Installation on the emulator used KingInstaller's file picker. The reported Samsung in-app installer handoff issue was outside this change.

The app Dart selector picked build 104 from the live public GitHub feed and verified the asset digest. Production latest remains build 216. The test app and emulator were stopped.
