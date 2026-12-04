#!/usr/bin/env python3
"""Validate runtime evidence exported by the API36 production-flow instrumentation."""

from __future__ import annotations

import hashlib
import json
import pathlib
import sys
import zipfile


IDENTITY_FIELDS = (
    "sessionId",
    "hostInstanceId",
    "contextEpoch",
    "photoGenerationId",
    "taskId",
    "replayToken",
    "layoutRevision",
)
EXPECTED_FIXTURE_SHA256 = "b24ab3a0841ed437369b5c893d1e08dab7d05fa3ca1f56333367a60ff99d2269"


def require(condition: bool, message: str) -> None:
    if not condition:
        raise SystemExit(message)


def assert_identity(expected: dict, actual: dict, label: str) -> None:
    for field in IDENTITY_FIELDS:
        require(field in actual, f"{label}: missing identity field {field}")
        require(str(actual[field]) == str(expected[field]), f"{label}: {field} does not match the active session")


def main() -> None:
    if len(sys.argv) not in (3, 4):
        raise SystemExit("Usage: verify_api36_full_flow.py <diagnostic-zip> <runtime-run-report.json> [expected-git-sha]")
    zip_path = pathlib.Path(sys.argv[1])
    report_path = pathlib.Path(sys.argv[2])
    expected_sha = sys.argv[3] if len(sys.argv) == 4 else ""
    require(zip_path.is_file() and zip_path.stat().st_size > 0, f"Missing runtime ZIP: {zip_path}")
    require(report_path.is_file() and report_path.stat().st_size > 0, f"Missing runtime report: {report_path}")

    report = json.loads(report_path.read_text(encoding="utf-8"))
    require(report.get("status") == "PASS", f"Emulator run report is not PASS: {report.get('status')}")
    require(report.get("executionMode") == "MAIN_ACTIVITY_PRODUCTION_PIPELINE", "Report did not execute MainActivity production pipeline")
    require(report.get("applicationId") == "com.yujian.fishmasklab", "Unexpected application ID")
    require(report.get("androidApi") == 36, f"Expected Android API 36, got {report.get('androidApi')}")
    require(report.get("fixtureId") == "preset_snakehead", "Unexpected full-flow real-photo fixture")
    require(report.get("fixtureSha256") == EXPECTED_FIXTURE_SHA256, "Full-flow fixture SHA256 mismatch")
    require(report.get("receiptStatus") == "FULL_FLOW_CHAIN_CAPTURED", "Emulator did not capture the complete R1–R4 chain")
    require(report.get("diagnosticZipExported") is True, "Diagnostic ZIP was not exported by the emulator")
    require(report.get("diagnosticZipPublishedToDownloads") is True, "Diagnostic ZIP was not persisted for emulator artifact collection")
    require(report.get("diagnosticZipDownloadsPath") == "Download/FishMaskApi36/fish-mask-api36-full-flow.zip", "Unexpected emulator Downloads path")
    if expected_sha:
        require(str(report.get("gitBuildSha", "")).startswith(expected_sha[:12]), "Instrumentation app was not built from this Actions SHA")

    actual_zip_sha = hashlib.sha256(zip_path.read_bytes()).hexdigest()
    require(report.get("diagnosticZipSha256") == actual_zip_sha, "Runtime report ZIP SHA256 does not match the uploaded ZIP")

    with zipfile.ZipFile(zip_path) as archive:
        names = set(archive.namelist())
        required_names = {
            "SHA256SUMS",
            "full_flow_receipts.json",
            "runtime_breadcrumbs.jsonl",
            "gl_runtime_events.jsonl",
            "visual_gate_timeline.jsonl",
            "model_asset_manifest.json",
            "device_info.json",
        }
        require(required_names <= names, f"Runtime ZIP is missing entries: {sorted(required_names - names)}")
        checksums = archive.read("SHA256SUMS").decode("utf-8").splitlines()
        require(bool(checksums), "Runtime ZIP SHA256SUMS is empty")
        for line in checksums:
            digest, separator, name = line.partition("  ")
            require(separator and name in names, f"Malformed SHA256SUMS line: {line}")
            require(hashlib.sha256(archive.read(name)).hexdigest() == digest, f"Runtime ZIP SHA256 mismatch: {name}")
        flow = json.loads(archive.read("full_flow_receipts.json"))
        breadcrumbs = archive.read("runtime_breadcrumbs.jsonl").decode("utf-8")
        gl_events = archive.read("gl_runtime_events.jsonl").decode("utf-8")

    breadcrumb_records = [
        json.loads(line) for line in breadcrumbs.splitlines() if line.strip()
    ]

    require(flow.get("status") == "FULL_FLOW_CHAIN_CAPTURED", f"Runtime receipt chain is incomplete: {flow.get('status')}")
    require(flow.get("currentRuntimeIdentityMatches") is True, "GL runtime and contour gate identities diverged")
    identity = flow.get("identity") or {}
    require(identity.get("sessionId"), "Receipt chain has no session ID")
    require(identity.get("hostInstanceId"), "Receipt chain has no GL host ID")
    require(identity.get("contextEpoch", 0) > 0, "Receipt chain has no valid GLES context epoch")
    require(identity.get("photoGenerationId", 0) > 0, "Receipt chain has no photo generation")
    require(identity.get("taskId", 0) > 0, "Receipt chain has no recognition task ID")
    require(identity.get("layoutRevision", 0) > 0, "Receipt chain has no scene layout revision")
    require(identity.get("contourIdentity") and identity.get("drawIdentity"), "Receipt chain has no contour/draw identity")
    energy = flow.get("orbEnergyAndPerimeter") or {}
    assert_identity(identity, energy.get("identity") or {}, "Orb/perimeter runtime")
    orb = energy.get("orbReadiness") or {}
    require(all(orb.get(field) is True for field in ("baseReady", "volumeUploaded", "volumeDrawn", "compositeReady", "fullOrbReady")), "Real Orb base/volume/composite receipts are incomplete")
    orb_output = energy.get("orbEnergyOutputReceipt") or {}
    require(orb_output.get("vertexCount", 0) > 0 and orb_output.get("drawCalls", 0) > 0 and orb_output.get("glError") == 0, "Orb energy draw receipt is invalid")
    contact = energy.get("photoEnergyContactReceipt") or {}
    require(contact.get("contactEventObserved") is True and contact.get("drawCalls", 0) > 0 and contact.get("glError") == 0, "Photo contact receipt is invalid")
    require(contact.get("frameId", 0) > 0, "Photo contact receipt has no frame ID")
    require(contact.get("photoDrawFrameId") == contact.get("frameId"), "Photo contact did not share its actual photo draw frame")
    require(contact.get("perimeterDrawFrameId") == contact.get("frameId"), "Photo contact did not share its actual perimeter draw frame")
    require(contact.get("perimeterContactHighlightCount", 0) > 0 and contact.get("perimeterContactDrawCalls", 0) > 0,
            "Photo contact has no submitted contact highlight draw")
    refraction = contact.get("refractionSnapshot") or {}
    assert_identity(identity, refraction.get("identity") or {}, "Photo refraction snapshot")
    require(refraction.get("frameId") == contact.get("frameId"), "Photo refraction snapshot is not from the contact frame")
    require(refraction.get("sourcePhotoDrawFrameId") == contact.get("photoDrawFrameId"), "Photo refraction snapshot did not use this frame's photo draw")
    require(refraction.get("sourceFramebufferId") == 0, "Photo refraction snapshot used an unexpected source framebuffer")
    require(refraction.get("textureId", 0) > 0 and refraction.get("framebufferId", 0) > 0,
            "Photo refraction snapshot has invalid GL resource IDs")
    require(refraction.get("widthPx", 0) > 0 and refraction.get("heightPx", 0) > 0,
            "Photo refraction snapshot has invalid dimensions")
    require(refraction.get("framebufferComplete") is True and refraction.get("textureValid") is True and
            refraction.get("framebufferValid") is True and refraction.get("glError") == 0,
            "Photo refraction snapshot did not complete in the current GL context")
    perimeter = energy.get("perimeterFlowSequenceReceipt") or {}
    require(perimeter.get("frameCount", 0) >= 24 and perimeter.get("durationNs", 0) >= 250_000_000, "L1–L4 perimeter sequence is incomplete")
    require(set(perimeter.get("activeLayerIds", ())) >= {"L1", "L2", "L3", "L4"}, "Perimeter receipt is missing a real layer")

    branch = flow.get("fishBranch") or {}
    assert_identity(identity, branch, "Fish energy branch")
    require(branch.get("status") == "REAL_BRANCH_ARRIVED", "Fish branch gate did not preserve the accepted current arrival")
    require(branch.get("fishBranchArrivalIdentity") == identity.get("contourIdentity"), "Fish branch arrived at a stale contour")
    branch_draw = branch.get("drawReceipt") or {}
    assert_identity(identity, branch_draw, "Fish energy draw")
    require(branch_draw.get("contourIdentity") == identity.get("contourIdentity"), "Fish branch draw receipt has a stale contour identity")
    require(branch_draw.get("frameId", 0) > 0, "Fish branch draw receipt has no real GL frame ID")
    branch_sequence = branch.get("perimeterFlowSequenceReceipt") or {}
    assert_identity(identity, branch_sequence.get("identity") or {}, "Branch perimeter sequence")
    assert_identity(identity, branch_sequence.get("identity") or {}, "Branch perimeter sequence")
    require(branch_sequence.get("frameCount", 0) >= 24 and branch_sequence.get("durationNs", 0) >= 250_000_000,
            "Fish branch started without a completed continuous perimeter receipt")
    require(set(branch_sequence.get("activeLayerIds", ())) >= {"L1", "L2", "L3", "L4"},
            "Fish branch was not gated by complete L1-L4 perimeter activation")
    branch_layers = branch_draw.get("layerDrawCalls") or {}
    required_branch_layers = {"water_trace", "gold_filament", "path_droplets", "arrival_spark"}
    require(set(branch_layers) >= required_branch_layers and all(branch_layers[layer] > 0 for layer in required_branch_layers),
            "Fish branch v2 water/gold/droplet GL draw receipt is incomplete")
    require(branch_draw.get("receiptSchemaVersion") == 2, "Fish branch receipt schema is not v2")
    require(branch_draw.get("motionPhase") == "ARRIVAL" and branch_draw.get("renderProgress", 0) >= 0.999,
            "Fish branch receipt is not a full-progress arrival frame")
    require(branch_draw.get("dropletDrawCount", 0) > 0, "Fish branch arrival receipt contains no real droplet draw")
    require(branch_draw.get("arrivalSparkDrawn") is True and branch_draw.get("tessellationSegments", 0) > 0,
            "Fish branch arrival spark or adaptive tessellation receipt is missing")
    require(branch_draw.get("arrivedAtRealAnchor") is True and branch_draw.get("drawCalls", 0) > 0 and branch_draw.get("glError") == 0, "Fish energy did not draw and arrive at the real contour anchor")
    require(branch_draw.get("anchorErrorPx", float("inf")) <= 1.0, "Fish energy endpoint missed the real contour anchor")

    contour = flow.get("contourGeometry") or {}
    assert_identity(identity, contour.get("identity") or {}, "Mask-derived contour")
    require(contour.get("traceClosed") is True and contour.get("terminationReason") == "RETURNED_TO_START", "Contour is not a real closed Mask-derived trace")
    require(contour.get("rawPointCount", 0) >= 20 and contour.get("bezierSegmentCount", 0) > 0, "Real contour geometry is incomplete")
    contour_draw = flow.get("contourDraw") or {}
    contour_stability = flow.get("contourStability") or {}
    for label, receipt in (("Contour draw", contour_draw), ("Contour stability", contour_stability)):
        assert_identity(identity, receipt, label)
        require(receipt.get("accepted") is True, f"{label} receipt was rejected")
    require(contour_stability.get("durationNs", 0) >= 1_000_000_000 and contour_stability.get("frameCount", 0) >= 8, "Contour was not stable for 1000ms")

    species = flow.get("speciesReveal") or {}
    assert_identity(identity, species.get("identity") or {}, "Chinese species reveal")
    require(species.get("accepted") is True and species.get("classifierStatus") in ("SUCCESS", "CONFIRM"), "Classifier did not produce a real reveal")
    require(species.get("speciesKey") and any("\u4e00" <= ch <= "\u9fff" for ch in species.get("displayNameZh", "")), "Chinese species name is missing")
    species_presentation = flow.get("speciesRevealPresentation") or {}
    assert_identity(identity, species_presentation.get("identity") or {}, "Chinese species Text draw")
    require(species_presentation.get("accepted") is True, "Chinese species Text was not drawn inside the status region")
    require(species_presentation.get("displayText") == species.get("displayNameZh"), "Drawn species Text does not match the real classifier result")
    require(species_presentation.get("timestampNs", 0) >= species.get("timestampNs", 0), "Species Text draw preceded its reveal receipt")
    species_text_frame_commit_ns = species_presentation.get("frameCommitTimestampNs", 0)
    require(species_text_frame_commit_ns > species_presentation.get("timestampNs", 0),
            "Species Text was not tied to a committed hardware frame")
    require(species_presentation.get("visibleSinceTimestampNs") == species_text_frame_commit_ns,
            "Species Text visible-start receipt does not match its committed frame")
    text_bounds = species_presentation.get("textBoundsPx") or []
    status_bounds = species_presentation.get("statusRectPx") or []
    require(len(text_bounds) == 4 and len(status_bounds) == 4 and
            text_bounds[0] >= status_bounds[0] - 1 and text_bounds[1] >= status_bounds[1] - 1 and
            text_bounds[2] <= status_bounds[2] + 1 and text_bounds[3] <= status_bounds[3] + 1,
            "Species Text draw bounds do not fit the status region")
    handoff = flow.get("resultHandoff") or {}
    assert_identity(identity, handoff, "Result handoff")
    require(handoff.get("accepted") is True, "Result handoff receipt is invalid")
    require(handoff.get("frameTimestampNs", 0) - max(species.get("timestampNs", 0), species_text_frame_commit_ns) >= 1_250_000_000,
            "Committed Chinese species Text frame was not visibly held for the frozen 1.25 s pre-handoff window")
    result_actions = flow.get("resultActionsPresentation") or {}
    assert_identity(identity, result_actions.get("identity") or {}, "Result Actions presentation")
    require(result_actions.get("accepted") is True, "Result Actions did not produce an accepted frame-commit receipt")
    result_actions_draw_ns = result_actions.get("drawTimestampNs", 0)
    result_actions_commit_ns = result_actions.get("frameCommitTimestampNs", 0)
    action_bounds = result_actions.get("boundsPx") or []
    require(result_actions_draw_ns >= handoff.get("frameTimestampNs", 0) and
            result_actions_commit_ns > result_actions_draw_ns,
            "Result Actions were not drawn and committed after the Result Handoff")
    require(len(action_bounds) == 4 and action_bounds[2] > action_bounds[0] and action_bounds[3] > action_bounds[1],
            "Result Actions frame receipt has empty bounds")
    require("FISH_SPECIES_REVEAL" in breadcrumbs and "FISH_SPECIES_NAME_DRAWN" in breadcrumbs and
            "RESULT_HANDOFF_PRESENTED" in breadcrumbs and "RESULT_ACTIONS_FRAME_COMMITTED" in breadcrumbs,
            "Reveal, visible Text draw, handoff or committed Result Actions breadcrumb is missing")
    require("OrbCoreVolume" in gl_events and "FishEnergyBranch" in gl_events, "Runtime GL event evidence is missing")
    scene_base = next((
        event for event in breadcrumb_records
        if event.get("event") == "RECOGNITION_SCENE_BASE_DRAW_RECEIPT"
        and event.get("status") == "SUCCESS"
        and all(str(event.get(field)) == str(identity[field]) for field in IDENTITY_FIELDS)
    ), None)
    require(scene_base is not None, "Full-scene Background + real Orb draw receipt is missing for this session")
    scene_metrics = scene_base.get("metrics") or {}
    require(scene_metrics.get("backgroundDrawCalls", 0) > 0, "Full-scene background did not submit a draw")
    require(scene_metrics.get("orbVolumeDrawCalls", 0) > 0, "Full-scene Orb volume did not draw")
    require(scene_metrics.get("orbCompositeDrawCalls", 0) > 0, "Full-scene Orb composite did not draw")
    actual_photo = next((
        event for event in breadcrumb_records
        if event.get("event") == "PHOTO_ACTUAL_DRAW_RECEIPT"
        and event.get("status") == "SUCCESS"
        and all(str(event.get(field)) == str(identity[field]) for field in IDENTITY_FIELDS)
    ), None)
    require(actual_photo is not None, "Actual production photo draw receipt is missing for this session")
    photo_metrics = actual_photo.get("metrics") or {}
    require(photo_metrics.get("textureId", 0) != 0 and photo_metrics.get("drawCalls", 0) > 0,
            "Photo draw receipt does not point to a real uploaded texture and draw")
    require(photo_metrics.get("sourceWidthPx", 0) > 0 and photo_metrics.get("sourceHeightPx", 0) > 0,
            "Photo draw receipt is missing source dimensions")
    print(f"PASS: API36 production flow, single-session R1–R4 receipts, and diagnostic ZIP {actual_zip_sha}")


if __name__ == "__main__":
    main()
