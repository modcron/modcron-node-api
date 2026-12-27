// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What the additions of 0.23 do on a host that does not implement them. */
class ReserveToEmitJsonTest {
  private static final String JSON = "[{\"i\":1,\"v\":\"caf\u00e9\"},{\"i\":2,\"v\":\"b\"}]";
  private static final Duration WAIT = Duration.ofSeconds(3);

  /** A host that implements only what every host must. */
  private static final class Plain implements NodeMemory {
    final List<String> asked = new ArrayList<>();

    @Override
    public MemoryLease reserve(long bytes) {
      asked.add(bytes + " now");
      return NodeMemory.UNCOUNTED.reserve(bytes);
    }

    @Override
    public MemoryLease reserve(long bytes, Duration wait) {
      asked.add(bytes + " within " + wait);
      return NodeMemory.UNCOUNTED.reserve(bytes);
    }
  }

  @Test
  void aPlainHostReservesWhatTheTreeTakesInAllFourForms() {
    Plain memory = new Plain();
    byte[] latin1 = JSON.getBytes(StandardCharsets.ISO_8859_1);
    long tree = MemoryEstimate.jsonTree(JSON).orElseThrow();

    memory.reserveToEmitJson(JSON);
    memory.reserveToEmitJson(JSON, WAIT);
    memory.reserveToEmitJson(latin1, StandardCharsets.ISO_8859_1);
    memory.reserveToEmitJson(latin1, StandardCharsets.ISO_8859_1, WAIT);

    assertThat(memory.asked)
        .containsExactly(
            tree + " now", tree + " within PT3S", tree + " now", tree + " within PT3S");
  }

  @Test
  void aTextThatIsNotJsonReservesTheTypicalFigureForItsLength() {
    Plain memory = new Plain();
    String notJson = "{\"a\":1} and more";

    memory.reserveToEmitJson(notJson);
    memory.reserveToEmitJson(notJson.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8);

    String typical = MemoryEstimate.jsonTreeTypical(notJson.length()) + " now";
    assertThat(memory.asked).containsExactly(typical, typical);
  }

  @Test
  void aConnectionLeaseThatCannotSayItsCapacitySaysMinusOne() {
    ConnectionLease lease =
        new ConnectionLease() {
          @Override
          public boolean take(long bytes) {
            return true;
          }

          @Override
          public void give(long bytes) {}

          @Override
          public void close() {}
        };
    assertThat(lease.capacity()).isEqualTo(-1);
  }
}
