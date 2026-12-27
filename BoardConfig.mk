#
# Copyright (C) 2021-2025 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Partitions
BOARD_SUPER_PARTITION_SIZE := 16642998272

# Include the common OEM chipset BoardConfig.
include device/oneplus/sm8650-common/BoardConfigCommon.mk

DEVICE_PATH := device/realme/enzo

# Assert
TARGET_OTA_ASSERT_DEVICE := RE5C37

# Charging
TARGET_CHARGE_RATE_MULTIPLIER := 1000

# Display
TARGET_SCREEN_DENSITY := 560

# Kernel
TARGET_KERNEL_ADDITIONAL_FLAGS += CONFIG_ENZO_DTB=y
TARGET_KERNEL_ADDITIONAL_FLAGS += CONFIG_OPLUS_DEVICE_DTBS=y

# Properties
TARGET_ODM_PROP += $(DEVICE_PATH)/odm.prop
TARGET_SYSTEM_EXT_PROP += $(DEVICE_PATH)/system_ext.prop
TARGET_VENDOR_PROP += $(DEVICE_PATH)/vendor.prop

# Recovery
TARGET_RECOVERY_UI_MARGIN_HEIGHT := 103

# Include the proprietary files BoardConfig.
include vendor/realme/enzo/BoardConfigVendor.mk

# BEGIN ENZO_SEPOLICY_WAVE2
BOARD_VENDOR_SEPOLICY_DIRS += device/realme/enzo/sepolicy/vendor
SYSTEM_EXT_PRIVATE_SEPOLICY_DIRS += device/realme/enzo/sepolicy/private
# END ENZO_SEPOLICY_WAVE2

# BEGIN ENZO_YAAP16_CMDLINE
# Note: androidboot.hypervisor.protected_vm.supported=0 is set in BOARD_BOOTCONFIG
# Wave 15: SELinux Enforcing enabled (removed androidboot.selinux=permissive)
# Wave 6K temporary anti-900e Crashdump params (keep warm reboot)
BOARD_KERNEL_CMDLINE += qcom_dload_mode.download_mode=0 qcom_scm.download_mode=0 panic=5
# END ENZO_YAAP16_CMDLINE

# BEGIN ENZO_YAAP16_VINTF_FCM
DEVICE_FRAMEWORK_COMPATIBILITY_MATRIX_FILE += \
    $(DEVICE_PATH)/vintf/framework_compatibility_matrix.xml
# END ENZO_YAAP16_VINTF_FCM
