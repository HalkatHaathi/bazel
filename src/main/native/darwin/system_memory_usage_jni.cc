// Copyright 2026 The Bazel Authors. All rights reserved.
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//    http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.

#include <jni.h>
#include <sys/sysctl.h>
#include <sys/types.h>

#include "src/main/cpp/util/logging.h"

namespace blaze_jni {

// Returns the percentage (0-100) of physical memory that the kernel considers
// available, i.e. that can be handed out without paging: free, inactive,
// purgeable and speculative pages. This is the value that `memory_pressure`
// reports as "System-wide memory free percentage". Returns -1 on failure.
extern "C" JNIEXPORT jint JNICALL
Java_com_google_devtools_build_lib_actions_MachineLoadProvider_getMemoryAvailablePercentNative(
    JNIEnv*, jclass) {
  int level = 0;
  size_t len = sizeof(level);
  if (sysctlbyname("kern.memorystatus_level", &level, &len, nullptr, 0) != 0 ||
      len != sizeof(level)) {
    BAZEL_LOG(WARNING) << "failed to read sysctl kern.memorystatus_level";
    return -1;
  }
  if (level < 0 || level > 100) {
    return -1;
  }
  return level;
}

}  // namespace blaze_jni
