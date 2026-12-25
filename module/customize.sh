#!/system/bin/sh
SKIPUNZIP=0
CONFIG_DIR="/data/adb/chargeme_overlay"
CONFIG_FILE="$CONFIG_DIR/config.prop"

ui_print "============================================="
ui_print "  ⚡ 该充电啦 · 透明悬浮贴纸 Root 模块 v2.0"
ui_print "============================================="

mkdir -p "$CONFIG_DIR"
if [ ! -f "$CONFIG_FILE" ]; then
  cat << 'EOF' > "$CONFIG_FILE"
# 该充电啦悬浮贴纸配置 (修改后无需重启，下一轮检测生效)
ENABLED=1
THRESHOLD=30
OVERLAY_SIZE_DP=185
OVERLAY_ALPHA=0.95
# 位置: 0=右下角, 1=左下角, 2=底部居中
OVERLAY_GRAVITY=0
HIDE_IN_LANDSCAPE=1
POLL_SCREEN_ON=10
POLL_SCREEN_OFF=45
EOF
fi

set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755
set_perm_recursive "$MODPATH/scripts" 0 0 0755 0755

ui_print "- 安装完成！重启后自动部署悬浮组件并授权悬浮窗权限"
ui_print "- 点击管理器「操作 / Action」可立即预览 6 秒悬浮效果"
ui_print "============================================="
