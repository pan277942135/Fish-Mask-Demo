#!/usr/bin/env python3
"""Validate hosted production photo replacement, replay, and cancellation evidence."""

from __future__ import annotations

import json
import pathlib
import sys


IDENTITY_FIELDS = (
    "sessionId",
    "hostInstanceId",
    "contextEpoch",
    "photoGenerationId",
    "taskId",
    "replayToken",
    "layoutRevision",
)
EXPECTED_FIXTURES = ("preset_snakehead", "preset_catfish", "fish_crop")


def require(condition: bool, message: str) -> None:
    if not condition:
        raise ValueError(message)


def validate(report: dict, runtime_report: dict, expected_sha: str = "") -> None:
    require(report.get("status") == "PASS", "Interaction regression report is not PASS")
    require(runtime_report.get("status") == "PASS", "Production runtime report is not PASS")
    require(runtime_report.get("executionMode") == "MAIN_ACTIVITY_PRODUCTION_PIPELINE",
            "Interaction regression was not run through MainActivity")
    require(runtime_report.get("interactionRegression") == report,
            "Runtime report does not contain the same interaction regression record")
    if expected_sha:
        require(str(runtime_report.get("gitBuildSha", "")).startswith(expected_sha[:12]),
                "Instrumentation APK was not built from this Actions SHA")

    sessions = report.get("sessions")
    require(isinstance(sessions, list) and len(sessions) == 3,
            "Expected three successful real-photo recognition sessions")
    require(report.get("fullPhotoRecognitionSessionCount") == 3,
            "Reported real-photo recognition session count is not three")
    require(tuple(session.get("fixtureId") for session in sessions) == EXPECTED_FIXTURES,
            "The expected original and replacement photo fixtures were not run in order")

    photo_generations = set()
    task_ids = set()
    session_ids = set()
    for session in sessions:
        require(session.get("pipelineState") == "RESULT", "A photo session did not reach RESULT")
        require(session.get("classifierStatus") in ("SUCCESS", "CONFIRM"),
                "A photo session has no successful real classifier result")
        require(any("\u4e00" <= char <= "\u9fff" for char in session.get("displayNameZh", "")),
                "A photo session did not reveal a Chinese species name")
        require(session.get("resultHandoffPresented") is True,
                "A photo session did not present Result Handoff")
        identity = session.get("identity") or {}
        require(all(identity.get(field) not in (None, "", 0) for field in IDENTITY_FIELDS),
                "A photo session has an incomplete runtime identity")
        photo_generations.add(identity["photoGenerationId"])
        task_ids.add(identity["taskId"])
        session_ids.add(identity["sessionId"])
    require(len(photo_generations) == 3 and len(task_ids) == 3 and len(session_ids) == 3,
            "Photo replacements reused a stale photo, task, or performance session identity")

    replay = report.get("replay") or {}
    require(replay.get("status") == "PASS", "Replay was not accepted")
    first_identity = sessions[0]["identity"]
    require(replay.get("samePhotoGeneration") is True and replay.get("sameTask") is True and
            replay.get("sameRecognitionSession") is True,
            "Replay did not keep the original photo/task/session")
    require(replay.get("fromReplayToken") == first_identity["replayToken"] and
            replay.get("toReplayToken", 0) > replay.get("fromReplayToken", 0),
            "Replay did not advance its identity token")
    require(replay.get("resultHandoffPresented") is True, "Replay did not return to Result Handoff")

    cancellation = report.get("cancellation") or {}
    require(cancellation.get("status") == "PASS", "Cancellation regression did not pass")
    require(cancellation.get("startedFromPipelineState") == "PLAYING",
            "Cancellation was not issued during replay")
    require(cancellation.get("pipelineStateAfterCancel") == "EMPTY" and
            cancellation.get("displayBitmapCleared") is True and
            cancellation.get("staleReceiptsCleared") is True,
            "Cancellation did not clear the active photo and stale visual receipts")


def main() -> None:
    if len(sys.argv) not in (3, 4):
        raise SystemExit(
            "Usage: verify_api36_session_regression.py <interaction-report.json> "
            "<runtime-report.json> [expected-git-sha]"
        )
    report = json.loads(pathlib.Path(sys.argv[1]).read_text(encoding="utf-8"))
    runtime_report = json.loads(pathlib.Path(sys.argv[2]).read_text(encoding="utf-8"))
    validate(report, runtime_report, sys.argv[3] if len(sys.argv) == 4 else "")
    print("PASS: three real-photo recognition sessions, replay identity, and cancel reset")


if __name__ == "__main__":
    try:
        main()
    except ValueError as error:
        raise SystemExit(str(error)) from error
