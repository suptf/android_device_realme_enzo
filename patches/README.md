# realme GT5 Pro (`enzo` / `RMX3888`) 跨仓库补丁集（Android 16 / YAAP 16 / AOSP / CLO）

本目录收录了适配 **YAAP 16 (`bp4a` / `user` / SELinux Enforcing)** 时除 `device/realme/enzo` 本体之外的全部跨仓库补丁与新增源码，供后续适配其他类原生 ROM（AOSP / CLO / YAAP 等）直接拉取并一键应用。

## 快速使用

在 ROM 源码根目录下执行：

```bash
# 1. 预检（不修改任何文件）
./device/realme/enzo/patches/apply_patches.sh --dry-run

# 2. 一键应用全部补丁与新增源码（支持幂等重复执行）
./device/realme/enzo/patches/apply_patches.sh

# 如需回滚 diff 补丁
./device/realme/enzo/patches/apply_patches.sh --revert
```

> 若在其他 ROM（如 AOSPA / VoltageOS / OmniROM）上遇到个别补丁行号偏移，脚本会自动跳过并提示 `git apply -3 <patch_file>` 手动三方合并，不会中断整体流程。

## 补丁清单

### 1. 内核与驱动 (`kernel/oneplus/sm8650*`)
- `kernel_oneplus_sm8650.patch`：`scripts/sign-file.c` BoringSSL PKCS7 签名兼容。
- `kernel_oneplus_sm8650-devicetrees.patch`：`oplus/Makefile` 受 `CONFIG_OPLUS_DEVICE_DTBS` 门控 + `oplus-chg-23607.dtsi` 无线充 `mode_sw` 修复（严格保留 `pineapple-pcie.dtsi` `device_type = "pci";`）。
- `kernel_oneplus_sm8650-modules.patch`：
  - `oplus_adfr.c`：持久化 `desired_sa_min_fps`、无死锁关闭 ADFR、`test_te` 首边沿/除零保护、关闭重置与日志降级（`ADFR_DEBUG`）。
  - `oplus_mms_wired.c`、`oplus_sync_fence.c`、`oplus_display_panel_feature.c`、`oplus_onscreenfingerprint.c`：权限与日志收敛。

### 2. 显示 LTPO、硬件刷新率浮窗与 Oplus HAL (`hardware/oplus` & `frameworks/native`)
- `hardware_oplus.patch` + `overlays/hardware/oplus/`：
  - 完整 `OplusLtpo` 特权应用（含低亮度 LTPO 护眼防抖 `BrightnessLtpoGuard.kt`、应用级刷新率管理，以及 `user` 构建必备的 `privapp-permissions-oplus-ltpo.xml` 白名单）。
  - SELinux 策略：`surfaceflinger_idle_timer_prop` 与 `system_app` 对 `vendor_sysfs_graphics` 的读写权限。
- `frameworks_native.patch` + `overlays/frameworks/native/services/surfaceflinger/RefreshRateOverlayNode.{h,cpp}`：
  - 移植 crDroid 17.0 `RefreshRateOverlayNode`，支持开发者选项「显示刷新率」直接读取 `/sys/kernel/oplus_display/test_te` 真实硬件刷新率（1/10/12/60/90/120/144 Hz），关闭时零轮询开销。

### 3. 平台公共树、框架与外设
- `device_oneplus_sm8650-common.patch`：WALT 调频、`init.target.rc`（`adfr_config` / `min_fps` / `test_te` 0660 权限）、SSR `related` 模式与 `dwc3` peripheral UDC 初始化、音频/蓝牙属性（已清理全部 Wave 5U/6A `userdebug` 调试残留）。
- `frameworks_base.patch`：`PocketService` 支持锁屏亮屏态口袋防误触并在 `ACTION_USER_PRESENT` 解锁后自动退出。
- `packages_modules_Nfc.patch`：`NfcService.onBootCompleted()` 去锁防开机死锁。
- `vendor_qcom_opensource_vibrator.patch`：提升 `MEDIUM` / `LIGHT` 振感强度。
- `vendor_yaap.patch`：`merge_dtbs.py` DTB 符号拓扑排序修复。
- `vendor_oneplus_sm8650-common.patch`：`vendor_modprobe.sh` 与 `sm8650-common-vendor.mk` 适配。
- `vendor_realme_enzo.patch`：仅包含 `Android.bp` / `Android.mk` / `BoardConfigVendor.mk` / `enzo-vendor.mk` 文本改动（**不含** 25 个二进制 Android 16 501 `radio/*.img` 底包，底包请从官方 501 镜像本地提取，并严守不触碰 `persist`/`ocdt`/`modemst1`/`modemst2`/`fsg`/`fsc` 防砖红线）。
