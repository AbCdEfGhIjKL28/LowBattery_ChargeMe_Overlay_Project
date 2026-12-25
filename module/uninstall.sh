#!/system/bin/sh
CONFIG_DIR="/data/adb/chargeme_overlay"
if [ -f "$CONFIG_DIR/daemon.pid" ]; then
  kill "$(cat "$CONFIG_DIR/daemon.pid" 2>/dev/null)" 2>/dev/null
fi
pm uninstall com.chargeme.overlay >/dev/null 2>&1
rm -rf "$CONFIG_DIR"
