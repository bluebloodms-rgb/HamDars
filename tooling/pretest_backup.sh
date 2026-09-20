#!/usr/bin/env bash
# HamDars pretest backup — run before EVERY connectedAndroidTest.
# connectedAndroidTest uninstalls the app and has wiped real user data twice.
# Usage:
#   bash tooling/pretest_backup.sh backup                # pull hamdars.db + wal to timestamped dir
#   bash tooling/pretest_backup.sh restore-if-wiped <dir> # reinstall + restore if package/data gone
set -u
PKG="com.hamdars.app"
DB="hamdars.db"
OUT_BASE="${OUT_BASE:-/tmp/hamdars-pretest}"

cmd="${1:-usage}"
arg2="${2:-}"

fail() { echo "pretest_backup: ERROR: $*" >&2; exit 1; }
info() { echo "pretest_backup: $*"; }

check_adb() {
  command -v adb >/dev/null 2>&1 || fail "adb not found on PATH"
  adb get-state >/dev/null 2>&1 || fail "no device (adb get-state failed). Unlock + reconnect, then retry."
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
  # Sanity: file must be non-empty sqlite.
  [ -s "$dir/$DB" ] || { rm -rf "$dir"; fail "pulled db is empty — aborting."; }
  if command -v sqlite3 >/dev/null 2>&1; then
    sqlite3 "$dir/$DB" "SELECT count(*) FROM sqlite_master;" >/dev/null 2>&1 \
      || info "warning: sqlite sanity check failed (backup still saved at $dir)"
  fi
  # Also stash a JSON export pointer (best effort, needs running app — non-fatal).
  info "backup saved: $dir/$DB (+wal). Restore with: bash tooling/pretest_backup.sh restore-if-wiped $dir"
}

do_restore() {
  check_adb
  dir="$arg2"
  [ -n "$dir" ] || fail "usage: bash tooling/pretest_backup.sh restore-if-wiped <backup-dir>"
  [ -f "$dir/$DB" ] || fail "no backup db at $dir/$DB"
  if adb shell pm list packages 2>/dev/null | grep -q "$PKG"; then
    # Package present: check data still there (databases dir readable).
    if adb shell run-as "$PKG" ls "databases/$DB" >/dev/null 2>&1; then
      info "package + data present — no wipe detected, nothing restored."
      exit 0
    fi
  fi
  info "wipe detected (package or data missing) — reinstalling debug APK first."
  apk="app/build/outputs/apk/debug/app-debug.apk"
  [ -f "$apk" ] || fail "missing $apk — build it first (:app:assembleDebug --offline)."
  adb install -r "$apk" || fail "reinstall failed"
  # A fresh install has no databases/ dir until first launch — start the app
  # and wait for it (lesson 2026-09-20: blind cp fails with "No such file").
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  i=0
  while ! adb shell run-as "$PKG" ls "databases/$DB" >/dev/null 2>&1; do
    i=$((i + 1))
    [ "$i" -ge 30 ] && fail "fresh DB never appeared (locked device?) — backup kept at $dir"
    sleep 1
  done
  adb shell am force-stop "$PKG" 2>/dev/null || true
  # Push backup then copy into app storage via run-as (needs unlocked device).
  # Drop the fresh -wal/-shm first: a stale WAL from the fresh DB mixed with
  # the backup file corrupts reads. The backup -wal is optional (absent = fine).
  adb push "$dir/$DB" /data/local/tmp/hamdars-restore.db || fail "adb push failed"
  adb shell run-as "$PKG" rm -f databases/hamdars.db-wal databases/hamdars.db-shm 2>/dev/null || true
  adb shell run-as "$PKG" cp /data/local/tmp/hamdars-restore.db "databases/$DB" \
    || fail "run-as restore copy failed (locked device?) — backup kept at $dir"
  adb shell run-as "$PKG" chmod 660 "databases/$DB" 2>/dev/null || true
  if [ -f "$dir/$DB-wal" ]; then
    adb push "$dir/$DB-wal" /data/local/tmp/hamdars-restore-wal 2>/dev/null || true
    adb shell run-as "$PKG" cp /data/local/tmp/hamdars-restore-wal "databases/$DB-wal" 2>/dev/null || true
    adb shell run-as "$PKG" chmod 660 "databases/$DB-wal" 2>/dev/null || true
  fi
  adb shell am start -n "$PKG/.MainActivity" >/dev/null 2>&1 || true
  info "restore attempted from $dir — verify with: adb shell run-as $PKG ls databases/"
}

case "$cmd" in
  backup) do_backup ;;
  restore-if-wiped) do_restore ;;
  *) echo "usage: bash tooling/pretest_backup.sh backup | restore-if-wiped <backup-dir>" >&2; exit 2 ;;
esac
