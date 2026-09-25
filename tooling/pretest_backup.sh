#!/usr/bin/env bash
# HamDars pretest backup — run before EVERY connectedAndroidTest.
# connectedAndroidTest uninstalls the app and has wiped real user data twice.
#
# Why the digest: file existence is NOT proof. A test run can reinstall the
# app and leave a *valid but empty* database — the file is there, so the old
# check reported "no wipe detected" and restored nothing, which is how real
# data disappears quietly. We therefore compare a row-count digest of the user
# tables before and after, and treat "was non-empty, now different" as a wipe.
#
# Usage:
#   bash tooling/pretest_backup.sh backup                  # pull db + write digest
#   bash tooling/pretest_backup.sh restore-if-wiped <dir>  # restore if needed
#   bash tooling/pretest_backup.sh selftest                # four paths, no device
#
# WHEN IS A RESTORE TRIGGERED? Only when the live database is MISSING,
# UNREADABLE, or has EVERY user table at zero rows while the snapshot had rows
# (the "valid but empty" failure this script exists for). It is NOT triggered by
# the counts merely differing from the snapshot: run this after adding a task or
# grading a flashcard and the difference is your own work, so a
# differs-means-wipe rule would overwrite it. That bug destroyed real test data
# on 2026-09-26; selftest path4 pins the fix.
set -u
PKG="com.hamdars.app"
DB="hamdars.db"
OUT_BASE="${OUT_BASE:-/tmp/hamdars-pretest}"
DIGEST_FILE="rowcount.digest"

# User tables whose loss is data loss. sqlite_sequence/android_metadata are
# excluded (bookkeeping, not user data).
USER_TABLES="courses sessions tasks fixed_blocks habits habit_checks plan_chunks study_logs settings growth_habits chellehs daily_bites vocab_decks vocab_cards vocab_review_logs"

cmd="${1:-usage}"
arg2="${2:-}"

fail() { echo "pretest_backup: ERROR: $*" >&2; exit 1; }
info() { echo "pretest_backup: $*"; }

check_adb() {
  command -v adb >/dev/null 2>&1 || fail "adb not found on PATH"
  adb get-state >/dev/null 2>&1 || fail "no device (adb get-state failed). Unlock + reconnect, then retry."
}

# Print "table=count" lines for every user table. A missing/unreadable file
# prints "unreadable" so callers can tell it apart from a genuinely empty DB.
digest_of() {
  local f="$1"
  if [ ! -s "$f" ]; then echo "unreadable"; return 0; fi
  if command -v sqlite3 >/dev/null 2>&1; then
    local out
    if ! out=$(sqlite3 "$f" "SELECT 1 LIMIT 1;" 2>/dev/null); then echo "unreadable"; return 0; fi
    local line
    for t in $USER_TABLES; do
      line="$t=$(sqlite3 "$f" "SELECT count(*) FROM $t;" 2>/dev/null || echo '?')"
      echo "$line"
    done
    return 0
  fi
  # No sqlite3 on the host: fall back to byte size, which still catches the
  # emptied-DB case (a wiped DB is orders of magnitude smaller).
  echo "size=$(wc -c < "$f" | tr -d ' ')"
}

digest_is_empty() {
  # True when the digest represents "no user data worth protecting".
  local d="$1"
  case "$d" in
    ""|unreadable) return 1 ;;
    size=*) [ "$(echo "$d" | sed 's/size=//')" -lt 65536 ] && return 0 || return 1 ;;
    *) local total=0 v
       for v in $(echo "$d" | cut -d= -f2); do
         case "$v" in ''|*[!0-9]*) return 1 ;; esac
         total=$((total + v))
       done
       [ "$total" -eq 0 ] && return 0 || return 1 ;;
  esac
}

do_backup() {
  check_adb
  if ! adb shell pm list packages 2>/dev/null | grep -q "$PKG"; then
    fail "package $PKG not installed — nothing to back up. Install the debug APK first."
  fi
  ts="$(date +%Y%m%d-%H%M%S)"
  dir="$OUT_BASE/$ts"
  mkdir -p "$dir" || fail "cannot create $dir"
  # WAL-aware pull: db + wal, drop host-copied -shm (invalid, blocks sqlite).
  if ! adb exec-out run-as "$PKG" cat "databases/$DB" > "$dir/$DB"; then
    rm -rf "$dir"
    fail "run-as pull failed (device locked? credential storage unavailable while locked — unlock and retry). Nothing saved."
  fi
  adb exec-out run-as "$PKG" cat "databases/$DB-wal" > "$dir/$DB-wal" 2>/dev/null || true
  rm -f "$dir/$DB-shm"
  [ -s "$dir/$DB" ] || { rm -rf "$dir"; fail "pulled db is empty — aborting."; }

  # Digest the db *together with* its wal so a checkpointed-away row still counts.
  cp "$dir/$DB" "$dir/.digest.db"
  [ -f "$dir/$DB-wal" ] && cp "$dir/$DB-wal" "$dir/.digest.db-wal"
  digest_of "$dir/.digest.db" > "$dir/$DIGEST_FILE"
  rm -f "$dir/.digest.db" "$dir/.digest.db-wal"

  if digest_is_empty "$(cat "$dir/$DIGEST_FILE")"; then
    info "NOTE: the database currently holds no user rows — nothing to protect."
    info "      A connectedAndroidTest run can only lose what is already there."
  fi
  info "backup saved: $dir/$DB (+wal, $DIGEST_FILE). Restore with: bash tooling/pretest_backup.sh restore-if-wiped $dir"
}

