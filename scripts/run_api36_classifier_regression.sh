#!/usr/bin/env bash
set -u

report_dir="app/build/api36-instrumentation"
report_file="$report_dir/four_photo_results.json"
device_report="$report_dir/device_four_photo_results.json"
logcat_file="$report_dir/classifier-logcat.txt"
live_logcat_file="$report_dir/device-live-logcat.txt"
run_mode="${API36_RUN_MODE:-all}"
adb_timeout_seconds="${API36_ADB_TIMEOUT_SECONDS:-15}"
instrumentation_timeout_seconds="${API36_INSTRUMENTATION_TIMEOUT_SECONDS:-1200}"
visual_capture_timeout_seconds="${API36_SCREENSHOT_TIMEOUT_SECONDS:-30}"
case "$run_mode" in
  all|classifier|full_flow|visual_full_resolution) ;;
  *)
    echo "Unsupported API36_RUN_MODE: $run_mode (expected all, classifier, full_flow, or visual_full_resolution)" >&2
    exit 2
    ;;
esac
if ! command -v timeout >/dev/null 2>&1; then
  echo "GNU timeout is required to keep API36 evidence collection bounded" >&2
  exit 2
fi

adb_bounded() {
  timeout --kill-after=2s "${adb_timeout_seconds}s" adb "$@"
}

mkdir -p "$report_dir"
rm -f "$report_file" "$device_report" "$logcat_file"
rm -f "$report_dir/full_flow_diagnostics.zip" "$report_dir/full_flow_runtime_report.json"
rm -f "$report_dir/device-logcat.txt" "$report_dir/app-exit-info.txt" "$report_dir/app-meminfo.txt"
rm -f "$report_dir/collection-errors.txt"
rm -f "$report_dir/emulator-memory-samples.txt" "$report_dir/.stop-memory-monitor"
rm -f "$report_dir/host-memory-samples.txt" "$report_dir/.stop-host-memory-monitor"
rm -f "$report_dir/host-runtime-diagnostics.txt"
rm -f "$report_dir/instrumentation-method-results.txt"
rm -f "$live_logcat_file"
rm -f "$report_dir/visual-full-flow.mp4" "$report_dir/visual-video-encode.log"
rm -f "$report_dir/visual-screenshot-capture-host.log" "$report_dir/visual-screenshot-capture-summary.txt"
rm -f "$report_dir/visual-screenshot-frame-map.tsv"
rm -rf "$report_dir/visual-screenshot-frames"
rm -rf "$report_dir/instrumentation-results"
# Preserve the API36 full-flow viewport that supports the production photo/Orb layout.
if [ "$run_mode" = full_flow ]; then
  display_info_file="$report_dir/emulator-display-info.txt"
  original_display_size="$(adb_bounded shell wm size 2>&1 | tr -d '\r')"
  original_display_density="$(adb_bounded shell wm density 2>&1 | tr -d '\r')"
  original_size_token="$(printf '%s\n' "$original_display_size" | grep -Eo '[0-9]{3,5}x[0-9]{3,5}' | tail -n 1)"
  original_density_token="$(printf '%s\n' "$original_display_density" | grep -Eo '[0-9]{2,4}' | tail -n 1)"
  if [[ ! "$original_size_token" =~ ^([0-9]+)x([0-9]+)$ ]]; then
    printf 'Unable to read the Pixel 6 display dimensions/density:\n%s\n%s\n' \
      "$original_display_size" "$original_display_density" >&2
    exit 1
  fi
  original_width="${BASH_REMATCH[1]}"
  original_height="${BASH_REMATCH[2]}"
  if [[ ! "$original_density_token" =~ ^[0-9]+$ ]]; then
    printf 'Unable to read the Pixel 6 display density:\n%s\n' "$original_display_density" >&2
    exit 1
  fi
  original_density="${original_density_token}"
  display_reduction_divisor=3
  if (( original_width % display_reduction_divisor != 0 ||
    original_height % display_reduction_divisor != 0 ||
    original_density % display_reduction_divisor != 0 )); then
    echo "The Pixel 6 display size and density must be divisible by ${display_reduction_divisor} to preserve logical dp dimensions" >&2
    exit 1
  fi
  target_width=$((original_width / display_reduction_divisor))
  target_height=$((original_height / display_reduction_divisor))
  target_density=$((original_density / display_reduction_divisor))
  if ! adb_bounded shell wm size "${target_width}x${target_height}" >/dev/null 2>&1; then
    echo "Unable to set the one-third-pixel full-flow emulator display size" >&2
    exit 1
  fi
  if ! adb_bounded shell wm density "$target_density" >/dev/null 2>&1; then
    echo "Unable to set the one-third-pixel full-flow emulator display density" >&2
    exit 1
  fi
  {
    printf 'profile=Pixel 6 API36, same logical dp size at one-third pixel dimensions\n'
    printf 'original_wm_size:\n%s\n' "$original_display_size"
    printf 'original_wm_density:\n%s\n' "$original_display_density"
    printf 'target_size=%sx%s\ntarget_density=%s\n' "$target_width" "$target_height" "$target_density"
    printf 'effective_wm_size:\n'
    adb_bounded shell wm size 2>&1 | tr -d '\r'
    printf 'effective_wm_density:\n'
    adb_bounded shell wm density 2>&1 | tr -d '\r'
  } > "$display_info_file"
  if ! grep -Fq "Override size: ${target_width}x${target_height}" "$display_info_file" ||
    ! grep -Fq "Override density: ${target_density}" "$display_info_file"; then
    cat "$display_info_file" >&2
    echo "The full-flow emulator display override did not take effect" >&2
    exit 1
  fi
