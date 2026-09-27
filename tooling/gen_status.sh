#!/usr/bin/env bash
# Regenerate STATUS_FOR_REVIEW.md from the repo + device.
#
# The point of this script: the status document must never be hand-maintained,
# because a hand-maintained status document is exactly the thing that goes
# stale and starts lying (this repo's retired HANDOFF.md is the proof).
#
# Usage: bash tooling/gen_status.sh            # writes STATUS_FOR_REVIEW.md
#        bash tooling/gen_status.sh --print    # dry run, prints to stdout
set -euo pipefail
cd "$(dirname "$0")/.."

OUT="STATUS_FOR_REVIEW.md"
MODE="${1:-write}"

# ---- facts pulled from the build files, not from memory ----
gradle_ver() { sed -n 's|.*gradle-\([0-9.]*\)-bin.zip.*|\1|p' gradle/wrapper/gradle-wrapper.properties; }
plugin_ver() { sed -n "s|.*id(\"$1\") version \"\([^\"]*\)\".*|\1|p" build.gradle.kts | head -n1; }
dep_ver() { sed -n "s|.*[\"']$1:\([^\"']*\)[\"'].*|\1|p" app/build.gradle.kts | head -n1; }
prop() { sed -n "s|.*$1 *= *\"\?\([0-9]*\)\"\?.*|\1|p" app/build.gradle.kts | head -n1; }

AGP="$(plugin_ver com.android.application)"
KOTLIN="$(plugin_ver org.jetbrains.kotlin.android)"
HILT="$(plugin_ver com.google.dagger.hilt.android)"
KSP="$(plugin_ver com.google.devtools.ksp)"
GRADLE="$(gradle_ver)"
BOM="$(dep_ver 'androidx.compose:compose-bom')"
ROOM="$(dep_ver 'androidx.room:room-runtime')"
GENAI="$(dep_ver 'com.google.mediapipe:tasks-genai')"
COROUTINES="$(dep_ver 'org.jetbrains.kotlinx:kotlinx-coroutines-android')"
COMPILE_SDK="$(prop compileSdk)"
MIN_SDK="$(prop minSdk)"
TARGET_SDK="$(prop targetSdk)"
JDK_DIR="tooling/jdk-17.0.20.1+1"
JDK_VER="$("$JDK_DIR/bin/java" -version 2>&1 | head -n1 | sed 's/.*version "\([^"]*\)".*/\1/')"

# ---- facts pulled from the device ----
DEVICE_MODEL="$(adb shell getprop ro.product.model 2>/dev/null | tr -d '\r' || true)"
DEVICE_NAME="$(adb shell getprop ro.product.name 2>/dev/null | tr -d '\r' || true)"
ANDROID_VER="$(adb shell getprop ro.build.version.release 2>/dev/null | tr -d '\r' || true)"
SDK_VER="$(adb shell getprop ro.build.version.sdk 2>/dev/null | tr -d '\r' || true)"
SCHEMA_MAX="$(ls app/schemas/com.hamdars.app.data.db.HamdarsDatabase/ 2>/dev/null | sed 's/\.json//' | sort -n | tail -n1)"
BACKUP_VER="$(sed -n 's/.*BACKUP_VERSION *= *\([0-9]*\).*/\1/p' app/src/main/java/com/hamdars/app/service/BackupService.kt | head -n1 || true)"
[ -n "$BACKUP_VER" ] || BACKUP_VER="n/a"

# ---- facts pulled from the last test run ----
UNIT_TESTS="$(grep -ho 'tests="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml 2>/dev/null | grep -oE '[0-9]+' | paste -sd+ - | bc 2>/dev/null || true)"
[ -n "$UNIT_TESTS" ] || UNIT_TESTS="run the tests first"
UNIT_FAILS="$(grep -ho 'failures="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml 2>/dev/null | grep -oE '[0-9]+' | paste -sd+ - | bc 2>/dev/null || true)"
[ -n "$UNIT_FAILS" ] || UNIT_FAILS="n/a"
# Recursive: the evidence lives in subdirectories (ai/, vocab/, kit_ring_rtl…),
# and a bare `ls test-evidence/*.png` silently reported 123 while 183 PNGs existed
# — an undercount of every subdirectory, present since the vocab evidence landed.
EVIDENCE_COUNT="$(find test-evidence -name '*.png' 2>/dev/null | wc -l | tr -d ' ' || true)"
HEAD_SHA="$(git rev-parse --short HEAD)"
HEAD_SUBJ="$(git log -1 --pretty=%s)"
BRANCH="$(git rev-parse --abbrev-ref HEAD)"
DIRTY="$(git status --porcelain | wc -l | tr -d ' ')"

