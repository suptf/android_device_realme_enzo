/*
 * SPDX-FileCopyrightText: 2026 YAAP enzo bringup
 * SPDX-License-Identifier: Apache-2.0
 */

#define LOG_TAG "vendor.oplus.hardware.stability.oplus_project-V1-service"

#include <aidl/vendor/oplus/hardware/stability/oplus_project/BnOplusProject.h>
#include <android-base/file.h>
#include <android-base/logging.h>
#include <android-base/parseint.h>
#include <android-base/strings.h>
#include <android/binder_manager.h>
#include <android/binder_process.h>

#include <string>
#include <vector>

namespace aidl::vendor::oplus::hardware::stability::oplus_project {

namespace {

std::string ReadProcString(const char* path, const char* fallback = "") {
    std::string content;
    if (!::android::base::ReadFileToString(path, &content)) {
        return fallback;
    }
    return ::android::base::Trim(content);
}

int32_t ReadProcInt(const char* path, int32_t fallback = 0) {
    std::string content = ReadProcString(path);
    if (content.empty()) {
        return fallback;
    }
    int32_t value = fallback;
    if (!::android::base::ParseInt(content, &value)) {
        return fallback;
    }
    return value;
}

}  // namespace

class OplusProject : public BnOplusProject {
  public:
    ::ndk::ScopedAStatus get_eng_version(int32_t* _aidl_return) override {
        *_aidl_return = ReadProcInt("/proc/oplusVersion/engVersion", 0);
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_force_reboot(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_ftmmode(int32_t* _aidl_return) override {
        *_aidl_return = 0;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_hungtask(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_mt_gpio(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_ocp(std::string* _aidl_return) override {
        *_aidl_return = ReadProcString("/proc/oplusVersion/ocp", "");
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_opboot(std::string* _aidl_return) override {
        *_aidl_return = ReadProcString("/proc/oplusVersion/oplusBootmode", "0");
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_operator_name(int32_t* _aidl_return) override {
        *_aidl_return = ReadProcInt("/proc/oplusVersion/operatorName", 0);
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_oplusocp_status(int32_t /*pmic_id*/,
                                             std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_opluspoff_reason(int32_t /*pmic_id*/,
                                              std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_opluspon_reason(int32_t /*pmic_id*/,
                                             std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_pcb_version(int32_t* _aidl_return) override {
        *_aidl_return = ReadProcInt("/proc/oplusVersion/pcbVersion", 40);
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_phoenix(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_pmic_info(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_poff_reason(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_pon_reason(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_project(int32_t* _aidl_return) override {
        *_aidl_return = ReadProcInt("/proc/oplusVersion/prjName", 23607);
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_rf_type(int32_t* _aidl_return) override {
        *_aidl_return = ReadProcInt("/proc/oplusVersion/RFType", 0);
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_sau(int32_t* _aidl_return) override {
        *_aidl_return = 0;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_serial_ID(std::string* _aidl_return) override {
        *_aidl_return = ReadProcString("/proc/oplusVersion/serialID", "");
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus get_shutdown_detect(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus is_ufs_devices(bool* _aidl_return) override {
        *_aidl_return = true;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus miscModule2Load(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus miscModuleBlocklist(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus miscReadLinkedModules(std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus readAgingData(int32_t /*type*/,
                                       std::vector<int32_t>* _aidl_return) override {
        _aidl_return->clear();
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus read_theia_node(int32_t /*theia_node_id*/,
                                         std::string* _aidl_return) override {
        *_aidl_return = "";
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus saveAgingData(int32_t /*type*/,
                                       const std::vector<int32_t>& /*saveAgingData*/,
                                       int32_t /*length*/, bool* _aidl_return) override {
        *_aidl_return = false;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus set_opboot(const std::string& /*opboot*/, bool* _aidl_return) override {
        *_aidl_return = false;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus set_phoenix(const std::string& /*monitoring_command*/,
                                     bool* _aidl_return) override {
        *_aidl_return = false;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus set_shutdown_detect(const std::string& /*shutdown_detect_value*/,
                                             bool* _aidl_return) override {
        *_aidl_return = false;
        return ::ndk::ScopedAStatus::ok();
    }
    ::ndk::ScopedAStatus write_theia_node(int32_t /*theia_node_id*/,
                                          const std::string& /*theia_data*/,
                                          bool* _aidl_return) override {
        *_aidl_return = false;
        return ::ndk::ScopedAStatus::ok();
    }
};

}  // namespace aidl::vendor::oplus::hardware::stability::oplus_project

int main() {
    ABinderProcess_setThreadPoolMaxThreadCount(0);
    auto service = ::ndk::SharedRefBase::make<
            ::aidl::vendor::oplus::hardware::stability::oplus_project::OplusProject>();
    const std::string instance =
            std::string(::aidl::vendor::oplus::hardware::stability::oplus_project::IOplusProject::
                                descriptor) +
            "/default";
    binder_status_t status =
            AServiceManager_addService(service->asBinder().get(), instance.c_str());
    CHECK_EQ(status, STATUS_OK) << "Failed to register " << instance;
    LOG(INFO) << "Registered " << instance;
    ABinderProcess_joinThreadPool();
    return EXIT_FAILURE;  // Should not reach here
}