elif [ "$run_mode" = visual_full_resolution ]; then
  display_info_file="$report_dir/emulator-display-info.txt"
  initial_display_size="$(adb_bounded shell wm size 2>&1 | tr -d '\r')"
  initial_display_density="$(adb_bounded shell wm density 2>&1 | tr -d '\r')"
  if printf '%s\n' "$initial_display_size" | grep -Eq '^Override size: [0-9]'; then
    printf 'Native-resolution visual run found a display size override:\n%s\n' "$initial_display_size" >&2
    exit 1
  fi
  if printf '%s\n' "$initial_display_density" | grep -Eq '^Override density: [0-9]'; then
    printf 'Native-resolution visual run found a display density override:\n%s\n' "$initial_display_density" >&2
    exit 1
  fi
  physical_size="$(printf '%s\n' "$initial_display_size" | sed -nE 's/^Physical size: ([0-9]+x[0-9]+)$/\1/p')"
  physical_density="$(printf '%s\n' "$initial_display_density" | sed -nE 's/^Physical density: ([0-9]+)$/\1/p')"
  if [[ ! "$physical_size" =~ ^[0-9]+x[0-9]+$ ]] || [[ ! "$physical_density" =~ ^[0-9]+$ ]]; then
    printf 'Unable to read the native Pixel 6 physical display configuration:\n%s\n%s\n' \
      "$initial_display_size" "$initial_display_density" >&2
    exit 1
  fi
  {
    printf 'profile=Pixel 6 API36 native AVD resolution and density\n'
    printf 'wm_size_before:\n%s\n' "$initial_display_size"
    printf 'wm_density_before:\n%s\n' "$initial_display_density"
    printf 'physical_size=%s\nphysical_density=%s\n' "$physical_size" "$physical_density"
    printf 'gpu_mode=%s\n' "${API36_GPU_MODE:-swiftshader_indirect}"
    printf 'gles_property='; adb_bounded shell getprop ro.opengles.version 2>/dev/null | tr -d '\r'
    printf 'display_dump:\n'; adb_bounded shell dumpsys display 2>&1 | tr -d '\r'
    printf 'window_dump:\n'; adb_bounded shell dumpsys window displays 2>&1 | tr -d '\r'
    printf 'focused_window:\n'; adb_bounded shell dumpsys window windows 2>&1 | grep -E 'mCurrentFocus|mFocusedApp|mFrame=|mBounds=' | head -n 80 || true
    printf 'surfaceflinger_display:\n'; adb_bounded shell dumpsys SurfaceFlinger --display-id 2>&1 | tr -d '\r'
  } > "$display_info_file"
fi
adb_bounded logcat -c >/dev/null 2>&1 || true

live_logcat_pid=""
visual_capture_pid=""
stop_live_logcat_capture() {
  if [ -n "$live_logcat_pid" ] && kill -0 "$live_logcat_pid" >/dev/null 2>&1; then
    kill -TERM "$live_logcat_pid" >/dev/null 2>&1 || true
    wait "$live_logcat_pid" 2>/dev/null || true
  fi
  live_logcat_pid=""
}
trap stop_live_logcat_capture EXIT
adb logcat -b all -v threadtime > "$live_logcat_file" 2>&1 &
live_logcat_pid=$!

start_visual_screenshot_capture() {
  local stopfile="$report_dir/.stop-visual-screenshot-capture"
  local host_log="$report_dir/visual-screenshot-capture-host.log"
  local frames_dir="$report_dir/visual-screenshot-frames"
  rm -f "$stopfile"
  rm -rf "$frames_dir"
  mkdir -p "$frames_dir"
  : > "$host_log"
  : > "$report_dir/visual-screenshot-frame-map.tsv"
  (
    activity_dump=""
    window_dump=""
    focus_dump=""
    probe=0
    while [ ! -e "$stopfile" ]; do
      activity_dump="$(adb_bounded shell dumpsys activity activities 2>/dev/null | tr -d '\r' | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity' | head -n 8 || true)"
      focus_dump="$activity_dump"
      if printf '%s\n' "$activity_dump" | grep -Eq 'com\.yujian\.fishmasklab/[^[:space:]]*MainActivity'; then
        break
      fi
      if (( probe % 5 == 0 )); then
        window_dump="$(adb_bounded shell dumpsys window windows 2>/dev/null | tr -d '\r' | grep -E 'mCurrentFocus|mFocusedApp' | head -n 8 || true)"
        focus_dump="$activity_dump"$'\n'"$window_dump"
        if printf '%s\n' "$window_dump" | grep -Eq 'com\.yujian\.fishmasklab/[^[:space:]]*MainActivity'; then
          break
        fi
      fi
      if (( probe % 15 == 0 )); then
        printf 'foreground_probe_utc=%s\n%s\n' "$(date -u +%Y-%m-%dT%H:%M:%S.%3NZ)" "$focus_dump" >> "$host_log"
      fi
      probe=$((probe + 1))
      sleep 1
    done
    if [ -e "$stopfile" ]; then
      printf 'capture_not_started=stop_requested_before_MainActivity_foreground\nlast_foreground_probe:\n%s\n' \
        "$focus_dump" >> "$host_log"
      exit 0
    fi
    printf 'capture_started_utc=%s\nforeground_window:\n%s\n' \
      "$(date -u +%Y-%m-%dT%H:%M:%S.%3NZ)" "$focus_dump" >> "$host_log"
    frame_number=1
    while [ ! -e "$stopfile" ]; do
      printf -v frame_name 'frame-%06d.png' "$frame_number"
      frame_path="$frames_dir/$frame_name"
      temporary_frame="$frame_path.partial"
      screencap_status=0
      timeout --signal=TERM --kill-after=2s "${visual_capture_timeout_seconds}s" \
        adb exec-out screencap -p > "$temporary_frame" 2>>"$host_log" || screencap_status=$?
      if [ "$screencap_status" -ne 0 ]; then
        printf 'screencap stopped at frame %s: adb command failed with status %s\n' \
          "$frame_number" "$screencap_status" >> "$host_log"
        adb devices -l >> "$host_log" 2>&1 || true
        rm -f "$temporary_frame"
        break
      fi
      signature="$(head -c 8 "$temporary_frame" | od -An -tx1 | tr -d ' \n')"
      if [ "$signature" != "89504e470d0a1a0a" ]; then
        printf 'screencap stopped at frame %s: invalid PNG signature %s\n' \
          "$frame_number" "$signature" >> "$host_log"
        rm -f "$temporary_frame"
        break
      fi
      mv "$temporary_frame" "$frame_path"
      video_time_sec=$(( (frame_number - 1) * 2 ))
      capture_utc="$(date -u +%Y-%m-%dT%H:%M:%S.%3NZ)"
      printf '%s\t%s\t%s\n' "$video_time_sec" "$capture_utc" "$frame_name" \
        >> "$report_dir/visual-screenshot-frame-map.tsv"
      frame_number=$((frame_number + 1))
      sleep 1
    done
  ) >> "$host_log" 2>&1 &
  visual_capture_pid=$!
}

