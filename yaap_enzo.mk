#
# Copyright (C) 2021-2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# Inherit from those products. Most specific first.
$(call inherit-product, $(SRC_TARGET_DIR)/product/core_64_bit_only.mk)
$(call inherit-product, $(SRC_TARGET_DIR)/product/full_base_telephony.mk)

# Inherit from enzo device
$(call inherit-product, device/realme/enzo/device.mk)

# Inherit some common YAAP stuff.
$(call inherit-product, vendor/yaap/config/common_full_phone.mk)

PRODUCT_NAME := yaap_enzo
PRODUCT_DEVICE := enzo
PRODUCT_MANUFACTURER := realme
PRODUCT_BRAND := realme
PRODUCT_MODEL := RMX3888

PRODUCT_AAPT_CONFIG := xxxhdpi
PRODUCT_AAPT_PREF_CONFIG := xxxhdpi
PRODUCT_CHARACTERISTICS := nosdcard

# Boot animation
scr_resolution := 1080
TARGET_SCREEN_HEIGHT := 2780
TARGET_SCREEN_WIDTH := 1264

# GApps switch (YAAP native: false=Vanilla+MicroG, true=GMS)
TARGET_BUILD_GAPPS := false

PRODUCT_GMS_CLIENTID_BASE := android-realme

# Build info (aligned to stock RMX3888_16.0.10.500 A16 base)
PRODUCT_BUILD_PROP_OVERRIDES += \
    BuildDesc="qssi_64-user 16 BP2A.250605.015 U.c4bfb3_18f59ea_18941a4 release-keys" \
    BuildFingerprint=realme/RMX3888/RE5C37:16/BP2A.250605.015/U.c4bfb3_18f59ea_18941a4:user/release-keys \
    DeviceName=RE5C37 \
    DeviceProduct=RMX3888 \
    SystemDevice=RE5C37 \
    SystemName=RMX3888
