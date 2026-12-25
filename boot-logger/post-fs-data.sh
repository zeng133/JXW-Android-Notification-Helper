#!/system/bin/sh
MODDIR=${0%/*}
(
  /system/bin/sh "$MODDIR/bootlog-daemon.sh" post-fs-data
) >/dev/null 2>&1 &
exit 0