stop_visual_screenshot_capture() {
  local stopfile="$report_dir/.stop-visual-screenshot-capture"
  touch "$stopfile"
  if [ -n "$visual_capture_pid" ]; then
    local capture_shutdown_wait_seconds=$((visual_capture_timeout_seconds + 5))
    for _ in $(seq 1 "$capture_shutdown_wait_seconds"); do
      if ! kill -0 "$visual_capture_pid" >/dev/null 2>&1; then break; fi
      sleep 1
    done
    if kill -0 "$visual_capture_pid" >/dev/null 2>&1; then
      kill -TERM "$visual_capture_pid" >/dev/null 2>&1 || true
    fi
    wait "$visual_capture_pid" 2>/dev/null || true
    visual_capture_pid=""
  fi
  local absolute_report_dir
  absolute_report_dir="$(cd "$report_dir" && pwd)"
  local frames_dir="$absolute_report_dir/visual-screenshot-frames"
  local frame_count
  frame_count="$(find "$frames_dir" -maxdepth 1 -type f -name 'frame-*.png' -size +0c | wc -l)"
  printf 'captured_frames=%s\n' "$frame_count" > "$report_dir/visual-screenshot-capture-summary.txt"
  if [ "$frame_count" -gt 0 ] && command -v ffmpeg >/dev/null 2>&1; then
    ffmpeg -hide_banner -loglevel warning -framerate 0.5 -start_number 1 \
      -i "$frames_dir/frame-%06d.png" -c:v libx264 -preset veryfast -crf 24 \
      -pix_fmt yuv420p -movflags +faststart "$absolute_report_dir/visual-full-flow.mp4" \
      > "$absolute_report_dir/visual-video-encode.log" 2>&1 || true
  fi
  rm -rf "$frames_dir"
}

validate_captured_file() {
  local path="$1"
  local format="$2"
  case "$format" in
    json)
      python3 - "$path" <<'PY'
import json
import sys

with open(sys.argv[1], encoding="utf-8") as source:
    value = json.load(source)
if not isinstance(value, dict):
    raise SystemExit("captured JSON root is not an object")
PY
      ;;
    zip)
      python3 - "$path" <<'PY'
import sys
import zipfile

with zipfile.ZipFile(sys.argv[1]) as archive:
    broken = archive.testzip()
if broken is not None:
    raise SystemExit(f"captured ZIP has a corrupt entry: {broken}")
PY
      ;;
    png)
      python3 - "$path" <<'PY'
import pathlib
import struct
import sys

header = pathlib.Path(sys.argv[1]).read_bytes()[:24]
if len(header) != 24 or header[:8] != b"\x89PNG\r\n\x1a\n" or header[12:16] != b"IHDR":
    raise SystemExit("captured file is not a valid PNG header")
width, height = struct.unpack(">II", header[16:24])
if width <= 0 or height <= 0:
    raise SystemExit(f"captured PNG has invalid dimensions {width}x{height}")
PY
      ;;
    *)
      return 2
      ;;
  esac
}

capture_app_file() {
  local remote_path="$1"
  local local_path="$2"
  local format="$3"
  local partial_path="${local_path}.partial"
  if adb_bounded exec-out run-as com.yujian.fishmasklab cat "$remote_path" \
    > "$partial_path" 2>&1 && [ -s "$partial_path" ] && validate_captured_file "$partial_path" "$format"; then
    mv "$partial_path" "$local_path"
  else
    {
      printf 'Failed to collect %s (%s)\n' "$remote_path" "$format"
      if [ -s "$partial_path" ]; then head -c 512 "$partial_path"; printf '\n'; fi
    } >> "$report_dir/collection-errors.txt"
    rm -f "$partial_path"
  fi
}

pull_download_file() {
  local remote_path="$1"
  local local_path="$2"
  local format="$3"
  local partial_path="${local_path}.partial"
  if adb_bounded pull "$remote_path" "$partial_path" >/dev/null 2>&1 &&
    [ -s "$partial_path" ] && validate_captured_file "$partial_path" "$format"; then
    mv "$partial_path" "$local_path"
    return 0
  fi
  rm -f "$partial_path"
  return 1
}

pull_f2_inspector_evidence() {
  local remote_name="$1"
  local local_path="$2"
  local format="$3"
  local downloads_path="/sdcard/Download/FishMaskApi36/$remote_name"
  pull_download_file "$downloads_path" "$local_path" "$format"
}

memory_monitor_stopfile="$report_dir/.stop-memory-monitor"
memory_monitor_log="$report_dir/emulator-memory-samples.txt"
(
  while [ ! -e "$memory_monitor_stopfile" ]; do
    printf 'sample_utc=%s\n' "$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
    adb_bounded shell 'grep -E "^(MemTotal|MemAvailable|SwapTotal|SwapFree):" /proc/meminfo; dumpsys meminfo com.yujian.fishmasklab | grep -E "Native Heap|Dalvik Heap|Graphics|EGL mtrack|GL mtrack|TOTAL|No process found"' 2>&1 || true
    printf '\n'
    sleep 5
  done
) > "$memory_monitor_log" 2>&1 &
memory_monitor_pid=$!

