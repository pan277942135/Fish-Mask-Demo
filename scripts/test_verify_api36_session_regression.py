"""Unit tests for API36 production interaction evidence validation."""

from __future__ import annotations

import unittest

from scripts.verify_api36_session_regression import validate


def make_report() -> tuple[dict, dict]:
    sessions = []
    for index, fixture in enumerate(("preset_snakehead", "preset_catfish", "fish_crop"), start=1):
        sessions.append({
            "label": "photo_session_" + str(index),
            "fixtureId": fixture,
            "pipelineState": "RESULT",
            "classifierStatus": "SUCCESS",
            "speciesKey": "species_" + str(index),
            "displayNameZh": "鱼种",
            "resultHandoffPresented": True,
            "identity": {
                "sessionId": "session_" + str(index),
                "hostInstanceId": "host",
                "contextEpoch": 1,
                "photoGenerationId": index,
                "taskId": index,
                "replayToken": index,
                "layoutRevision": 1,
            },
        })
    report = {
        "status": "PASS",
        "fullPhotoRecognitionSessionCount": 3,
        "sessions": sessions,
        "replay": {
            "status": "PASS",
            "fromReplayToken": 1,
            "toReplayToken": 2,
            "samePhotoGeneration": True,
            "sameTask": True,
            "sameRecognitionSession": True,
            "resultHandoffPresented": True,
        },
        "cancellation": {
            "status": "PASS",
            "startedFromPipelineState": "PLAYING",
            "pipelineStateAfterCancel": "EMPTY",
            "displayBitmapCleared": True,
            "staleReceiptsCleared": True,
        },
    }
    runtime = {
        "status": "PASS",
        "executionMode": "MAIN_ACTIVITY_PRODUCTION_PIPELINE",
        "gitBuildSha": "123456789abc",
        "interactionRegression": report,
    }
    return report, runtime


class Api36SessionRegressionValidatorTest(unittest.TestCase):
    def test_accepts_three_distinct_real_photo_sessions_with_replay_and_cancel(self):
        report, runtime = make_report()
        validate(report, runtime, "123456789abcdef")

    def test_rejects_reused_photo_session_identity(self):
        report, runtime = make_report()
        report["sessions"][2]["identity"]["sessionId"] = report["sessions"][1]["identity"]["sessionId"]
        runtime["interactionRegression"] = report
        with self.assertRaisesRegex(ValueError, "reused a stale"):
            validate(report, runtime)

    def test_rejects_cancel_without_clearing_receipts(self):
        report, runtime = make_report()
        report["cancellation"]["staleReceiptsCleared"] = False
        runtime["interactionRegression"] = report
        with self.assertRaisesRegex(ValueError, "did not clear"):
            validate(report, runtime)


if __name__ == "__main__":
    unittest.main()
