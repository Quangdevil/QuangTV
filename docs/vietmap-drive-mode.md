# Lên xe · Vietmap — experimental phone automation

The Auto settings sheet opens a native phone setup screen. This is opt-in and off by default. It uses an AccessibilityService restricted to `vn.vietmap.live`, not an embedded Vietmap map or Android Auto dashboard widget. The existing Google Maps and QuangTV media cards are preserved.

The service observes the official AndroidX car-connection content-provider contract asynchronously. A connection broadcast only triggers a provider re-query; it does not itself authorize a connection state. When projection connects, the service attempts to open Vietmap on an unlocked phone. Samsung/background-launch policy still needs device validation. It cannot unlock the phone. No periodic foreground switching is used. An optional, off-by-default keep-awake setting uses a noninteractive accessibility overlay only while AA is connected, the mode is enabled and the phone is already unlocked. It does not wake or unlock the phone. Leaving Vietmap foreground on the phone allows ongoing UI-based logout detection while Maps stays on the car.

## Calibration on the installed Vietmap version

While parked, enable the accessibility service. Teaching works even when automatic mode is disabled. No screen-marker text entry is required: finish on the home screen and choose “Hoàn tất và lưu”; the service captures end-screen anchors automatically. A stored recipe is explicitly distinguished from a successfully replayed login.

Teach login while the saved-account login screen is visible, use the floating picker to choose each saved-account control, finish on the home screen and save directly from the floating toolbar. The picker captures each selector before executing it, because Android may discard a clicked node after navigation. Teach settings from the Vietmap home screen: use the same picker to visit all required warning settings, select the desired values, and return home. Use its scroll buttons for long lists. Ordinary outside taps are not recorded. Toggles record their final checked state; non-toggle buttons record their exact label/resource identifier and route. A toggle already in the desired state is skipped on replay. Learned scroll-container actions advance until the next taught control is visible, bounded to six scrolls. Empty or ambiguous selectors cannot be replayed. There are no coordinate taps, gestures, password entry or OTP handling. A changed Vietmap version invalidates the old profile. Teaching and manual test are for parked use; there is no verified vehicle-motion signal in this assistant.

Local private preferences store the learned profile, including app version and UI selectors. Labels may contain the saved-account name if that button is taught, so the existing QuangTV manifest disables Android backup. No profile is uploaded. Review learned sequences on the actual phone before enabling unattended use.

After recognizing the first learned login control, the service attempts login, waits for the captured logged-in screen anchors (or a legacy marker), replays the settings route, checks toggle states and waits for the captured completion anchors. It does not claim that a completed route verifies every numeric/audio setting semantically. Numeric values are selected by taught controls and need device confirmation. It does not replace Vietmap's audio focus, GPS, subscription or session logic.

Retries are persisted locally: at most three login attempts in 15 minutes, at least two minutes apart. Only enable session recovery on the driving phone. A missing control times out after 20 seconds; no unbounded clicking follows. Disable stops active automation. Accessibility interruption cancels pending work.

## Detection and limits

A visible Vietmap window can expose its logged-out UI. Accessibility notification events containing the known Vietnamese session-expiry wording can also trigger a check. If Vietmap silently logs out while hidden, detection is **not guaranteed**. This is not a server-side session monitor. After manual completion, manual mode stops; AA connection mode remains active until disconnection. The service does not start Google Maps navigation, read its route, or take over the AA display. Select Google Maps normally on the car.

Notification permission is requested separately. Status notifications do not guarantee audible speech. Locked-device recovery, Samsung background policy, Vietmap custom canvas accessibility, audio interruption/mixing and concurrent Google Maps/Vietmap GPS must be validated on hardware.

## Verification

- Repeatable Android integration patch and package-scoped service manifest test.
- Java compilation against Android API 36.
- Pure retry/selector policy tests, including persisted state and clock rollback.
- Android 17 emulator QA harness with a deliberately labelled simulated Vietmap UI: saved-account login and restoration of camera/music toggles and 3 km/h selection passed. This fixture is not the real Vietmap application and is never distributed as Vietmap.
- Floating-picker calibration captured the six-button settings route before navigation; replay of that actual learned profile after fixture logout/reset restored camera/music toggles and the 3 km/h selection.
- Missing-control test stopped after its timeout without reporting readiness or changing unrelated settings.
- Real Vietmap, Samsung and vehicle behavior remain unverified.

Run the fixture only in an isolated emulator without real `vn.vietmap.live` installed. `tests/drive/build_harness.py` builds explicitly labelled QA APKs; `tests/drive/run_fixture.py` installs a private, synthetic learned profile and checks the fixture's resulting settings. It requires the QA and fixture APKs to be installed first. Do not install the fixture on a personal phone.

For the calibration test, run `adb shell am instrument -w app.quangtv.drivetests/app.quangtv.drivetests.DriveLearningTest` after the seeded test. Its instrumentation targets the fixture, not the assistant: instrumenting the accessibility-service app itself would terminate that service. It uses `FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES`; shell `uiautomator dump` temporarily disconnects ordinary accessibility services and must not be used while teaching. Then run `tests/drive/run_learned_replay.py`. Disconnect the DHU first: AA auto-start interferes with shell UI inspection.

The replay selects application windows rather than same-package warning overlays. Label matching normalizes whitespace/case, ignores nonactionable duplicate headings, and permits changed-ID fallback only for a unique actionable text match. The initial lookup is bounded to 20 seconds with an explicit failure status. Real VML canvas/overlay behavior remains unverified.
