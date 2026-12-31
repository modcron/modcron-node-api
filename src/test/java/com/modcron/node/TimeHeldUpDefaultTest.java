// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** {@code timeHeldUp()} on a host that does not know it. */
class TimeHeldUpDefaultTest {
  @Test
  void nothingIsHeldUp_whenAskedLaterAndFromAnotherThreadToo() throws Exception {
    NodeHost<?> host =
        Defaults025Test.onlyDefaults(
            NodeHost.class, (p, m, a) -> { throw new AssertionError("asked for " + m.getName()); });
    var heldUp = host.timeHeldUp();
    assertThat(heldUp.get()).isEqualTo(Duration.ZERO);
    Thread.sleep(5);
    assertThat(heldUp.get()).as("later").isEqualTo(Duration.ZERO);
    assertThat(CompletableFuture.supplyAsync(heldUp).get(20, TimeUnit.SECONDS))
        .as("on another thread")
        .isEqualTo(Duration.ZERO);
  }
}