host_memory_stopfile="$report_dir/.stop-host-memory-monitor"
host_memory_log="$report_dir/host-memory-samples.txt"
collect_cgroup_memory() {
  local cgroup_path cgroup_dir metric
  cgroup_path="$(awk -F: '$1 == "0" {print $3; exit}' /proc/self/cgroup)"
  cgroup_dir="/sys/fs/cgroup${cgroup_path:-/}"
  printf 'cgroup_path=%s\n' "${cgroup_path:-UNKNOWN}"
  for metric in memory.current memory.peak memory.max memory.events memory.pressure; do
    if [ -r "$cgroup_dir/$metric" ]; then
      printf '%s:\n' "$metric"
      cat "$cgroup_dir/$metric"
    fi
  done
}
(
  while [ ! -e "$host_memory_stopfile" ]; do
    printf 'sample_utc=%s\n' "$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
    awk '/^(MemTotal|MemAvailable|SwapTotal|SwapFree|CommitLimit|Committed_AS):/ {print}' /proc/meminfo
    collect_cgroup_memory
    ps -eo pid,ppid,rss,vsz,pcpu,nlwp,comm --sort=-rss | head -n 12
    printf 'QEMU/ADB process liveness:\n'
    ps -eo pid,ppid,stat,rss,pcpu,etimes,nlwp,comm | awk '$8 ~ /^(qemu-system-x86|emulator|adb)/ {print}'
    printf '\n'
    sleep 10
  done
) > "$host_memory_log" 2>&1 &
host_memory_monitor_pid=$!

collect_runner_host_diagnostics() {
  local crash_file crash_dir
  crash_dir="$report_dir/emulator-crash-diagnostics"
  mkdir -p "$crash_dir"
  shopt -s nullglob
  for crash_file in /tmp/android-runner/emu-crash-*; do
    if [ -f "$crash_file" ]; then
      cp -- "$crash_file" "$crash_dir/"
    fi
  done
  shopt -u nullglob
  if compgen -G "$crash_dir/emu-crash-*" >/dev/null; then
    sha256sum "$crash_dir"/emu-crash-* > "$crash_dir/SHA256SUMS"
  else
    printf '%s\n' "No emulator crash database was present at collection time" > "$crash_dir/collection-status.txt"
  fi
  {
    printf 'captured_utc=%s\n' "$(date -u '+%Y-%m-%dT%H:%M:%SZ')"
    awk '/^(MemTotal|MemAvailable|SwapTotal|SwapFree|CommitLimit|Committed_AS):/ {print}' /proc/meminfo
    printf '\nRunner cgroup memory state:\n'
    collect_cgroup_memory
    printf '\nLargest resident runner processes:\n'
    ps -eo pid,ppid,rss,vsz,pcpu,nlwp,comm --sort=-rss | head -n 20
    printf '\nQEMU/ADB process liveness at collection:\n'
    ps -eo pid,ppid,stat,rss,pcpu,etimes,nlwp,comm | awk '$8 ~ /^(qemu-system-x86|emulator|adb)/ {print}'
    printf '\nEmulator crash database files:\n'
    find "$crash_dir" -maxdepth 1 -type f -printf '%f %s bytes\n' | sort
    printf '\nKernel OOM and emulator events:\n'
    local kernel_log kernel_error
    kernel_log="$(mktemp)"
    kernel_error="$(mktemp)"
    if command -v sudo >/dev/null 2>&1; then
      if sudo -n dmesg -T >"$kernel_log" 2>"$kernel_error"; then
        grep -Ei 'out of memory|oom-kill|killed process|emulator' "$kernel_log" | tail -n 100 || true
      else
        printf 'dmesg_unavailable: '
        head -c 512 "$kernel_error"
        printf '\n'
      fi
    else
      if dmesg -T >"$kernel_log" 2>"$kernel_error"; then
        grep -Ei 'out of memory|oom-kill|killed process|emulator' "$kernel_log" | tail -n 100 || true
      else
        printf 'dmesg_unavailable: '
        head -c 512 "$kernel_error"
        printf '\n'
      fi
    fi
    rm -f "$kernel_log" "$kernel_error"
  } > "$report_dir/host-runtime-diagnostics.txt" 2>&1
}

instrumentation_class="com.yujian.fishmasklab.runtime.FishClassifierFourPhotoInstrumentationTest"
test_status=0
run_instrumentation_method() {
  local method="$1"
  local method_result_dir="$report_dir/instrumentation-results/$method"
  local method_status=0
  local method_timeout_seconds="$instrumentation_timeout_seconds"
  local gradle_heap="2g"
  local gradle_max_workers=2
  if [ "$run_mode" = full_flow ] || [ "$run_mode" = visual_full_resolution ]; then
    gradle_heap="1g"
    gradle_max_workers=1
  fi
  if [ "$run_mode" = visual_full_resolution ] &&
    [ "$method" = "realResultOpensInspectorAndDebugControlsLeaveProductionHandoffUnchanged" ]; then
    method_timeout_seconds="${API36_INSPECTOR_TIMEOUT_SECONDS:-900}"
  fi
  mkdir -p "$method_result_dir"
  echo "Running API36 instrumentation method with ${method_timeout_seconds}s timeout: $method"
  timeout --signal=TERM --kill-after=30s "${method_timeout_seconds}s" \
    ./gradlew --no-daemon -Dorg.gradle.jvmargs="-Xmx${gradle_heap} -Dfile.encoding=UTF-8" --max-workers="$gradle_max_workers" \
    :app:connectedDebugAndroidTest \
    "-Pandroid.testInstrumentationRunnerArguments.class=${instrumentation_class}#${method}"
  method_status=$?
  printf '%s=%s\n' "$method" "$method_status" >> "$report_dir/instrumentation-method-results.txt"
  if [ -d app/build/outputs/androidTest-results/connected/debug ]; then
    mkdir -p "$method_result_dir/xml"
    cp -R app/build/outputs/androidTest-results/connected/debug/. "$method_result_dir/xml/" 2>/dev/null || true
  fi
  if [ -d app/build/reports/androidTests/connected/debug ]; then
    mkdir -p "$method_result_dir/html"
    cp -R app/build/reports/androidTests/connected/debug/. "$method_result_dir/html/" 2>/dev/null || true
  fi
  if [ "$method_status" -ne 0 ] && [ "$test_status" -eq 0 ]; then
    test_status="$method_status"
  fi
}

