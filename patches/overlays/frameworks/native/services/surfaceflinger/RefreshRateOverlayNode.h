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

#pragma once

#include <condition_variable>
#include <functional>
#include <memory>
#include <mutex>
#include <optional>
#include <string>
#include <thread>

#include <scheduler/Fps.h>

namespace android {

class RefreshRateOverlayNode {
public:
    using Callback = std::function<void(Fps)>;

    static std::unique_ptr<RefreshRateOverlayNode> create();

    ~RefreshRateOverlayNode();

    void start(Callback callback);
    void stop();

private:
    explicit RefreshRateOverlayNode(std::string path);

    void loop();
    std::optional<int> read() const;
    void write(const char* value) const;

    const std::string mPath;
    std::mutex mMutex;
    std::condition_variable mCondition;
    bool mStopRequested = false;
    Callback mCallback;
    std::thread mThread;
};

} // namespace android