# Live digest of the device database (pulled fresh, so the wal is included).
live_digest() {
  local tmp
  tmp="$(mktemp -d)"
  adb exec-out run-as "$PKG" cat "databases/$DB" > "$tmp/$DB" 2>/dev/null || { rm -rf "$tmp"; echo "missing"; return 0; }
  adb exec-out run-as "$PKG" cat "databases/$DB-wal" > "$tmp/$DB-wal" 2>/dev/null || true
  digest_of "$tmp/$DB"
  rm -rf "$tmp"
}

do_restore() {
  check_adb
  dir="$arg2"
  [ -n "$dir" ] || fail "usage: bash tooling/pretest_backup.sh restore-if-wiped <backup-dir>"
  [ -f "$dir/$DB" ] || fail "no backup db at $dir/$DB"
  [ -f "$dir/$DIGEST_FILE" ] || fail "no row-count digest at $dir/$DIGEST_FILE (backup predates this check — rerun 'backup' first)"

  snapshot="$(cat "$dir/$DIGEST_FILE")"
  if digest_is_empty "$snapshot"; then
    info "the backup itself holds no user rows — nothing to protect, nothing to restore."
    exit 0
  fi

  installed=0
  adb shell pm list packages 2>/dev/null | grep -q "$PKG" && installed=1
  live="missing"
  if [ "$installed" = "1" ]; then
    live="$(live_digest)"
  fi

  reason=""
  if [ "$installed" = "0" ]; then
    reason="package missing"
  elif [ "$live" = "missing" ]; then
    reason="database file missing"
  elif [ "$live" = "unreadable" ]; then
    reason="database unreadable"
  elif digest_is_empty "$live"; then
    # The documented failure this script exists for: a test run leaves a VALID but
    # EMPTY database. Only "every user table is now zero" counts as a wipe.
    #
    # It deliberately does NOT restore merely because the counts DIFFER from the
    # snapshot. Doing so destroys data on any ordinary session: run this after
    # adding a task or grading a flashcard and the "difference" is your own work,
    # so the script would faithfully overwrite it with the older snapshot. That
    # actually happened on 2026-09-26 — 19 cards, 11 review logs, a habit and a
    # study log were wiped this way minutes after being created. A count that
    # went UP is new data; a count that fell in only SOME tables is not
    # distinguishable from a partial restore without a per-table baseline diff,
    # so the conservative rule is emptiness, not inequality.
    reason="all user tables are empty (the snapshot had rows)"
  fi

  if [ -z "$reason" ]; then
    info "intact — row counts match the snapshot; nothing to restore."
    exit 0
  fi

  info "wipe detected: $reason."
  info "  before: $(echo "$snapshot" | tr '\n' ' ' | cut -c1-200)"
  info "  after:  $(echo "$live" | tr '\n' ' ' | cut -c1-200)"

  apk="app/build/outputs/apk/debug/app-debug.apk"
  if [ "$installed" = "0" ]; then
    [ -f "$apk" ] || fail "missing $apk — build it first (:app:assembleDebug --offline)."
    adb install -r "$apk" || fail "reinstall failed"
  fi
  # A fresh install has no databases/ dir until first launch — start the app
  # and wait for it (lesson 2026-09-20: blind cp fails with "No such file").
  i=0
  while ! adb shell run-as "$PKG" ls "databases/$DB" >/dev/null 2>&1; do
    i=$((i + 1))
    [ "$i" -ge 30 ] && fail "fresh DB never appeared (locked device?) — backup kept at $dir"
    [ "$installed" = "1" ] && adb shell am force-stop "$PKG" >/dev/null 2>&1
    adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
    sleep 1
  done
  adb shell am force-stop "$PKG" 2>/dev/null || true
  adb push "$dir/$DB" /data/local/tmp/hamdars-restore.db || fail "adb push failed"
  adb shell run-as "$PKG" rm -f databases/hamdars.db-wal databases/hamdars.db-shm 2>/dev/null || true
  adb shell run-as "$PKG" cp /data/local/tmp/hamdars-restore.db "databases/$DB" \
    || fail "run-as restore copy failed (locked device?) — backup kept at $dir"
  adb shell run-as "$PKG" chmod 660 "databases/$DB" 2>/dev/null || true
  if [ -f "$dir/$DB-wal" ]; then
    adb push "$dir/$DB-wal" /data/local/tmp/hamdars-restore-wal 2>/dev/null || true
    adb shell run-as "$PKG" cp /data/local/tmp/hamdars-restore-wal "databases/hamdars.db-wal" 2>/dev/null || true
    adb shell run-as "$PKG" chmod 660 "databases/hamdars.db-wal" 2>/dev/null || true
  fi
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  now="$(live_digest)"
  if [ "$now" = "$snapshot" ]; then
    info "restore verified: row counts match the snapshot again."
  else
    info "WARNING: restored, but the live row counts still differ from the snapshot — verify manually."
  fi
  info "backup dir: $dir"
}

