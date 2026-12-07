#!/usr/bin/env python3
"""Package the F2 R1 evidence set with a verifiable checksum manifest.

The archive never infers or upgrades a gate status. Every runtime artifact that
this sandbox could not produce (API36 KF01-KF06 screenshots, performance
counters, instrumentation XML) is written as an explicit NOT_CAPTURED record so
the missing evidence stays visible instead of being silently omitted.
"""

from __future__ import annotations

import argparse
import datetime as dt
import hashlib
import json
import pathlib
import shutil
import zipfile


R1_DIR = pathlib.Path(__file__).resolve().parents[1]
F2_DIR = R1_DIR.parent
ROOT = F2_DIR.parents[2]
JUNIT_DIR = ROOT / "app/build/test-results/testDebugUnitTest"
DELIVERY_DIR = ROOT / "app/build/f2-delivery"


def sha256_file(path: pathlib.Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(1 << 20), b""):
            digest.update(chunk)
    return digest.hexdigest()


def collect_junit(junit_dir: pathlib.Path) -> dict:
    import xml.etree.ElementTree as ET

    reports = sorted(junit_dir.glob("TEST-*.xml"))
    totals = {"tests": 0, "failures": 0, "errors": 0, "skipped": 0, "timeSec": 0.0}
    suites = []
    for report in reports:
        root = ET.parse(report).getroot()
        tests = int(root.attrib.get("tests", 0))
        failures = int(root.attrib.get("failures", 0))
        errors = int(root.attrib.get("errors", 0))
        skipped = int(root.attrib.get("skipped", 0))
        time_sec = float(root.attrib.get("time", 0.0))
        totals["tests"] += tests
        totals["failures"] += failures
        totals["errors"] += errors
        totals["skipped"] += skipped
        totals["timeSec"] += time_sec
        suites.append(
            {
                "name": root.attrib.get("name", report.stem),
                "tests": tests,
                "failures": failures,
                "errors": errors,
                "skipped": skipped,
                "timeSec": round(time_sec, 3),
                "report": report.name,
            }
        )
    totals["passed"] = totals["tests"] - totals["failures"] - totals["errors"] - totals["skipped"]
    totals["reportCount"] = len(reports)
    totals["timeSec"] = round(totals["timeSec"], 3)
    totals["suites"] = suites
    return totals


def collect_gates() -> dict:
    return json.loads((R1_DIR / "F2_R1_GATE_RESULTS.json").read_text(encoding="utf-8"))


