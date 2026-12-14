# Preview 63 — dismiss Vietmap teaching overlays

The teaching toolbar had no direct dismissal action, and “Dừng mode” cancelled automation without removing its teaching window. Both the compact toolbar and expanded picker now have a “Đóng bảng nổi” action. Stopping mode clears recording state, removes the teaching window and releases optional keep-awake state. The phone stop button invokes cleanup even if the mode switch is already off. Delayed teaching callbacks are scoped to the current generation, so cancelled actions cannot recreate the window or act during a later teaching session.

Validated against the Android 17 synthetic UI harness: close from the compact toolbar, close from the expanded picker, complete and save a learned six-step settings route, and stop mode while a teaching overlay is active. The overlay stayed closed after each dismissal. Integration patch repeatability and Android Java compilation passed. These are assistant lifecycle tests, not tests of real Vietmap or the user's Samsung.

Candidate source: `9229c6b28dfec5dc06565b3857ab449b1848501d`. Candidate run: https://github.com/Quangdevil/QuangTV/actions/runs/49212514413 . Publish to the existing Preview OTA channel only after candidate signature/package checks succeed.