run_instrumentation_method_preserving_app() {
  local method="$1"
  local method_result_dir="$report_dir/instrumentation-results/$method"
  local method_status=0
  local method_timeout_seconds="${API36_INSPECTOR_TIMEOUT_SECONDS:-900}"
  local runner="com.yujian.fishmasklab.test/androidx.test.runner.AndroidJUnitRunner"
  local runner_log="$method_result_dir/am-instrument.log"
  mkdir -p "$method_result_dir"

  # Keep the target package installed until adb pull has copied its app-owned Inspector output.
  echo "Installing API36 APKs for direct instrumentation: $method"
  ./gradlew --no-daemon -Dorg.gradle.jvmargs="-Xmx1g -Dfile.encoding=UTF-8" --max-workers=1 \
    :app:installDebug :app:installDebugAndroidTest || method_status=$?
  if [ "$method_status" -eq 0 ]; then
    echo "Running API36 instrumentation without Gradle teardown: $method"
    timeout --signal=TERM --kill-after=30s "${method_timeout_seconds}s" \
      adb shell am instrument -w -r -e class "${instrumentation_class}#${method}" "$runner" \
      > "$runner_log" 2>&1 || method_status=$?
    if [ "$method_status" -eq 0 ] && {
      grep -qE 'FAILURES!!!|INSTRUMENTATION_FAILED|shortMsg=' "$runner_log" ||
        ! grep -qE 'OK \([0-9]+ tests?\)' "$runner_log";
    }; then
      method_status=1
    fi
  fi
  if [ "$method_status" -ne 0 ] && [ -f "$runner_log" ]; then
    tail -n 100 "$runner_log"
  fi
  printf '%s=%s\n' "$method" "$method_status" >> "$report_dir/instrumentation-method-results.txt"
  if [ "$method_status" -ne 0 ] && [ "$test_status" -eq 0 ]; then
    test_status="$method_status"
  fi
}

if [ "$run_mode" = all ] || [ "$run_mode" = classifier ]; then
  run_instrumentation_method allFourFrozenPhotosRunRealYoloxAndOfficialTfliteClassifier
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-four-photo-results.json "$device_report" json ||
    capture_app_file files/fish_classifier_regression/four_photo_results.json "$device_report" json
  run_instrumentation_method classifierInferenceStartsFromDetectionReadyBeforeSlimSamPreprocessing
fi
if [ "$run_mode" = visual_full_resolution ]; then
  instrumentation_class="com.yujian.fishmasklab.runtime.FishMaskRecognitionSceneVisualInstrumentationTest"
  start_visual_screenshot_capture
  run_instrumentation_method productionRecognitionSceneRunsAtNativeResolutionAndCapturesReceiptGatedFrames
  stop_visual_screenshot_capture
  instrumentation_class="com.yujian.fishmasklab.runtime.FishMaskF2InspectorInstrumentationTest"
  run_instrumentation_method_preserving_app realResultOpensInspectorAndDebugControlsLeaveProductionHandoffUnchanged
elif [ "$run_mode" != classifier ]; then
  run_instrumentation_method productionMainActivityCompletesRealPhotoFlowAndExportsRuntimeReceipts
fi
stop_live_logcat_capture
touch "$memory_monitor_stopfile"
wait "$memory_monitor_pid" 2>/dev/null || true

if [ "$run_mode" = all ] || [ "$run_mode" = classifier ]; then
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-four-photo-results.json "$device_report" json ||
    capture_app_file files/fish_classifier_regression/four_photo_results.json "$device_report" json
