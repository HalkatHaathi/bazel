// Copyright 2024 The Bazel Authors. All rights reserved.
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
package com.google.devtools.build.lib.actions;

import com.google.common.annotations.VisibleForTesting;
import com.google.devtools.build.lib.jni.JniLoader;
import com.google.devtools.build.lib.unix.ProcMeminfoParser;
import com.google.devtools.build.lib.util.OS;
import com.sun.management.OperatingSystemMXBean;
import java.io.IOException;
import java.lang.management.ManagementFactory;

/** A provider that collects the load of a machine for the resource manager. */
public class MachineLoadProvider {

  // Operating system bean used to collect statistic about CPU load of system.
  private static final OperatingSystemMXBean osBean =
      (OperatingSystemMXBean) ManagementFactory.getOperatingSystemMXBean();

  private static class Singleton {
    static final MachineLoadProvider instance = new MachineLoadProvider();
  }

  /** Returns singleton instance of the machine load provider. */
  public static MachineLoadProvider instance() {
    return Singleton.instance;
  }

  private MachineLoadProvider() {}

  /** Returns "recent" CPU load of the machine as number between 0 and number of cores. */
  public double getCurrentCpuUsage() {
    double cpuLoad = osBean.getCpuLoad();
    int numProcessors = Runtime.getRuntime().availableProcessors();
    return cpuLoad * numProcessors;
  }

  /** Returns current memory usage of the machine in MB. */
  public double getCurrentMemoryUsageMb() {
    long systemMemoryUsageMb = -1;
    if (OS.getCurrent() == OS.LINUX) {
      // On Linux we get a better estimate by using /proc/meminfo. See
      // https://www.linuxatemyram.com/ for more info on buffer caches.
      try {
        ProcMeminfoParser procMeminfoParser = new ProcMeminfoParser("/proc/meminfo");
        systemMemoryUsageMb =
            (procMeminfoParser.getTotalKb() - procMeminfoParser.getFreeRamKb()) / 1024;
      } catch (IOException e) {
        // Silently ignore and fallback.
      }
    }
    if (OS.getCurrent() == OS.DARWIN) {
      // On macOS the OS bean only reports pages that nothing uses. That stays close to zero because
      // the kernel keeps reclaimable memory (inactive, purgeable and speculative pages) around.
      // Ask the kernel which share of memory is actually available instead.
      systemMemoryUsageMb =
          memoryUsageMbFromAvailablePercent(
              osBean.getTotalMemorySize(), getMemoryAvailablePercentOnMacOs());
    }
    if (systemMemoryUsageMb < 0) {
      // In case we aren't running on Linux or macOS, or reading the memory statistics failed, fall
      // back to the OS bean.
      systemMemoryUsageMb =
          (osBean.getTotalMemorySize() - osBean.getFreeMemorySize()) / (1024 * 1024);
    }
    return systemMemoryUsageMb;
  }

  /**
   * Computes the memory usage in MB from the total physical memory and the percentage of it that is
   * available (free or reclaimable). Returns -1 if the percentage is unknown or invalid.
   */
  @VisibleForTesting
  static long memoryUsageMbFromAvailablePercent(long totalMemoryBytes, int availablePercent) {
    if (availablePercent < 0 || availablePercent > 100 || totalMemoryBytes < 0) {
      return -1;
    }
    long totalMb = totalMemoryBytes / (1024 * 1024);
    return totalMb * (100 - availablePercent) / 100;
  }

  /** Returns the percentage of memory the kernel reports as available, or -1 if unknown. */
  private static int getMemoryAvailablePercentOnMacOs() {
    try {
      JniLoader.loadJni();
      if (JniLoader.getJniLoadError() != null) {
        return -1;
      }
      return getMemoryAvailablePercentNative();
    } catch (UnsatisfiedLinkError e) {
      return -1;
    }
  }

  /**
   * Returns the share (0-100) of physical memory the macOS kernel considers available, as reported
   * by the sysctl {@code kern.memorystatus_level}, or -1 on failure.
   */
  private static native int getMemoryAvailablePercentNative();
}
