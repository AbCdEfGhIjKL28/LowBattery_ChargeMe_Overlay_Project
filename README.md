# ⚡ 该充电啦 · 透明悬浮贴纸 Root 模块（v2.0 工程源码）

真正的 **屏幕右下角透明悬浮贴纸（Overlay）**：
- **非通知、非全屏**：直接以透明 PNG 贴纸形式从屏幕右下角平滑滑出。
- **完全穿透点击**：设置 `FLAG_NOT_TOUCHABLE | FLAG_NOT_FOCUSABLE`，打字、刷视频、滑屏完全不受遮挡。
- **自动触发与隐藏**：电量低于 30% 且未充电时自动滑出；插上充电器瞬间自动滑落隐藏并释放内存；横屏游戏时自动隐藏防遮挡。
- **Root 免手动授权**：刷入重启后自动静默安装悬浮组件并授予 `SYSTEM_ALERT_WINDOW` 权限。

## 无需电脑：用 GitHub Actions 2 分钟云编译出刷机包
1. 在 GitHub 新建一个仓库（公开或私有均可），把本压缩包解压后的所有文件上传到仓库根目录。
2. 点击仓库顶部 **Actions** → 选择 **Build Flashable Overlay Root Module** → 点击 **Run workflow**。
3. 等待约 1~2 分钟编译完成后，在页面底部的 **Artifacts** 下载 `LowBattery_ChargeMe_Overlay_v2.0.zip`。
4. 直接在 **Magisk / KernelSU / APatch** 中刷入该 ZIP 并重启即可！

## 本地编译（如已安装 Android Studio / Gradle）
```bash
gradle :app:assembleRelease
mkdir -p module/app
cp app/build/outputs/apk/release/app-release.apk module/app/ChargeMeOverlay.apk
cd module && zip -r9 ../LowBattery_ChargeMe_Overlay_v2.0.zip .
```
