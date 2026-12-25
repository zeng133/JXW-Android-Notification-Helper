#!/system/bin/sh
MODDIR=${0%/*}
(
  /system/bin/sh "$MODDIR/bootlog-daemon.sh" late_start
) >/dev/null 2>&1 &
exit 0
