#!/usr/bin/env bash
set -euo pipefail
mkdir -p ui-screens
sdk="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
echo "Android emulator API: $sdk"
install_apks() {
  adb install -r app/build/outputs/apk/debug/app-debug.apk
  adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
}
grant_test_permissions() {
  if [ "$sdk" -ge 33 ]; then
    adb shell pm grant mn.husliinsambar.app android.permission.POST_NOTIFICATIONS
    adb shell cmd appops set mn.husliinsambar.app SCHEDULE_EXACT_ALARM allow
    adb shell cmd appops get mn.husliinsambar.app SCHEDULE_EXACT_ALARM | tee ui-screens/exact-alarm-appop.txt
    grep -q 'allow' ui-screens/exact-alarm-appop.txt
  fi
}
if [ "$sdk" -ge 33 ]; then
  # Newer Android versions require explicit notification and exact-alarm setup.
  # Grant these only on the disposable emulator; never bypass app permission checks.
  gradle assembleDebug assembleDebugAndroidTest
  install_apks
  grant_test_permissions
  adb shell am instrument -w -r -e class mn.husliinsambar.app.WishBoardUiSmokeTest mn.husliinsambar.app.test/androidx.test.runner.AndroidJUnitRunner | tee ui-screens/full-regression.txt
  # Demand the complete suite rather than accepting a run with zero tests.
  expected="$(grep -cE '^[[:space:]]*@Test[[:space:]]*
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
 app/src/androidTest/java/mn/husliinsambar/app/WishBoardUiSmokeTest.kt)"
  test "$expected" -ge 12
  grep -Eq "OK \\($expected tests\\)" ui-screens/full-regression.txt
  if grep -Eq 'FAILURES!!!|INSTRUMENTATION_FAILED|INSTRUMENTATION_ABORTED|shortMsg=' ui-screens/full-regression.txt; then
    exit 1
  fi
else
  # Preserve the original Gradle regression and its XML reports.
  gradle connectedDebugAndroidTest
  # Gradle removes the target after instrumentation; reinstall for screenshots.
  install_apks
fi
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