# ---- the parts a human owns: unverified items + open decisions ----
# Extracted from the EXISTING file so regeneration cannot drop human judgement.
# Done in python: an awk/sed range silently ate the last line of a section when
# the following header was absent, which is exactly the kind of quiet data loss
# this script exists to prevent.
extract_section() {
  [ -f "$OUT" ] || return 0
  python3 - "$OUT" "$1" <<'PY'
import re, sys
path, title = sys.argv[1], sys.argv[2]
text = open(path, encoding='utf-8').read()
m = re.search(r'^## ' + re.escape(title) + r'\s*$(.*?)(?=^## |\Z)', text,
              re.S | re.M)
if not m:
    sys.exit(0)
body = m.group(1).strip('\n').rstrip()
if body.strip().startswith('_(') and body.strip().endswith('_'):
    sys.exit(0)  # still the generated placeholder — nothing human to keep
sys.stdout.write(body + '\n')
PY
}
UNVERIFIED_BLOCK="${UNVERIFIED_BLOCK:-$(extract_section '3. Unverified items')}"
DECISIONS_BLOCK="${DECISIONS_BLOCK:-$(extract_section '4. Open decisions needing human judgment')}"
# A free-form narrative a human appends BELOW the generated block (per-phase
# handovers, session write-ups). It must survive regeneration for the same
# reason 3 and 4 do. This was added after `render` overwrote the file with `>`
# and silently destroyed the design-phase-3 handover on 2026-09-27 — the exact
# class of quiet data loss this script exists to prevent, and the second time
# this script has lost a section to a range/overwrite bug.
SESSION_BLOCK="${SESSION_BLOCK:-$(extract_section '6. Session log')}"
[ -n "$UNVERIFIED_BLOCK" ] || UNVERIFIED_BLOCK="_(none recorded yet — add them here and re-run the generator)_"
[ -n "$DECISIONS_BLOCK" ] || DECISIONS_BLOCK="_(none recorded yet — add them here and re-run the generator)_"
[ -n "$SESSION_BLOCK" ] || SESSION_BLOCK="_(none recorded yet — add them here and re-run the generator)_"

render() {
cat <<EOF
# HamDars — Status for External Review

<!-- GENERATED by tooling/gen_status.sh — do not hand-edit the tables below.
     Sections 3, 4 and 6 are preserved across regeneration on purpose: they are
     human judgement, not machine facts. Edit them here, then re-run. -->

Generated: $(date '+%Y-%m-%d %H:%M %Z') · repo \`$BRANCH\` · HEAD \`$HEAD_SHA\` ($HEAD_SUBJ) · uncommitted files: $DIRTY

## 1. Dependencies (exact versions, read from the build files)

| Component | Version | Source |
|---|---|---|
| Gradle | $GRADLE | \`gradle/wrapper/gradle-wrapper.properties\` |
| Android Gradle Plugin | $AGP | \`build.gradle.kts\` |
| Kotlin | $KOTLIN | \`build.gradle.kts\` |
| KSP | $KSP | \`build.gradle.kts\` |
| Hilt | $HILT | \`build.gradle.kts\` |
| Compose BOM | $BOM | \`app/build.gradle.kts\` |
| Room | $ROOM | \`app/build.gradle.kts\` |
| tasks-genai (on-device LLM) | $GENAI | \`app/build.gradle.kts\` |
| kotlinx-coroutines-android | $COROUTINES | \`app/build.gradle.kts\` |
| JDK | $JDK_VER | \`$JDK_DIR\` (bundled; \`--offline\` builds) |
| compileSdk / minSdk / targetSdk | $COMPILE_SDK / $MIN_SDK / $TARGET_SDK | \`app/build.gradle.kts\` |

## 2. Summary

| Fact | Value | Source |
|---|---|---|
| Room schema version | $SCHEMA_MAX | \`app/schemas/\` |
| Backup JSON version | $BACKUP_VER | \`BackupService\` |
| JVM unit tests | $UNIT_TESTS (failures: $UNIT_FAILS) | \`app/build/test-results/\` |
| Device evidence PNGs | $EVIDENCE_COUNT | \`test-evidence/\` |
| Test device | $DEVICE_NAME ($DEVICE_MODEL), Android $ANDROID_VER (SDK $SDK_VER) | \`adb\` |

Canonical spec: **\`REBUILD.md\`**. Verification history: **\`TEST_REPORT.md\`**.
Open work list: **\`docs/TODO.md\`**. \`HANDOFF.md\` is retired (pointer only).

## 3. Unverified items

$UNVERIFIED_BLOCK

## 4. Open decisions needing human judgment

$DECISIONS_BLOCK

## 5. Regenerating
\`\`\`bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --offline
bash tooling/gen_status.sh
\`\`\`

Sections 1, 2 and 5 are computed. Sections 3, 4 and 6 are preserved verbatim so
regeneration cannot silently drop a human judgement call or a handover note.

## 6. Session log

$SESSION_BLOCK
EOF
}

if [ "$MODE" = "--print" ]; then
  render
  exit 0
fi
if [ -f "$OUT" ]; then cp "$OUT" "$OUT.bak"; fi
render > "$OUT"
rm -f "$OUT.bak"
echo "gen_status: wrote $OUT"
