#!/usr/bin/env bash
# realme GT5 Pro (enzo / RMX3888) 跨仓库补丁一键应用脚本（适用于 YAAP 16 / AOSP / CLO 类原生 ROM）
# 用法:
#   ./device/realme/enzo/patches/apply_patches.sh            # 默认在源码根目录应用全部补丁与新增文件
#   ./device/realme/enzo/patches/apply_patches.sh --dry-run  # 仅预检，不修改任何文件
#   ./device/realme/enzo/patches/apply_patches.sh --revert   # 回滚已应用的 diff 补丁（保留新增目录提示）
#   ./device/realme/enzo/patches/apply_patches.sh --root /path/to/rom-src
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROM_ROOT="$(cd "${SCRIPT_DIR}/../../../.." && pwd)"
MODE="apply"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --dry-run|--check) MODE="check"; shift ;;
    --apply) MODE="apply"; shift ;;
    --revert) MODE="revert"; shift ;;
    --root) ROM_ROOT="$(cd "$2" && pwd)"; shift 2 ;;
    -h|--help)
      echo "Usage: $0 [--apply|--dry-run|--revert] [--root <rom_src_dir>]"
      exit 0 ;;
    *) echo "[ERROR] Unknown argument: $1"; exit 1 ;;
  esac
done

echo "=================================================================="
echo "[ENZO PATCHES] Mode=${MODE} | ROM_ROOT=${ROM_ROOT}"
echo "=================================================================="

# 映射表: "<相对仓库路径>|<补丁文件名>|<是否可选(1=目标ROM不存在时跳过)>"
PATCH_MAP=(
  "device/oneplus/sm8650-common|device_oneplus_sm8650-common.patch|0"
  "hardware/oplus|hardware_oplus.patch|0"
  "frameworks/native|frameworks_native.patch|0"
  "frameworks/base|frameworks_base.patch|1"
  "packages/modules/Nfc|packages_modules_Nfc.patch|1"
  "vendor/qcom/opensource/vibrator|vendor_qcom_opensource_vibrator.patch|1"
  "vendor/yaap|vendor_yaap.patch|1"
  "vendor/oneplus/sm8650-common|vendor_oneplus_sm8650-common.patch|1"
  "vendor/realme/enzo|vendor_realme_enzo.patch|1"
  "kernel/oneplus/sm8650|kernel_oneplus_sm8650.patch|0"
  "kernel/oneplus/sm8650-devicetrees|kernel_oneplus_sm8650-devicetrees.patch|0"
  "kernel/oneplus/sm8650-modules|kernel_oneplus_sm8650-modules.patch|0"
  "system/core|system_core.patch|1"
)

APPLIED=0
SKIPPED=0
FAILED=0

for entry in "${PATCH_MAP[@]}"; do
  IFS='|' read -r rel_repo patch_name optional <<< "${entry}"
  repo_dir="${ROM_ROOT}/${rel_repo}"
  patch_file="${SCRIPT_DIR}/diffs/${patch_name}"

  if [[ ! -d "${repo_dir}" ]]; then
    if [[ "${optional}" -eq 1 ]]; then
      echo "[SKIP] Optional repo not present: ${rel_repo}"
      SKIPPED=$((SKIPPED + 1))
      continue
    else
      echo "[FAIL] Required repo missing: ${rel_repo}"
      FAILED=$((FAILED + 1))
      continue
    fi
  fi

  if [[ ! -s "${patch_file}" ]]; then
    echo "[SKIP] Empty patch: ${patch_name}"
    SKIPPED=$((SKIPPED + 1))
    continue
  fi

  if [[ "${MODE}" == "revert" ]]; then
    if git -C "${repo_dir}" apply --reverse --check "${patch_file}" 2>/dev/null; then
      git -C "${repo_dir}" apply --reverse "${patch_file}"
      echo "[REVERTED] ${rel_repo} <- ${patch_name}"
      APPLIED=$((APPLIED + 1))
    else
      echo "[SKIP] Not applied or diverged: ${rel_repo} (${patch_name})"
      SKIPPED=$((SKIPPED + 1))
    fi
    continue
  fi

  if git -C "${repo_dir}" apply --reverse --check "${patch_file}" 2>/dev/null; then
    echo "[OK/ALREADY] ${rel_repo} (${patch_name} already applied)"
    SKIPPED=$((SKIPPED + 1))
  elif git -C "${repo_dir}" apply --check "${patch_file}" 2>/dev/null; then
    if [[ "${MODE}" == "check" ]]; then
      echo "[CHECK OK] ${rel_repo} <- ${patch_name} (clean apply)"
    else
      git -C "${repo_dir}" apply "${patch_file}"
      echo "[APPLIED] ${rel_repo} <- ${patch_name}"
    fi
    APPLIED=$((APPLIED + 1))
  else
    echo "[WARN/CONFLICT] ${rel_repo} <- ${patch_name} (try manual 3-way merge: git apply -3 ${patch_file})"
    FAILED=$((FAILED + 1))
  fi
done

# 同步新增源码文件（overlays/）
if [[ "${MODE}" != "revert" ]]; then
  echo "------------------------------------------------------------------"
  echo "[OVERLAYS] Syncing new source files (RefreshRateOverlayNode, OplusLtpo, sepolicy)..."
  OVERLAY_FILES=(
    "frameworks/native/services/surfaceflinger/RefreshRateOverlayNode.h"
    "frameworks/native/services/surfaceflinger/RefreshRateOverlayNode.cpp"
    "hardware/oplus/sepolicy/qti/private/system_app.te"
  )
  for f in "${OVERLAY_FILES[@]}"; do
    dst="${ROM_ROOT}/${f}"
    src="${SCRIPT_DIR}/overlays/${f}"
    if [[ ! -d "$(dirname "${dst}")" ]]; then
      echo "[SKIP] Parent dir missing for overlay: ${f}"
      continue
    fi
    if [[ "${MODE}" == "check" ]]; then
      echo "[CHECK OVERLAY] ${f}"
    else
      cp -a "${src}" "${dst}"
      echo "[COPIED] ${f}"
    fi
  done

  if [[ -d "${ROM_ROOT}/hardware/oplus" ]]; then
    if [[ "${MODE}" == "check" ]]; then
      echo "[CHECK OVERLAY] hardware/oplus/ltpo/"
    else
      rm -rf "${ROM_ROOT}/hardware/oplus/ltpo"
      cp -a "${SCRIPT_DIR}/overlays/hardware/oplus/ltpo" "${ROM_ROOT}/hardware/oplus/ltpo"
      if [[ -f "${ROM_ROOT}/hardware/oplus/ltpo/Android.bp.overlay" ]]; then
        mv -f "${ROM_ROOT}/hardware/oplus/ltpo/Android.bp.overlay" "${ROM_ROOT}/hardware/oplus/ltpo/Android.bp"
      fi
      echo "[COPIED] hardware/oplus/ltpo/ (includes BrightnessLtpoGuard + privapp-permissions-oplus-ltpo.xml)"
    fi
  fi
fi

echo "=================================================================="
echo "[SUMMARY] applied=${APPLIED} skipped=${SKIPPED} conflicts=${FAILED}"
echo "=================================================================="
if [[ "${FAILED}" -gt 0 ]]; then
  exit 1
fi
