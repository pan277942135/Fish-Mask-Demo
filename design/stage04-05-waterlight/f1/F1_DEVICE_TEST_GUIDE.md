# HUAWEI CMS-AL20 user device review

API36 hosted runtime and automated native-resolution measures pass. HUAWEI CMS-AL20 / Android 16 installation, interaction and subjective visual review remains USER_DEVICE_QA_PENDING.

## Download and install

1. Open GitHub Issue #2 and follow the latest report-head Actions run link.
2. Download the artifact named fish-mask-p0-02-r1-debug-<Main SHA> from the exact-head run. It is a GitHub Actions artifact and requires GitHub login.
3. Install app-debug.apk on HUAWEI CMS-AL20 / Android 16 and launch com.yujian.fishmasklab.

## Review flow

1. Open “拍照识鱼” and select a real photo with a clear fish body and contour.
2. Observe whether the Orb keeps its existing appearance and its water energy reaches the lower photo edge.
3. Observe the bilateral perimeter flow. Check that it follows the photo corners and moves as transparent waterlight rather than a fixed border.
4. Observe the filament and droplets follow the real fish Mask contour, arrive at the fish body, reveal the contour after it stabilizes, and show the Chinese species result.
5. Replay once, then replace the photo and complete recognition again. Check that the previous photo’s contour/result/effects do not remain.
6. Use the existing diagnostics export entry and retain the ZIP, device/system version, screenshots and a complete screen recording.

Please report waterlight width, edge, color, brightness and movement, along with any crash, black screen, hang, incorrect result or replay issue. Do not treat hosted software rendering as device visual acceptance.
