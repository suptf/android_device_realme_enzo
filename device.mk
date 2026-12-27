#
# Copyright (C) 2021-2026 The LineageOS Project
#
# SPDX-License-Identifier: Apache-2.0
#

# AAPT
PRODUCT_AAPT_CONFIG := normal
PRODUCT_AAPT_PREF_CONFIG := xxxhdpi

# Audio
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/audio/audio_policy_volumes.xml:$(TARGET_COPY_OUT_VENDOR)/etc/audio_policy_volumes.xml \
    $(LOCAL_PATH)/configs/audio/default_volume_tables.xml:$(TARGET_COPY_OUT_VENDOR)/etc/default_volume_tables.xml

# Boot animation
TARGET_SCREEN_HEIGHT := 2780
TARGET_SCREEN_WIDTH := 1264

# Display
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/display/displayconfig.xml:$(TARGET_COPY_OUT_VENDOR)/etc/displayconfig/display_id_4630946614210407555.xml

# Keymint
PRODUCT_PACKAGES += \
    android.hardware.security.keymint3-service.strongbox.nxp \
    android.hardware.weaver-service.nxp

# LiveDisplay

# Overlays
DEVICE_PACKAGE_OVERLAYS += \
    $(LOCAL_PATH)/overlay-lineage \
    $(LOCAL_PATH)/overlay-yaap

PRODUCT_PACKAGES += \
    OPlusFrameworksResTarget \
    OPlusSettingsProviderResTarget \
    OPlusSettingsResTarget \
    OPlusSystemUIResTarget \
    OPlusWifiResTarget

# Soong namespaces
PRODUCT_SOONG_NAMESPACES += \
    $(LOCAL_PATH)

# Touch features

# Vibrator
PRODUCT_PACKAGES += \
    vendor.qti.hardware.vibrator.service

$(call soong_config_set,qti_vibrator,use_effect_stream,true)
$(call soong_config_set,qti_vibrator,effect_lib,libqtivibratoreffect.oplus.enzo)

# WiFi firmware symlinks
PRODUCT_PACKAGES += \
    firmware_wlan_mac.bin_symlink \
    firmware_WCNSS_qcom_cfg.ini_symlink

# Inherit from the common OEM chipset makefile.
$(call inherit-product, device/oneplus/sm8650-common/common.mk)

# Drop common OnePlus 12 fingerprint TA blobs so enzo's stock uff_spi/uff_jv win PRODUCT_COPY_FILES
PRODUCT_COPY_FILES := $(filter-out \
    vendor/oneplus/sm8650-common/proprietary/odm/vendor/firmware/uff_%, \
    $(PRODUCT_COPY_FILES))

# Inherit from the proprietary files makefile.
$(call inherit-product, vendor/realme/enzo/enzo-vendor.mk)

# BEGIN ENZO_YAAP16_DEVICE_PATCH
# Camera / Binder VM size (YAAP SM8650)
$(call soong_config_set,libbinder,binder_vm_size_4mb,true)

# Display ARR (YAAP 16 native Oplus LTPO rates) + OplusLtpo hardware ADFR
$(call soong_config_set_bool,qtidisplay,bitclk_rate_permissive,true)
$(call soong_config_set,surfaceflinger,arr_use_oplus_ltpo_rates,true)
$(call soong_config_set,surfaceflinger,frame_rate_category_high,120)
$(call soong_config_set,surfaceflinger,frame_rate_category_min,60)
PRODUCT_PACKAGES += \
    OplusLtpo

# Fingerprint UDFPS
$(call soong_config_set_bool,qtidisplay,oplus_udfps,true)

# Sensors Wrapper (YAAP hardware/oplus/sensors/wrapper)
$(call soong_config_set,oplus_sensors,wrapped_lib_name,sensors.qsh.so)
PRODUCT_PACKAGES += \
    vendor.lineage.oplus_als.service \
    sensors.wrapper

# Minimal IOplusProject AIDL service (unblocks BT HAL InitTimeOut)
PRODUCT_PACKAGES += \
    vendor.oplus.hardware.stability.oplus_project-V1-service
# END ENZO_YAAP16_DEVICE_PATCH

# BEGIN ENZO_YAAP16_SENSORS_HALS_CONF
PRODUCT_COPY_FILES += \
    $(LOCAL_PATH)/configs/sensors/hals.conf:$(TARGET_COPY_OUT_VENDOR)/etc/sensors/hals.conf
# END ENZO_YAAP16_SENSORS_HALS_CONF