fi
if [ "$run_mode" = visual_full_resolution ]; then
  pull_f2_inspector_evidence f2-inspector-runtime-report.json \
    "$report_dir/f2_inspector_runtime_report.json" json ||
    pull_f2_inspector_evidence f2_inspector_runtime_report.json \
    "$report_dir/f2_inspector_runtime_report.json" json ||
    capture_app_file files/api36_f2_inspector/f2_inspector_runtime_report.json \
      "$report_dir/f2_inspector_runtime_report.json" json || true
  pull_f2_inspector_evidence f2_inspector_baseline_screen.png \
    "$report_dir/f2_inspector_baseline_screen.png" png ||
    pull_download_file /sdcard/Download/FishMaskApi36/f2_inspector_baseline_screen.png \
      "$report_dir/f2_inspector_baseline_screen.png" png ||
    capture_app_file files/api36_f2_inspector/f2_inspector_baseline_screen.png \
      "$report_dir/f2_inspector_baseline_screen.png" png || true
  pull_f2_inspector_evidence f2_inspector_tuned_screen.png \
    "$report_dir/f2_inspector_tuned_screen.png" png ||
    pull_download_file /sdcard/Download/FishMaskApi36/f2_inspector_tuned_screen.png \
      "$report_dir/f2_inspector_tuned_screen.png" png ||
    capture_app_file files/api36_f2_inspector/f2_inspector_tuned_screen.png \
      "$report_dir/f2_inspector_tuned_screen.png" png || true
  pull_f2_inspector_evidence f2-gpu-framebuffer-ablation-report.json \
    "$report_dir/f2_gpu_framebuffer_ablation_report.json" json ||
    pull_download_file /sdcard/Download/FishMaskApi36/f2-gpu-framebuffer-ablation-report.json \
      "$report_dir/f2_gpu_framebuffer_ablation_report.json" json ||
    capture_app_file files/api36_f2_inspector/f2_gpu_framebuffer_ablation_report.json \
      "$report_dir/f2_gpu_framebuffer_ablation_report.json" json || true
  for ablation_image in \
    f2_inspector_scroll_failure.png f2_inspector_wireframe_click_failure.png \
    f2_inspector_wireframe_selected.png \
    f2_ablation_B02_BASELINE.png f2_ablation_B15_ZERO.png f2_ablation_P01_ZERO.png \
    f2_ablation_P01_OFF.png \
    f2_ablation_B13_OFF.png f2_ablation_B14_OFF.png f2_ablation_B17_OFF.png \
    f2_ablation_B12_ON.png f2_ablation_B12_OFF.png \
    f2_ablation_B02_B10_BASELINE.png \
    f2_ablation_B02_OFF.png f2_ablation_B03_OFF.png f2_ablation_B04_OFF.png \
    f2_ablation_B05_OFF.png f2_ablation_B06_OFF.png f2_ablation_B07_OFF.png \
    f2_ablation_B08_OFF.png f2_ablation_B09_OFF.png f2_ablation_B10_OFF.png \
    f2_ablation_ALL_MESH_WIREFRAME.png f2_ablation_SOURCE_MAPPED_CONTROL_POINTS.png \
    f2_ablation_ALL_PASSES_BASELINE.png \
    f2_ablation_01_OFF.png f2_ablation_02_OFF.png f2_ablation_03_OFF.png f2_ablation_04_OFF.png \
    f2_ablation_05_OFF.png f2_ablation_06_OFF.png f2_ablation_07_OFF.png f2_ablation_08_OFF.png \
    f2_ablation_B11_OFF_ALL_PASSES.png f2_ablation_B12_OFF_ALL_PASSES.png \
    f2_ablation_B16_OFF_ALL_PASSES.png; do
    pull_f2_inspector_evidence "$ablation_image" "$report_dir/$ablation_image" png ||
      pull_download_file "/sdcard/Download/FishMaskApi36/$ablation_image" "$report_dir/$ablation_image" png ||
      capture_app_file "files/api36_f2_inspector/$ablation_image" "$report_dir/$ablation_image" png || true
  done
  if ! python3 - "$report_dir/f2_gpu_framebuffer_ablation_report.json" "$report_dir" <<'PY'
import json
import pathlib
import sys

report_path = pathlib.Path(sys.argv[1])
output_dir = pathlib.Path(sys.argv[2])
required = {
    "V06_B15_zero_coverage", "V10_completed_lane_gaps",
    "V07_B13_flow_ablation", "V08_B14_normal_ablation", "V09_B17_color_lut_ablation",
    "V11_droplet_resource_ablation", "V12_independent_mesh_ablation",
    "wireframeEvidence", "controlPointEvidence",
    "passContributionAblations", "eventTextureAblations",
}
if not report_path.is_file():
    raise SystemExit("F2 GPU framebuffer ablation report missing")
report = json.loads(report_path.read_text(encoding="utf-8"))
if report.get("status") != "PASS" or not required.issubset(report):
    raise SystemExit("F2 GPU framebuffer ablation gates are incomplete or failed")
for key in sorted(required):
    if key == "V12_independent_mesh_ablation":
        meshes = report[key] or {}
        expected = {f"B{index:02d}" for index in range(2, 11)}
        if set(meshes) != expected or any((meshes[name] or {}).get("result") != "PASS" for name in expected):
            raise SystemExit("F2 independent mesh framebuffer ablation is incomplete or failed")
        continue
    if key in {"wireframeEvidence", "controlPointEvidence"}:
        if (report[key] or {}).get("result") != "CAPTURED":
            raise SystemExit(f"F2 Inspector evidence missing: {key}")
        continue
    if key == "passContributionAblations":
        passes = report[key] or {}
        expected = {f"P{index:02d}_{name}" for index, name in [
            (1, "TRANSPARENT_WATER_BODY"), (2, "LOCAL_REFRACTION"), (3, "INTERNAL_FLOW"),
            (4, "FRESNEL_HIGHLIGHT"), (5, "EMERALD_FILAMENT"), (6, "GOLD_FILAMENT"),
            (7, "DROPLET_SPARKLE"), (8, "EVENT_LOCAL_BLOOM"),
        ]}
        if set(passes) != expected or any((passes[name] or {}).get("result") != "PASS" for name in expected):
            raise SystemExit("F2 independent P01-P08 framebuffer ablations are incomplete or failed")
        continue
    if key == "eventTextureAblations":
        textures = report[key] or {}
        expected = {"B11", "B12", "B16"}
        if set(textures) != expected or any((textures[name] or {}).get("result") != "PASS" for name in expected):
            raise SystemExit("F2 B11/B12/B16 framebuffer ablations are incomplete or failed")
        continue
    if (report[key] or {}).get("result") != "PASS":
        raise SystemExit(f"F2 GPU framebuffer ablation failed: {key}")
images = [
    "f2_ablation_B02_BASELINE.png", "f2_ablation_B15_ZERO.png", "f2_ablation_P01_ZERO.png",
    "f2_ablation_P01_OFF.png",
    "f2_ablation_B13_OFF.png", "f2_ablation_B14_OFF.png", "f2_ablation_B17_OFF.png",
    "f2_ablation_B12_ON.png", "f2_ablation_B12_OFF.png",
    "f2_ablation_B02_B10_BASELINE.png",
    "f2_ablation_B02_OFF.png", "f2_ablation_B03_OFF.png", "f2_ablation_B04_OFF.png",
    "f2_ablation_B05_OFF.png", "f2_ablation_B06_OFF.png", "f2_ablation_B07_OFF.png",
    "f2_ablation_B08_OFF.png", "f2_ablation_B09_OFF.png", "f2_ablation_B10_OFF.png",
    "f2_ablation_ALL_MESH_WIREFRAME.png", "f2_ablation_SOURCE_MAPPED_CONTROL_POINTS.png",
    "f2_ablation_ALL_PASSES_BASELINE.png",
    "f2_ablation_01_OFF.png", "f2_ablation_02_OFF.png", "f2_ablation_03_OFF.png", "f2_ablation_04_OFF.png",
    "f2_ablation_05_OFF.png", "f2_ablation_06_OFF.png", "f2_ablation_07_OFF.png", "f2_ablation_08_OFF.png",
    "f2_ablation_B11_OFF_ALL_PASSES.png", "f2_ablation_B12_OFF_ALL_PASSES.png",
    "f2_ablation_B16_OFF_ALL_PASSES.png",
]
missing = [name for name in images if not (output_dir / name).is_file()]
if missing:
    raise SystemExit("F2 GPU ablation screenshots missing: " + ", ".join(missing))
