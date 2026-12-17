# Preview 100

Source f233c8bd0aa2687464db1f18ccfa59f035001edb. Candidate 49985140650 and relay 49985814299. The APK is 122458668 bytes with SHA-256 c6323ce7283d7cb15eb164ced64638cc78600281589ff2143f517de669c93c98. The installed APK hash, stable signer, package and projection checks passed. APK download size remains about 122 MB because Gecko and VLC remain bundled.

The initial [AA controls](preview100-evidence/cold-home.png) rendered in the capture taken 1.5 seconds after opening the app. The [QuangTube song list](preview100-evidence/tracks.png) rendered in the capture taken two seconds after tapping its tab. Neither step launched Gecko subprocesses. The default list bundles 12 handpicked Vietnamese songs with YouTube video IDs verified using public YouTube metadata. Artwork and playback still require a connection. This is a fixed selection, without account personalization.

The first selected [music video](preview100-evidence/first-play.png) reached PLAYING 3.73 seconds after the DHU tap command in one sample. A [second song](preview100-evidence/second-play.png) played using the existing Gecko page and retained GPU process. The [restriction transition](preview100-evidence/restricted.png) played the second song through native audio and [automatically restored video](preview100-evidence/restored.png) when AA permitted it again. Cold source timing was not compared against an equivalent old clip. A background extraction still returned a YouTube verification error.

The baseline running Preview 97 delivered 160 additional foreground-service start requests in 35.3 seconds of playback of Big Buck Bunny. A Preview 100 sample on the same emulator with the first music video delivered zero additional requests in 22.8 seconds of stable playback. This measures service churn under two playback samples, not a frame-rate comparison or a measured VF8 speedup. A bridge test also sent 1,000 position updates and checked that pause still passes immediately. History saves and unchanged media notifications are now throttled.

Android 17, AA 17.9 Release, DHU dummy audio and emulator no-audio. No crash entries. Mac microphone was not used. No physical Samsung/VF8 verification. The app installer handoff on Samsung was not reproduced in this test. The APK was installed through the KingInstaller file picker in the emulator.

Published the tested APK to Preview OTA. The app release selector picked build 100 from the live unauthenticated GitHub feed and matched the APK digest. Production latest remained build 216. Playback and the test emulator were stopped.
