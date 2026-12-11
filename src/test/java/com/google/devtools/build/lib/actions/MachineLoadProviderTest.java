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
package com.google.devtools.build.lib.actions;

import static com.google.common.truth.Truth.assertThat;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

/** Tests for {@link MachineLoadProvider}. */
@RunWith(JUnit4.class)
public final class MachineLoadProviderTest {

  private static final long GB = 1024L * 1024 * 1024;

  @Test
  public void memoryUsageFromAvailablePercent_issue33256() {
    // 48 GB machine where the kernel reports 53% of memory available (GitHub issue #33256). The
    // free page count alone would have yielded ~48,900 MB of usage.
    long usageMb = MachineLoadProvider.memoryUsageMbFromAvailablePercent(48 * GB, 53);
    assertThat(usageMb).isEqualTo(48 * 1024 * 47 / 100);
    assertThat(usageMb).isLessThan(24 * 1024);
  }

  @Test
  public void memoryUsageFromAvailablePercent_bounds() {
    assertThat(MachineLoadProvider.memoryUsageMbFromAvailablePercent(16 * GB, 100)).isEqualTo(0);
    assertThat(MachineLoadProvider.memoryUsageMbFromAvailablePercent(16 * GB, 0))
        .isEqualTo(16 * 1024);
  }

  @Test
  public void memoryUsageFromAvailablePercent_unknownPercent() {
    assertThat(MachineLoadProvider.memoryUsageMbFromAvailablePercent(16 * GB, -1)).isEqualTo(-1);
    assertThat(MachineLoadProvider.memoryUsageMbFromAvailablePercent(16 * GB, 101)).isEqualTo(-1);
  }

  @Test
  public void currentMemoryUsage_isPlausible() {
    double usageMb = MachineLoadProvider.instance().getCurrentMemoryUsageMb();
    assertThat(usageMb).isAtLeast(0.0);
  }
}
