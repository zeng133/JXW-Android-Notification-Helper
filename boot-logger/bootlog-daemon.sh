#!/system/bin/sh
# JXW Boot Logger: early capture to /data, verified archive to /sdcard.
MODDIR=${0%/*}
ROOT=/data/adb/jxw-boot-logger
RUNS="$ROOT/runs"
BOOT_ID=$(cat /proc/sys/kernel/random/boot_id 2>/dev/null)
[ -n "$BOOT_ID" ] || BOOT_ID="unknown-$(date +%s)"
SAFE_ID=$(echo "$BOOT_ID" | tr -cd 'A-Za-z0-9-')
STAMP=$(date '+%Y%m%d-%H%M%S' 2>/dev/null)
[ -n "$STAMP" ] || STAMP="unknown-time"
RUN="$RUNS/${STAMP}_${SAFE_ID}"
LOCK="$ROOT/.active-${SAFE_ID}"
MAX_BOOT_WAIT=1200
MAX_ARCHIVE_WAIT=1800
POST_BOOT_SECONDS=180

mkdir -p "$RUNS" 2>/dev/null || exit 1
if ! mkdir "$LOCK" 2>/dev/null; then exit 0; fi
echo "$$" > "$LOCK/pid"
mkdir -p "$RUN" || exit 1

{
  echo "JXW Boot Logger 1.0.0"
  echo "hook=$1"
  echo "boot_id=$BOOT_ID"
  echo "timestamp=$STAMP"
  echo "uptime=$(cat /proc/uptime 2>/dev/null)"
  echo "fingerprint=$(getprop ro.build.fingerprint 2>/dev/null)"
  echo "android=$(getprop ro.build.version.release 2>/dev/null)"
  echo "sdk=$(getprop ro.build.version.sdk 2>/dev/null)"
  echo "kernel=$(uname -a 2>/dev/null)"
  echo
  echo "===== BOOT / CRASH PROPERTIES ====="
  getprop 2>/dev/null | grep -i -E 'boot|reboot|shutdown|crash|watchdog|panic|reason'
  echo
  echo "===== PSTORE LIST ====="
  ls -la /sys/fs/pstore 2>/dev/null
  echo
  echo "===== TOMBSTONE LIST ====="
  ls -lt /data/tombstones 2>/dev/null
  echo
  echo "===== DROPBOX LIST ====="
  ls -lt /data/system/dropbox 2>/dev/null | head -100
  echo
  echo "===== EARLY DMESG ====="
  dmesg 2>&1
} > "$RUN/boot-context.txt"

(
  sleep 20
  dmesg > "$RUN/dmesg-20s.txt" 2>&1
) >/dev/null 2>&1 &

logcat -b all -v threadtime -f "$RUN/logcat.txt" -r 4096 -n 5 2>"$RUN/logcat-error.txt" &
LOGPID=$!
echo "logger_pid=$LOGPID" >> "$RUN/boot-context.txt"
echo "capture_started=$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)" > "$RUN/status.txt"

n=0
while [ "$n" -lt "$MAX_BOOT_WAIT" ]; do
  [ "$(getprop sys.boot_completed 2>/dev/null)" = "1" ] && break
  n=$((n + 1))
  sleep 1
done

if [ "$(getprop sys.boot_completed 2>/dev/null)" != "1" ]; then
  echo "result=boot_not_completed_within_${MAX_BOOT_WAIT}s" >> "$RUN/status.txt"
  echo "logs_retained_in_data=1" >> "$RUN/status.txt"
  kill "$LOGPID" 2>/dev/null
  rm -rf "$LOCK"
  exit 0
fi

echo "boot_completed_at=$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)" >> "$RUN/status.txt"
sleep "$POST_BOOT_SECONDS"
kill "$LOGPID" 2>/dev/null
sleep 2
echo "capture_stopped_at=$(date '+%Y-%m-%d %H:%M:%S' 2>/dev/null)" >> "$RUN/status.txt"

DESTROOT=/sdcard/BootLogs
waited=0
while [ "$waited" -lt "$MAX_ARCHIVE_WAIT" ]; do
  if mkdir -p "$DESTROOT" 2>/dev/null && [ -w "$DESTROOT" ]; then break; fi
  waited=$((waited + 5))
  sleep 5
done

if [ ! -d "$DESTROOT" ] || [ ! -w "$DESTROOT" ]; then
  echo "archive=deferred_sdcard_unavailable" >> "$RUN/status.txt"
  echo "logs_retained_in_data=1" >> "$RUN/status.txt"
  rm -rf "$LOCK"
  exit 0
fi

for SRC in "$RUNS"/*; do
  [ -d "$SRC" ] || continue
  NAME=${SRC##*/}
  DEST="$DESTROOT/$NAME"
  mkdir -p "$DEST" 2>/dev/null || continue
  echo "archive_verified_pending=1" > "$SRC/archive-status.txt"
  OK=1
  for FILE in "$SRC"/*; do
    [ -f "$FILE" ] || continue
    cp -f "$FILE" "$DEST/" 2>/dev/null || { OK=0; break; }
    cmp -s "$FILE" "$DEST/${FILE##*/}" || { OK=0; break; }
  done
  if [ "$OK" = "1" ]; then
    echo "archive_verified=1" > "$DEST/archive-status.txt"
    echo "source=$SRC" >> "$DEST/archive-status.txt"
    if cmp -s "$SRC/archive-status.txt" "$DEST/archive-status.txt"; then
      rm -rf "$SRC"
    else
      echo "archive_failed_verification=1" >> "$SRC/status.txt"
    fi
  else
    echo "archive_failed_or_incomplete=1" >> "$SRC/status.txt"
  fi
done

rmdir "$RUNS" 2>/dev/null
rm -rf "$LOCK"
exit 0
