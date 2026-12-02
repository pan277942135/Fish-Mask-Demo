#!/usr/bin/env bash
set -u

report_dir="app/build/api36-instrumentation"
report_file="$report_dir/four_photo_results.json"
device_report="$report_dir/device_four_photo_results.json"
logcat_file="$report_dir/classifier-logcat.txt"
mkdir -p "$report_dir"
rm -f "$report_file" "$device_report" "$logcat_file"
rm -f "$report_dir/full_flow_diagnostics.zip" "$report_dir/full_flow_runtime_report.json"
rm -f "$report_dir/device-logcat.txt" "$report_dir/app-exit-info.txt" "$report_dir/app-meminfo.txt"
rm -f "$report_dir/collection-errors.txt"
adb logcat -c >/dev/null 2>&1 || true

capture_app_file() {
  local remote_path="$1"
  local local_path="$2"
  local partial_path="${local_path}.partial"
  if adb exec-out run-as com.yujian.fishmasklab cat "$remote_path" \
    > "$partial_path" 2>> "$report_dir/collection-errors.txt" && [ -s "$partial_path" ]; then
    mv "$partial_path" "$local_path"
  else
    rm -f "$partial_path"
  fi
}

./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.yujian.fishmasklab.runtime.FishClassifierFourPhotoInstrumentationTest
test_status=$?

capture_app_file files/fish_classifier_regression/four_photo_results.json "$device_report"
capture_app_file files/api36_full_flow/full_flow_diagnostics.zip "$report_dir/full_flow_diagnostics.zip"
capture_app_file files/api36_full_flow/runtime_run_report.json "$report_dir/full_flow_runtime_report.json"
adb logcat -d -v threadtime \
  > "$report_dir/device-logcat.txt" 2>/dev/null || true
adb logcat -d -v threadtime -s FishClassifierFourPhoto:I FishClassifierTrace:I FishMaskApi36FullFlow:I \
  > "$logcat_file" 2>/dev/null || true
adb shell dumpsys activity exit-info com.yujian.fishmasklab \
  > "$report_dir/app-exit-info.txt" 2>&1 || true
adb shell dumpsys meminfo com.yujian.fishmasklab \
  > "$report_dir/app-meminfo.txt" 2>&1 || true
{
  printf 'api_level='
  adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r'
  printf 'device_model='
  adb shell getprop ro.product.model 2>/dev/null | tr -d '\r'
  printf 'device_fingerprint='
  adb shell getprop ro.build.fingerprint 2>/dev/null | tr -d '\r'
} > "$report_dir/emulator-device-info.txt"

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
zip_status=0
if [ -s "$report_dir/full_flow_diagnostics.zip" ] && [ -s "$report_dir/full_flow_runtime_report.json" ]; then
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
else
  printf '%s\n' "API36 production-flow diagnostic ZIP or runtime report is missing" \
    > "$report_dir/diagnostic-zip-verification.txt"
  zip_status=1
fi
if [ "$test_status" -ne 0 ]; then
  exit "$test_status"
fi
if [ "$zip_status" -ne 0 ]; then
  exit "$zip_status"
fi
exit "$collector_status"
