// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

/** {@link WebSocketConnection#close(int, String)}, since 0.3. */
class WebSocketCloseTest {

  @Test
  void theCodesAllowedAndTheReasonCutTo123Utf8BytesOnWholeCharacters() {
    assertThat(WebSocketConnection.closeReason(1000, null)).isEmpty();
    assertThat(WebSocketConnection.closeReason(1013, "busy")).isEqualTo("busy");
    assertThat(WebSocketConnection.closeReason(3000, "a")).isEqualTo("a");
    assertThat(WebSocketConnection.closeReason(4999, "a")).isEqualTo("a");
    // since 0.22: the codes a node may send for what it was sent (RFC 6455, 7.4.1)
    for (int ok : new int[] {1003, 1007, 1008, 1009, 1011})
      assertThat(WebSocketConnection.closeReason(ok, "r")).as("code %d", ok).isEqualTo("r");
    for (int bad :
        new int[] {0, 999, 1001, 1002, 1004, 1005, 1006, 1010, 1012, 1014, 1015, 2999, 5000, 4013})
      assertThatThrownBy(() -> WebSocketConnection.closeReason(bad, "x"))
          .as("code %d", bad)
          .isInstanceOf(IllegalArgumentException.class);
    String cut = WebSocketConnection.closeReason(1013, "é".repeat(100)); // 2 bytes each
    assertThat(cut).isEqualTo("é".repeat(61));
    assertThat(cut.getBytes(StandardCharsets.UTF_8)).hasSize(122);
    String emoji = WebSocketConnection.closeReason(1013, "😀".repeat(40)); // 4 bytes each
    assertThat(emoji).isEqualTo("😀".repeat(30));
  }

  @Test
  void aConnectionWrittenBeforeItClosesNormallyThroughTheDefault() {
    AtomicInteger closed = new AtomicInteger();
    WebSocketConnection old =
        new WebSocketConnection() {
          @Override
          public String id() {
            return "c";
          }

          @Override
          public String path() {
            return "/x";
          }

          @Override
          public Map<String, String> query() {
            return Map.of();
          }

          @Override
          public Map<String, List<String>> headers() {
            return Map.of();
          }

          @Override
          public boolean isOpen() {
            return true;
          }

          @Override
          public boolean send(String text) {
            return true;
          }

          @Override
          public boolean send(byte[] data) {
            return true;
          }

          @Override
          public void close() {
            closed.incrementAndGet();
          }
        };
    old.close(1013, "busy");
    assertThat(closed).hasValue(1);
    assertThatThrownBy(() -> old.close(1006, "x")).isInstanceOf(IllegalArgumentException.class);
    assertThat(closed).hasValue(1);
  }
}
