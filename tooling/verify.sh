#!/usr/bin/env bash
# The pre-push gate: cheap insurance for the "claims must be re-runnable" story.
#
# WHY THIS EXISTS. Three verification scripts were cited in commit messages and in
# TEST_REPORT as the PROOF for committed decisions while `.gitignore` was
# excluding `tooling/*` — so a fresh clone had a status self-check that silently
# did nothing, a "B17 is fixed" claim with no checker behind it, and a reference
# set with no generator. The claims were true on the machine that made them and
# unfalsifiable everywhere else, which is the worst shape a verification record
# can have.
#
# This asserts the three properties that would have caught it:
#   1. the deliverable tooling is TRACKED by git — not merely present on disk;
#   2. it is syntactically valid / executable;
#   3. the two gates that must be green before a push actually run green.
#
# Usage:  bash tooling/verify.sh
# Exit 0 means a fresh clone could re-run every claim. Non-zero lists what broke.
set -uo pipefail
cd "$(dirname "$0")/.."

fail=0
note() { printf '  %-52s %s\n' "$1" "$2"; }
bad()  { printf '  %-52s FAIL — %s\n' "$1" "$2"; fail=1; }

echo "== 1. deliverable tooling is tracked, not just present =="
for f in audit_strings.py pretest_backup.sh gen_status.sh selfcheck_seed.py \
         check_16kb_alignment.py render_mockups.py fontscale_sweep.py \
         verify.sh; do
  if git ls-files --error-unmatch "tooling/$f" >/dev/null 2>&1; then
    note "tooling/$f" "tracked"
  else
    bad "tooling/$f" "NOT TRACKED — claims cite it but a clone cannot run it"
  fi
done

echo
echo "== 2. the scripts are valid and runnable =="
for f in audit_strings.py selfcheck_seed.py check_16kb_alignment.py \
         render_mockups.py fontscale_sweep.py; do
  if python3 -c "import ast,sys; ast.parse(open(sys.argv[1],encoding='utf-8').read())" "tooling/$f" 2>/dev/null; then
    note "tooling/$f" "parses"
  else
    bad "tooling/$f" "does not parse"
  fi
done
for f in gen_status.sh pretest_backup.sh verify.sh; do
  bash -n "tooling/$f" 2>/dev/null && note "tooling/$f" "bash -n ok" || bad "tooling/$f" "shell syntax error"
done
# The JDK and the 16 KB checker are the two things that silently no-op if missing.
[ -d tooling/jdk-17.0.20.1+1 ] && note "tooling/jdk-*/" "bundled JDK present" \
  || note "tooling/jdk-*/" "absent (gen_status will report JDK n/a)"

echo
echo "== 3. the two pre-push gates =="
if python3 tooling/audit_strings.py >/dev/null 2>&1; then
  note "audit_strings.py" "exit 0"
else
  bad "audit_strings.py" "non-zero exit — Persian/Arabic string violation"
fi

if ./gradlew :app:testDebugUnitTest --offline -q >/dev/null 2>&1; then
  T="$(grep -ho 'tests="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml 2>/dev/null |
       sed 's/[^0-9]//g' | paste -sd+ | bc)"
  F="$(grep -ho 'failures="[0-9]*"' app/build/test-results/testDebugUnitTest/*.xml 2>/dev/null |
       sed 's/[^0-9]//g' | paste -sd+ | bc)"
  note "testDebugUnitTest --offline" "green (${T:-?} tests, ${F:-?} failures)"
else
  bad "testDebugUnitTest --offline" "build or tests failed"
fi

echo
if [ "$fail" = "0" ]; then
  echo "verify: PASS — every claim made by this repo can be re-run from a fresh clone."
else
  echo "verify: FAIL — see above."
fi
exit "$fail"
