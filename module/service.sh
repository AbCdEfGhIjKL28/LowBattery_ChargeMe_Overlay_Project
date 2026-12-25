#!/system/bin/sh
MODDIR="${0%/*}"
until [ "$(getprop sys.boot_completed)" = "1" ]; do
  sleep 2
done
sleep 8
chmod 0755 "$MODDIR/scripts/common.sh" "$MODDIR/scripts/daemon.sh" 2>/dev/null
MODDIR="$MODDIR" nohup "$MODDIR/scripts/daemon.sh" >/dev/null 2>&1 &
