# Preview 89: fullscreen player and compact exit

Source e79799373bd5b8b2f11afae265b64947dc1e1977; candidate 49531453401.

The screenshot supplied by the user showed native × Thoát covering the video and AA retaining a Maps pane. Native fullscreen now has a 48 projected-pixel × target with 28px glyph and translucent background, independent of phone density. It remains accessible by its Vietnamese content description. Native Back and restriction exit also restore the page.

The car-only typed extension message toggles reversible fullscreen CSS. The player fills its viewport; media uses contain to preserve aspect ratio. Other page UI is hidden while full so headers/recommendations do not overlap fixed media. Phone layout and AA host restrictions are preserved. Fullscreen occupies the surface AA allocates; it cannot remove host Maps/system climate/navigation regions. Different video/surface aspect ratios retain letterboxing.

Node transport/layout checks passed. Runtime and live OTA results to be added after exact-artifact QA.

Exact-artifact relay 49532594851; APK 122460480 bytes; SHA256 c1416676eb68a32c3d7077f1e2573f2538bfcda1fb8497859b0a326a025cb170. Stable signer/package/minified checks passed. Installed through KingInstaller; pulled base hash matched. The emulator initially refused installation for insufficient storage; removing old QA APKs from its Downloads allowed the update.

AA17.9 Release, Android17 emulator no-audio, DHU dummy audio. [TV fullscreen](preview89-evidence/tv-fullscreen.png), [TV restored](preview89-evidence/tv-exit-restored.png), [Tube fullscreen](preview89-evidence/tube-clean.png), [Tube restored](preview89-evidence/tube-exit-restored.png) visually inspected from the exact APK. Tube played Big Buck Bunny with no page header/recommendation overlay. Both exits restored page controls. Crash buffer empty. Real Samsung/AA18.1/VF8 fit remains unverified.

Published the unchanged tested artifact as auto-preview2-build89. The app Dart selector passed against the live unauthenticated GitHub releases feed with its exact Accept header and matching asset digest after index propagation. Production latest remains quangtv-v1.3.0-build216. Android/KingInstaller confirmation still required; no real Samsung OTA install claim. Test app/DHU stopped and emulator closed.
