#!/usr/bin/env bash
set -euo pipefail
repo_root="$(pwd)"
export QUANGTV_EVIDENCE="$repo_root/playback-evidence"
mkdir -p "$repo_root/playback-evidence"
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell getprop > "$repo_root/playback-evidence/emulator-properties.txt"
# Record the selected GPU backend; never silently fall back to the crashing one.
adb shell dumpsys SurfaceFlinger > "$repo_root/playback-evidence/emulator-renderer.txt"
grep -Ei 'Mesa|lavapipe|llvmpipe' "$repo_root/playback-evidence/emulator-renderer.txt"
adb logcat -c
adb logcat -v threadtime > "$repo_root/playback-evidence/browser-logcat.txt" &
log_pid=$!
python3 scripts/drive_background_download_test.py &
background_driver_pid=$!
python3 scripts/drive_background_audio_test.py &
audio_driver_pid=$!
(
  # Avoid screenshot readback while the emulator is initializing a decoder.
  # Capture the actual moving video after its clock advances and rotation settles.
  while ! grep -q 'videoFramesAdvanced=true' "$repo_root/playback-evidence/browser-logcat.txt"; do
    sleep 1
  done
  sleep 2
  adb exec-out screencap -p > "$repo_root/playback-evidence/browser-landscape-playing.png" || true
) &
frame_pid=$!
cleanup() {
  kill "$log_pid" "$frame_pid" "$background_driver_pid" "$audio_driver_pid" 2>/dev/null || true
  python3 - <<'PYCRASH' || true
import glob,pathlib,shutil
out=pathlib.Path(__import__('os').environ['QUANGTV_EVIDENCE'])/'emulator-crashes';out.mkdir(parents=True,exist_ok=True)
for name in glob.glob('/tmp/android-runner/emu-crash-*'):
    p=pathlib.Path(name)
    if p.is_dir(): shutil.copytree(p,out/p.name,dirs_exist_ok=True)
    elif p.is_file(): shutil.copy2(p,out/p.name)
PYCRASH
  free -h > "$repo_root/playback-evidence/runner-memory.txt"
  sudo dmesg | grep -Ei 'out of memory|killed process' > "$repo_root/playback-evidence/runner-oom.txt" || true
}
trap cleanup EXIT
adb install -r upstream/flutter_app/build/app/outputs/flutter-apk/app-debug.apk
adb shell pm grant com.quangduren.quangtv.debug android.permission.POST_NOTIFICATIONS
cd upstream/flutter_app
test_args=()
if [[ -n "${QUANGTV_TEST_NAME:-}" ]]; then test_args+=(--plain-name "$QUANGTV_TEST_NAME"); fi
flutter test integration_test/browser_test.dart -d emulator-5554 "${test_args[@]}" 2>&1 | tee "$repo_root/playback-evidence/browser-test-result.txt"

if [[ -n "${QUANGTV_TEST_NAME:-}" ]]; then
  grep -Eq 'QUANGTV_MAY_HOME_PASS|QUANGTV_NATIVE_MODULES_PASS|QUANGTV_PHONE_BACKGROUND_PASS' "$repo_root/playback-evidence/browser-test-result.txt"
  exit 0
fi
for marker in QUANGTV_APP_PROXY_PASS QUANGTV_PRIVATE_LAYOUT_PASS QUANGTV_BROWSER_PASS QUANGTV_BROWSER_PLAYER_PASS QUANGTV_PROXY_ANDROID_PASS QUANGTV_PROXY_VLC_PASS QUANGTV_BROWSER_UI_PASS QUANGTV_YOUTUBE_MUX_PASS; do
  grep -q -- "$marker" "$repo_root/playback-evidence/browser-test-result.txt"
done