def assemble(staging: pathlib.Path, source_sha: str) -> dict:
    (staging / "reports").mkdir(parents=True, exist_ok=True)
    (staging / "apk").mkdir(parents=True, exist_ok=True)
    (staging / "tests").mkdir(parents=True, exist_ok=True)

    for name in (
        "R1_BASELINE_LOCK.json",
        "R1_ROOT_CAUSE_REPORT.md",
        "R1_IMPLEMENTATION_REPORT.md",
        "R1_SOURCE_TO_GPU_MAPPING.json",
        "F2_R1_GATE_RESULTS.json",
    ):
        shutil.copy2(R1_DIR / name, staging / "reports" / name)

    for name in (
        "F2_MESH_GEOMETRY_CONTRACT.json",
        "F2_MESH_GAP_DIAGNOSTICS_V2.4.json",
        "F2_SHADER_MATERIAL_CONTRACT.json",
        "F2_LAYER_COMPOSITE_CONTRACT.json",
        "F2_RESOURCE_RUNTIME_BINDINGS.json",
        "F2_CROSS_SECTION_CALIBRATION_V2.2.json",
    ):
        shutil.copy2(F2_DIR / name, staging / "reports" / name)

    apk_manifest = DELIVERY_DIR / "F2_R1_APK_MANIFEST.json"
    apk_path = DELIVERY_DIR / "Fish-Mask-Demo-F2-R1-arm64-v8a-debug.apk"
    shutil.copy2(apk_manifest, staging / "apk" / apk_manifest.name)
    manifest = json.loads(apk_manifest.read_text(encoding="utf-8"))

    junit = collect_junit(JUNIT_DIR)
    (staging / "tests" / "junit-summary.json").write_text(
        json.dumps(junit, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    test_dir = staging / "tests" / "junit-xml"
    test_dir.mkdir(parents=True, exist_ok=True)
    for report in sorted(JUNIT_DIR.glob("TEST-*.xml")):
        shutil.copy2(report, test_dir / report.name)

    not_captured = {
        "schemaVersion": "fish-mask-f2-r1-not-captured-v1.0",
        "sourceCommitSha": source_sha,
        "reason": "This sandbox has no /dev/kvm, no Android SDK emulator package, and no GLES3 surface; the production GLES renderer cannot present a frame here.",
        "items": [
            {
                "id": "KF01-KF06 native screenshots",
                "status": "NOT_CAPTURED",
                "gate": "R1-G10",
                "detail": "No native-resolution production capture exists. No static image, SVG render or simulation was substituted.",
            },
            {
                "id": "A/B per-ROI reference difference",
                "status": "NOT_CAPTURED",
                "gate": "R1-G07",
                "detail": "Requires the same native capture as KF01-KF06.",
            },
            {
                "id": "Frame interval / GPU and CPU frame time / draw calls / VRAM",
                "status": "NOT_CAPTURED",
                "gate": "R1-G12",
                "detail": "Requires a device or KVM emulator GPU timing source.",
            },
            {
                "id": "api36-classifier-regression",
                "status": "NOT_CAPTURED",
                "gate": "R1-G11",
                "detail": "Hosted Actions job only; not executed in this sandbox.",
            },
            {
                "id": "api36-production-full-flow",
                "status": "NOT_CAPTURED",
                "gate": "R1-G11",
                "detail": "Hosted Actions job only; not executed in this sandbox.",
            },
            {
                "id": "api36-full-resolution-visual-regression",
                "status": "NOT_CAPTURED",
                "gate": "R1-G10",
                "detail": "Hosted Actions job only; not executed in this sandbox.",
            },
            {
                "id": "remote push / Exact-HEAD Actions run",
                "status": "BLOCKED",
                "gate": "N/A",
                "detail": "gh CLI is not authenticated; the candidate commit exists only in the local worktree.",
            },
            {
                "id": "USER_DEVICE_QA",
                "status": "USER_DEVICE_QA_PENDING",
                "gate": "R1-G15",
                "detail": "HUAWEI CMS-AL20 / Android 16 acceptance is performed by the user.",
            },
        ],
    }
    (staging / "tests" / "NOT_CAPTURED.json").write_text(
        json.dumps(not_captured, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )

    gates = collect_gates()
    status_counts: dict[str, int] = {}
    for gate in gates["gates"]:
        status_counts[gate["status"]] = status_counts.get(gate["status"], 0) + 1

    summary = {
        "schemaVersion": "fish-mask-f2-r1-evidence-manifest-v1.0",
        "taskId": gates["taskId"],
        "sourceCommitSha": source_sha,
        "finalStatus": gates["finalStatus"],
        "generatedAtUtc": dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat(),
        "gateStatusCounts": status_counts,
        "junit": {key: junit[key] for key in ("tests", "passed", "failures", "errors", "skipped", "reportCount")},
        "apk": {
            "fileName": apk_path.name,
            "sizeBytes": manifest.get("apkSizeBytes"),
            "sha256": manifest.get("apkSha256"),
            "supportedAbis": manifest.get("supportedAbis"),
            "signatureStatus": manifest.get("signatureStatus"),
            "zipIntegrityStatus": manifest.get("zipIntegrityStatus"),
            "embeddedSourceIdentityStatus": manifest.get("embeddedSourceIdentityStatus"),
            "md5": hashlib.md5(apk_path.read_bytes()).hexdigest() if apk_path.is_file() else None,
        },
        "visualGate": "FAIL_NOT_VERIFIED",
        "userDeviceQa": "USER_DEVICE_QA_PENDING",
    }
    (staging / "EVIDENCE_MANIFEST.json").write_text(
        json.dumps(summary, ensure_ascii=False, indent=2) + "\n", encoding="utf-8"
    )
    return summary


def write_checksums(staging: pathlib.Path) -> int:
    files = sorted(p for p in staging.rglob("*") if p.is_file() and p.name != "SHA256SUMS")
    lines = [f"{sha256_file(path)}  {path.relative_to(staging).as_posix()}" for path in files]
    (staging / "SHA256SUMS").write_text("\n".join(lines) + "\n", encoding="utf-8")
    return len(lines)


def verify_archive(zip_path: pathlib.Path) -> int:
    with zipfile.ZipFile(zip_path) as archive:
        bad = archive.testzip()
        if bad is not None:
            raise SystemExit(f"Evidence ZIP is corrupt at {bad}")
        checksums = archive.read("SHA256SUMS").decode().splitlines()
        for line in checksums:
            expected, name = line.split("  ", 1)
            digest = hashlib.sha256(archive.read(name)).hexdigest()
            if digest != expected:
                raise SystemExit(f"SHA256 mismatch inside archive: {name}")
    return len(checksums)


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--source-sha", required=True)
    parser.add_argument("--output", type=pathlib.Path, default=R1_DIR / "F2_R1_FINAL_EVIDENCE.zip")
    args = parser.parse_args()

    staging = ROOT / "app/build/f2-r1-evidence"
    if staging.exists():
        shutil.rmtree(staging)
    staging.mkdir(parents=True)

    summary = assemble(staging, args.source_sha)
    count = write_checksums(staging)

    if args.output.exists():
        args.output.unlink()
    with zipfile.ZipFile(args.output, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in sorted(staging.rglob("*")):
            if path.is_file():
                archive.write(path, path.relative_to(staging).as_posix())

    verified = verify_archive(args.output)
    zip_sha = sha256_file(args.output)
    (args.output.parent / "SHA256SUMS").write_text(
        f"{zip_sha}  {args.output.name}\n", encoding="utf-8"
    )
    print(
        json.dumps(
            {
                "output": str(args.output),
                "sizeBytes": args.output.stat().st_size,
                "sha256": zip_sha,
                "files": count,
                "verifiedFiles": verified,
                "gateStatusCounts": summary["gateStatusCounts"],
                "junit": summary["junit"],
            },
            ensure_ascii=False,
            indent=2,
        )
    )


if __name__ == "__main__":
    main()