print(f"PASS: F2 framebuffer ablation report and all {len(images)} captured frames are present")
PY
  then
    test_status=1
  fi
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-full-flow.zip \
    "$report_dir/full_flow_diagnostics.zip" zip ||
    capture_app_file files/api36_visual_full_resolution/full_flow_diagnostics.zip \
      "$report_dir/full_flow_diagnostics.zip" zip
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-visual-report.json \
    "$report_dir/full_flow_runtime_report.json" json ||
    capture_app_file files/api36_visual_full_resolution/visual_runtime_report.json \
      "$report_dir/full_flow_runtime_report.json" json
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-visual-evidence.zip \
    "$report_dir/visual_evidence.zip" zip ||
    capture_app_file files/api36_visual_full_resolution.zip \
      "$report_dir/visual_evidence.zip" zip
  final_display_size="$(adb_bounded shell wm size 2>&1 | tr -d '\r')"
  final_display_density="$(adb_bounded shell wm density 2>&1 | tr -d '\r')"
  if printf '%s\n%s\n' "$final_display_size" "$final_display_density" | grep -Eqi 'device.*(not found|offline)|no devices/emulators found|connection refused'; then
    printf 'display_verification_status=UNAVAILABLE_DEVICE_DISCONNECTED\nfinal_wm_size_query:\n%s\nfinal_wm_density_query:\n%s\n' \
      "$final_display_size" "$final_display_density" >> "$display_info_file"
    test_status=1
  elif [[ "$final_display_size" != "$initial_display_size" ]] || [[ "$final_display_density" != "$initial_display_density" ]]; then
    printf 'Native-resolution visual run changed the display configuration:\nBEFORE:\n%s\n%s\nAFTER:\n%s\n%s\n' \
      "$initial_display_size" "$initial_display_density" "$final_display_size" "$final_display_density" \
      >> "$display_info_file"
    echo "Visual instrumentation changed the AVD display configuration" >&2
    test_status=1
  fi
  {
    printf 'wm_size_after:\n%s\n' "$final_display_size"
    printf 'wm_density_after:\n%s\n' "$final_display_density"
  } >> "$display_info_file"
elif [ "$run_mode" != classifier ]; then
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-full-flow.zip "$report_dir/full_flow_diagnostics.zip" zip ||
    capture_app_file files/api36_full_flow/full_flow_diagnostics.zip "$report_dir/full_flow_diagnostics.zip" zip
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-runtime-report.json "$report_dir/full_flow_runtime_report.json" json ||
    pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-runtime-flow-report.json \
      "$report_dir/full_flow_runtime_report.json" json ||
    capture_app_file files/api36_full_flow/runtime_run_report.json "$report_dir/full_flow_runtime_report.json" json
  pull_download_file /sdcard/Download/FishMaskApi36/fish-mask-api36-session-regression.json \
    "$report_dir/recognition_session_regression.json" json ||
    capture_app_file files/api36_full_flow/recognition_session_regression.json \
      "$report_dir/recognition_session_regression.json" json
fi
adb_bounded logcat -d -v threadtime \
  > "$report_dir/device-logcat.txt" 2>/dev/null || true
adb_bounded logcat -d -v threadtime -s FishClassifierFourPhoto:I FishClassifierTrace:I FishMaskApi36FullFlow:I \
  > "$logcat_file" 2>/dev/null || true
adb_bounded shell dumpsys activity exit-info com.yujian.fishmasklab \
  > "$report_dir/app-exit-info.txt" 2>&1 || true
adb_bounded shell dumpsys meminfo com.yujian.fishmasklab \
  > "$report_dir/app-meminfo.txt" 2>&1 || true
{
  printf 'api_level='
  adb_bounded shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r'
  printf 'device_model='
  adb_bounded shell getprop ro.product.model 2>/dev/null | tr -d '\r'
  printf 'device_fingerprint='
  adb_bounded shell getprop ro.build.fingerprint 2>/dev/null | tr -d '\r'
} > "$report_dir/emulator-device-info.txt"
touch "$host_memory_stopfile"
wait "$host_memory_monitor_pid" 2>/dev/null || true
collect_runner_host_diagnostics

collector_status=0
if [ "$run_mode" = all ] || [ "$run_mode" = classifier ]; then
python3 - "$report_file" "$device_report" "$logcat_file" "$test_status" <<'PY'
import json
import pathlib
import re
import sys

report_path = pathlib.Path(sys.argv[1])
device_report_path = pathlib.Path(sys.argv[2])
logcat_path = pathlib.Path(sys.argv[3])
test_status = int(sys.argv[4])
model_sha256 = "29c2f2fd1608178f023b8e35edf632c0dd685df4a7ae1c3562220a7352ccce18"
expected = {
    "preset_fish": "4f0bda4d423239352ccc6f453ec7c02349203929e9ffde15cb547c6572bb7933",
    "preset_catfish": "386bb6ac75cade6043c7b2a3cb965d779c7ca96efe703db9d1120a097d8ed763",
    "preset_snakehead": "b24ab3a0841ed437369b5c893d1e08dab7d05fa3ca1f56333367a60ff99d2269",
    "fish_crop": "fb4470a4ec1e330c312adc7c13220b75e80a1891ce612dc424df553ad635cf6a",
}