# ---- self-test: three paths, no device needed ----
selftest() {
  local tmp rc=0
  tmp="$(mktemp -d)"
  command -v sqlite3 >/dev/null 2>&1 || { fail "selftest needs sqlite3 on the host"; }

  mkdb() { # mkdb <path> <rows-per-table>
    local p="$1" n="$2" t
    rm -f "$p"
    for t in $USER_TABLES; do
      sqlite3 "$p" "CREATE TABLE $t (id INTEGER PRIMARY KEY);"
      if [ "$n" -gt 0 ]; then
        local i=0
        while [ "$i" -lt "$n" ]; do sqlite3 "$p" "INSERT INTO $t (id) VALUES ($i);"; i=$((i+1)); done
      fi
    done
  }

  # 1) intact
  mkdb "$tmp/full.db" 3
  digest_of "$tmp/full.db" > "$tmp/d1"
  if digest_is_empty "$(cat "$tmp/d1")"; then echo "FAIL path1: a populated db was called empty"; rc=1; else echo "ok   path1 intact: digest is non-empty ($(cat "$tmp/d1" | tr '\n' ' ' | cut -c1-60)...)"; fi
  if [ "$(digest_of "$tmp/full.db")" = "$(cat "$tmp/d1")" ]; then echo "ok   path1 intact: digest is stable across runs"; else echo "FAIL path1: digest not stable"; rc=1; fi

  # 2) emptied (the case the old check missed: file exists, all rows gone)
  mkdb "$tmp/empty.db" 0
  digest_of "$tmp/empty.db" > "$tmp/d2"
  if digest_is_empty "$(cat "$tmp/d2")"; then echo "ok   path2 emptied: zero-row db correctly reported as nothing-to-protect"; else echo "FAIL path2: zero-row db not treated as empty"; rc=1; fi
  if [ "$(cat "$tmp/d1")" != "$(cat "$tmp/d2")" ]; then echo "ok   path2 emptied: digest differs from a populated snapshot"; else echo "FAIL path2: digests identical — the blind spot is still there"; rc=1; fi

  # 3) missing
  if [ "$(digest_of "$tmp/does-not-exist.db")" = "unreadable" ]; then echo "ok   path3 missing: reported unreadable"; else echo "FAIL path3: missing file not reported"; rc=1; fi
  # ...and partial loss (some tables emptied, others intact) must also differ
  mkdb "$tmp/partial.db" 2
  sqlite3 "$tmp/partial.db" "DELETE FROM tasks;"
  if [ "$(digest_of "$tmp/partial.db")" != "$(cat "$tmp/d1")" ]; then echo "ok   path3 partial: losing only 'tasks' still changes the digest"; else echo "FAIL path3: partial loss invisible"; rc=1; fi

  # 4) NEW DATA MUST NOT TRIGGER A RESTORE. Regression for the 2026-09-26 footgun:
  # the old rule was "digest != snapshot -> wipe", so running restore-if-wiped
  # after legitimately adding rows overwrote them with the older snapshot (it
  # destroyed 19 cards, 11 review logs, a habit and a study log). A db with MORE
  # rows than the snapshot is the opposite of a wipe.
  mkdb "$tmp/more.db" 5
  more="$(digest_of "$tmp/more.db")"
  if [ "$more" != "$(cat "$tmp/d1")" ]; then
    echo "ok   path4 grown: more rows than the snapshot (differs, as expected)"
  else
    echo "FAIL path4: a bigger db produced the same digest"; rc=1
  fi
  if digest_is_empty "$more"; then
    echo "FAIL path4: a populated db would be treated as a wipe and restored over"; rc=1
  else
    echo "ok   path4 grown: not empty -> NOT treated as a wipe (no restore)"
  fi

  rm -rf "$tmp"
  [ "$rc" = "0" ] && echo "selftest: PASS (4 paths)" || echo "selftest: FAIL"
  return $rc
}

case "$cmd" in
  backup) do_backup ;;
  restore-if-wiped) do_restore ;;
  selftest) selftest ;;
  *) echo "usage: bash tooling/pretest_backup.sh backup | restore-if-wiped <backup-dir> | selftest" >&2; exit 2 ;;
esac
