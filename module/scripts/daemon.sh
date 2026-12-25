#!/system/bin/sh
MODDIR="${MODDIR:-/data/adb/modules/low_battery_charge_me_overlay}"
. "$MODDIR/scripts/common.sh"

mkdir -p "$CONFIG_DIR"
if [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE" 2>/dev/null)" 2>/dev/null; then
  exit 0
fi
echo "$$" > "$PID_FILE"

ensure_apk_ready
SHOWING=0

while true; do
  load_config

  if [ "$ENABLED" != "1" ]; then
    if [ "$SHOWING" = "1" ]; then
      send_overlay_cmd hide
      SHOWING=0
    fi
    sleep 30
    continue
  fi

  lvl=$(get_battery_level)
  should_show=0

  if ! is_charging && [ "$lvl" -lt "$THRESHOLD" ] && is_screen_on; then
    if [ "$HIDE_IN_LANDSCAPE" = "1" ] && is_landscape; then
      should_show=0
    else
      should_show=1
    fi
  fi

  if [ "$should_show" = "1" ] && [ "$SHOWING" = "0" ]; then
    ensure_apk_ready
    send_overlay_cmd show
    SHOWING=1
  elif [ "$should_show" = "0" ] && [ "$SHOWING" = "1" ]; then
    send_overlay_cmd hide
    SHOWING=0
  fi

  if is_screen_on; then
    sleep "${POLL_SCREEN_ON:-10}"
  else
    sleep "${POLL_SCREEN_OFF:-45}"
  fi
done
