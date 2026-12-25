#!/system/bin/sh
MODDIR="${0%/*}"
. "$MODDIR/scripts/common.sh"
load_config
ensure_apk_ready
echo "⚡ 正在右下角弹出 6 秒透明悬浮贴纸预览..."
send_overlay_cmd test
echo "✅ 已触发！"
