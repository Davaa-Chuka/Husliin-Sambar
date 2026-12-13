#!/usr/bin/env bash
set -euo pipefail
# Preserve Gradle's complete six-test regression and its XML reports.
gradle connectedDebugAndroidTest
# Gradle removes the target after instrumentation. Reinstall and run only the
# evidence scenario again, keeping both APKs installed until files are collected.
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p ui-screens
adb shell am instrument -w -r -e class 'mn.husliinsambar.app.WishBoardUiSmokeTest#wishListSearchAndScreenEvidence' mn.husliinsambar.app.test/androidx.test.runner.AndroidJUnitRunner | tee ui-screens/instrumentation.txt
grep -Eq 'OK \(1 test\)' ui-screens/instrumentation.txt
if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|shortMsg=' ui-screens/instrumentation.txt; then
  exit 1
fi
for name in mobile-home mobile-wishes mobile-search; do
  adb exec-out run-as mn.husliinsambar.app cat "files/ui-screens/$name.png" > "ui-screens/$name.png"
  test -s "ui-screens/$name.png"
done
python3 - <<'PY'
from pathlib import Path
import struct
import hashlib
hashes = set()
for name in ("mobile-home", "mobile-wishes", "mobile-search"):
    p = Path("ui-screens") / (name + ".png")
    raw = p.read_bytes()
    assert raw[:8] == b"\x89PNG\r\n\x1a\n", f"Invalid PNG: {p}"
    width, height = struct.unpack(">II", raw[16:24])
    assert width > 0 and height > 0, f"Invalid dimensions: {p}"
    digest = hashlib.sha256(raw).hexdigest()
    assert digest not in hashes, f"Duplicate screenshot: {p}"
    hashes.add(digest)
    print(f"{p}: {width}x{height}, {len(raw)} bytes, SHA256={digest}")
PY
