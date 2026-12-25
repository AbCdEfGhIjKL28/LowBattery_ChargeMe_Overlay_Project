#!/system/bin/sh
MODDIR="${MODDIR:-/data/adb/modules/low_battery_charge_me_overlay}"
CONFIG_DIR="/data/adb/chargeme_overlay"
CONFIG_FILE="$CONFIG_DIR/config.prop"
PID_FILE="$CONFIG_DIR/daemon.pid"
PKG="com.chargeme.overlay"
SVC="$PKG/.OverlayService"

load_config() {
  ENABLED=1
  THRESHOLD=30
  OVERLAY_SIZE_DP=185
  OVERLAY_ALPHA=0.95
  OVERLAY_GRAVITY=0
  HIDE_IN_LANDSCAPE=1
  POLL_SCREEN_ON=10
  POLL_SCREEN_OFF=45
  if [ -f "$CONFIG_FILE" ]; then
    while IFS='=' read -r k v; do
      case "$k" in ''|'#'*) continue ;; esac
      v=$(echo "$v" | tr -d '\r' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')
      case "$k" in
        ENABLED|THRESHOLD|OVERLAY_SIZE_DP|OVERLAY_ALPHA|OVERLAY_GRAVITY|HIDE_IN_LANDSCAPE|POLL_SCREEN_ON|POLL_SCREEN_OFF)
          eval "$k=\"\$v\"" ;;
      esac
    done < "$CONFIG_FILE"
  fi
}

ensure_apk_ready() {
  if ! pm path "$PKG" >/dev/null 2>&1; then
    if [ -f "$MODDIR/app/ChargeMeOverlay.apk" ]; then
      cp -f "$MODDIR/app/ChargeMeOverlay.apk" /data/local/tmp/ChargeMeOverlay.apk
      chmod 644 /data/local/tmp/ChargeMeOverlay.apk
      pm install -r -g /data/local/tmp/ChargeMeOverlay.apk >/dev/null 2>&1
      rm -f /data/local/tmp/ChargeMeOverlay.apk
    fi
  fi
  # Auto-grant overlay permission & Doze whitelist via Root (zero manual clicks!)
  appops set "$PKG" SYSTEM_ALERT_WINDOW allow >/dev/null 2>&1
  dumpsys deviceidle whitelist +"$PKG" >/dev/null 2>&1
}

get_battery_level() {
  lvl=""
  for p in /sys/class/power_supply/battery/capacity /sys/class/power_supply/BAT0/capacity /sys/class/power_supply/bms/capacity; do
    if [ -r "$p" ]; then
      lvl=$(cat "$p" 2>/dev/null | tr -dc '0-9')
      [ -n "$lvl" ] && break
    fi
  done
  [ -z "$lvl" ] && lvl=$(dumpsys battery 2>/dev/null | awk '/level:/ {print $2; exit}' | tr -dc '0-9')
  echo "${lvl:-100}"
}

is_charging() {
  st=""
  for p in /sys/class/power_supply/battery/status /sys/class/power_supply/BAT0/status; do
    if [ -r "$p" ]; then
      st=$(cat "$p" 2>/dev/null)
      [ -n "$st" ] && break
    fi
  done
  case "$st" in
    Charging|Full) return 0 ;;
    Discharging|"Not charging") return 1 ;;
  esac
  code=$(dumpsys battery 2>/dev/null | awk '/status:/ {print $2; exit}' | tr -dc '0-9')
  [ "$code" = "2" ] || [ "$code" = "5" ]
}

is_screen_on() {
  dumpsys power 2>/dev/null | grep -E "mWakefulness=|Display Power: state=" | head -n 2 | grep -qE "Awake|state=ON"
}

is_landscape() {
  rot=$(dumpsys input 2>/dev/null | grep -m1 "SurfaceOrientation:" | awk '{print $2}' | tr -dc '0-9')
  [ "$rot" = "1" ] || [ "$rot" = "3" ]
}

send_overlay_cmd() {
  cmd="$1"
  am start-foreground-service --user 0 -n "$SVC" \
    --es cmd "$cmd" \
    --ei size_dp "$OVERLAY_SIZE_DP" \
    --ef alpha "$OVERLAY_ALPHA" \
    --ei gravity "$OVERLAY_GRAVITY" \
    --ei test_sec 6 >/dev/null 2>&1
}
