/*
 * Copyright 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

#undef LOG_TAG
#define LOG_TAG "RefreshRateOverlayNode"

#include "RefreshRateOverlayNode.h"

#include <pthread.h>
#include <unistd.h>

#include <chrono>
#include <utility>

#include <android-base/file.h>
#include <android-base/parseint.h>
#include <android-base/properties.h>
#include <android-base/strings.h>
#include <log/log.h>

namespace android {

namespace {

constexpr const char* kNodeProperty = "ro.surface_flinger.refresh_rate_overlay_node";
constexpr auto kPollInterval = std::chrono::milliseconds(500);

} // namespace

std::unique_ptr<RefreshRateOverlayNode> RefreshRateOverlayNode::create() {
    std::string path = base::GetProperty(kNodeProperty, "");
    if (path.empty()) {
        return nullptr;
    }
    if (access(path.c_str(), R_OK | W_OK) != 0) {
        ALOGW("Refresh rate overlay node %s is not accessible (R/W); ignoring", path.c_str());
        return nullptr;
    }
    return std::unique_ptr<RefreshRateOverlayNode>(new RefreshRateOverlayNode(std::move(path)));
}

RefreshRateOverlayNode::RefreshRateOverlayNode(std::string path) : mPath(std::move(path)) {}

RefreshRateOverlayNode::~RefreshRateOverlayNode() {
    stop();
}

void RefreshRateOverlayNode::start(Callback callback) {
    stop();
    {
        std::lock_guard<std::mutex> lock(mMutex);
        mStopRequested = false;
        mCallback = std::move(callback);
    }
    mThread = std::thread([this] {
        pthread_setname_np(pthread_self(), "RRONodePoll");
        loop();
    });
}

void RefreshRateOverlayNode::stop() {
    {
        std::lock_guard<std::mutex> lock(mMutex);
        mStopRequested = true;
    }
    mCondition.notify_all();
    if (mThread.joinable()) {
        mThread.join();
    }
    std::lock_guard<std::mutex> lock(mMutex);
    mCallback = nullptr;
}

void RefreshRateOverlayNode::loop() {
    write("1");

    std::optional<int> last;
    while (true) {
        const auto value = read();
        if (value && *value > 0 && value != last) {
            last = value;
            Callback cb;
            {
                std::lock_guard<std::mutex> lock(mMutex);
                if (mStopRequested) break;
                cb = mCallback;
            }
            if (cb) {
                cb(Fps::fromValue(static_cast<float>(*value)));
            }
        }

        std::unique_lock<std::mutex> lock(mMutex);
        if (mCondition.wait_for(lock, kPollInterval, [this] { return mStopRequested; })) {
            break;
        }
    }

    write("0");
}

std::optional<int> RefreshRateOverlayNode::read() const {
    std::string content;
    int value = 0;
    if (!base::ReadFileToString(mPath, &content) ||
        !base::ParseInt(base::Trim(content), &value)) {
        return std::nullopt;
    }
    return value;
}

void RefreshRateOverlayNode::write(const char* value) const {
    if (!base::WriteStringToFile(value, mPath)) {
        ALOGW("Failed to write '%s' to %s", value, mPath.c_str());
    }
}

} // namespace android
