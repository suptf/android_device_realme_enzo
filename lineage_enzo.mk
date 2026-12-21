#
# Copyright (C) 2021-2025 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Inherit from those products. Most specific first.
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit_only.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base_telephony.mk)

# Inherit from enzo device
$(call inherit-product, device/realme/enzo/device.mk)

# Inherit some common PixelOS stuff.
$(call inherit-product, vendor/lineage/config/common_full_phone.mk)

PRODUCT_NAME := lineage_enzo
PRODUCT_DEVICE := enzo
PRODUCT_MANUFACTURER := realme
PRODUCT_BRAND := realme
PRODUCT_MODEL := RMX3888

PRODUCT_GMS_CLIENTID_BASE := android-realme

PRODUCT_BUILD_PROP_OVERRIDES += \
    BuildDesc="qssi_64-user 16 BP2A.250605.015 1776073368761 release-keys" \
    BuildFingerprint=realme/RMX3888/RE5C37:16/BP2A.250605.015/U.fdbddf_13885d6_134ae04:user/release-keys \
    DeviceName=RE5C37 \
    DeviceProduct=RMX3888 \
    SystemDevice=RE5C37 \
    SystemName=RMX3888

TARGET_BOOT_ANIMATION_RES := 1080
IS_PHONE := true

# BEGIN ENZO_GMS_CONFIG
WITH_GMS := false
# END ENZO_GMS_CONFIG