report = None
if device_report_path.is_file() and device_report_path.stat().st_size:
    try:
        candidate = json.loads(device_report_path.read_text())
        if isinstance(candidate, dict) and isinstance(candidate.get("results"), list):
            report = candidate
            report["collectionSource"] = "instrumentation-app-files"
    except (json.JSONDecodeError, OSError):
        pass

log_lines = logcat_path.read_text(errors="replace").splitlines() if logcat_path.exists() else []
records = {}
timeline = None
for line in log_lines:
    marker = "FISH_CLASSIFIER_FIXTURE_RESULT "
    if marker in line:
        try:
            record = json.loads(line.split(marker, 1)[1])
            fixture_id = record.get("fixtureId")
            if fixture_id:
                records[fixture_id] = record
        except json.JSONDecodeError:
            continue
    timeline_marker = "FISH_CLASSIFIER_PARALLEL_TIMELINE "
    if timeline_marker in line:
        values = dict(re.findall(r"([A-Za-z]+Ns)=(\d+)", line.split(timeline_marker, 1)[1]))
        if values:
            timeline = {key: int(value) for key, value in values.items()}

if report is None or len(report.get("results", [])) != len(expected):
    report = {
        "modelSha256": model_sha256,
        "expectedFixtureCount": len(expected),
        "detectedCount": sum(bool(item.get("detectionBox")) for item in records.values()),
        "classifiedCount": sum(bool(item.get("top1")) for item in records.values()),
        "results": list(records.values()),
        "collectionSource": "instrumentation-logcat",
    }
if timeline is not None:
    report["parallelTimeline"] = timeline
report_path.write_text(json.dumps(report, ensure_ascii=False, indent=2) + "\n")

if test_status != 0:
    print(f"Instrumentation tests failed with exit code {test_status}; evidence collected where available")
    sys.exit(0)

assert report.get("expectedFixtureCount") == len(expected), "expected fixture count mismatch"
assert report.get("detectedCount") == len(expected), "not every photo produced a YOLOX detection"
assert report.get("classifiedCount") == len(expected), "not every YOLOX detection was classified"
assert report.get("modelSha256") == model_sha256, "classifier model SHA256 mismatch"
results = {item["fixtureId"]: item for item in report["results"]}
assert set(results) == set(expected), f"fixture set mismatch: {sorted(results)}"
for fixture_id, fixture_sha256 in expected.items():
    item = results[fixture_id]
    assert item["fixtureSha256"] == fixture_sha256, f"fixture SHA256 mismatch: {fixture_id}"
    assert item["modelSha256"] == model_sha256, f"inferred model SHA256 mismatch: {fixture_id}"
    assert item.get("detectionBox"), f"YOLOX box missing: {fixture_id}"
    assert item.get("top1", {}).get("displayNameZh", "").strip(), f"Chinese top-1 missing: {fixture_id}"

assert timeline is not None, "classifier/SlimSAM parallel timeline missing from instrumentation logcat"
assert timeline["classifierInferenceStartNs"] < timeline["slimSamPreprocessNs"]
assert timeline["callbackNs"] < timeline["slimSamPreprocessNs"]

print(f"PASS: {len(expected)} real Android YOLOX + TFLite fixture reports verified")
PY
collector_status=$?
fi
zip_status=0
if [ "$run_mode" = classifier ]; then
  printf '%s\n' "Production-flow diagnostic ZIP is collected by the separate full-flow emulator job" \
    > "$report_dir/diagnostic-zip-verification.txt"
elif [ -s "$report_dir/full_flow_diagnostics.zip" ] && [ -s "$report_dir/full_flow_runtime_report.json" ]; then
  bash scripts/verify_diagnostic_zip.sh "$report_dir/full_flow_diagnostics.zip" \
    > "$report_dir/diagnostic-zip-verification.txt" 2>&1
  zip_status=$?
  if [ "$zip_status" -eq 0 ]; then
    expected_sha="${GITHUB_SHA:-}"
    python3 scripts/verify_api36_full_flow.py \
      "$report_dir/full_flow_diagnostics.zip" \
      "$report_dir/full_flow_runtime_report.json" \
      "$expected_sha"
    zip_status=$?
  fi
  if [ "$zip_status" -eq 0 ] && { [ "$run_mode" = full_flow ] || [ "$run_mode" = all ]; }; then
    python3 -m unittest scripts.test_verify_api36_session_regression
    python3 scripts/verify_api36_session_regression.py \
      "$report_dir/recognition_session_regression.json" \
      "$report_dir/full_flow_runtime_report.json" \
      "$expected_sha" \
      > "$report_dir/session-regression-verification.txt" 2>&1
    zip_status=$?
    cat "$report_dir/session-regression-verification.txt"
  fi
else
  printf '%s\n' "API36 production-flow diagnostic ZIP or runtime report is missing" \
    > "$report_dir/diagnostic-zip-verification.txt"
  zip_status=1
fi
visual_status=0
if [ "$run_mode" = visual_full_resolution ]; then
  python3 -m unittest scripts.test_verify_api36_visual_evidence
  python3 scripts/verify_api36_visual_evidence.py \
    "$report_dir/visual_evidence.zip" \
    "$report_dir/full_flow_runtime_report.json" \
    "$report_dir/emulator-display-info.txt" \
    "$report_dir/visual-full-flow.mp4" \
    "$report_dir/visual-comparison-contact-sheet.png" \
    "$report_dir/visual-motion-metrics.json" \
    "${GITHUB_SHA:-}"
  visual_status=$?
fi
if [ "$test_status" -ne 0 ]; then
  exit "$test_status"
fi
if [ "$zip_status" -ne 0 ]; then
  exit "$zip_status"
fi
if [ "$visual_status" -ne 0 ]; then
  exit "$visual_status"
fi
exit "$collector_status"
