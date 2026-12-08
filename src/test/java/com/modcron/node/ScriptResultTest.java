// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class ScriptResultTest {

  static ScriptResult result(String out, String err) {
    return new ScriptResult(
        0,
        out.getBytes(StandardCharsets.UTF_8),
        err.getBytes(StandardCharsets.UTF_8),
        false,
        false,
        Duration.ofMillis(50));
  }

  @Test
  void twoResultsWithTheSameOutputAreEqual() {
    // a record of byte[] compared the arrays by identity, so a node's test
    // asserting the result it expects could never pass
    assertThat(result("hello\n", "")).isEqualTo(result("hello\n", ""));
    assertThat(result("hello\n", "").hashCode()).isEqualTo(result("hello\n", "").hashCode());
    assertThat(result("hello\n", "")).isNotEqualTo(result("hello!\n", ""));
    assertThat(result("hello\n", "")).isNotEqualTo(result("hello\n", "x"));
  }

  @Test
  void itsTextGivesSizesNeverTheOutput() {
    // a result may be logged; what the script wrote (a token, say) must not be
    String s = result("secret-token-123", "oops").toString();
    assertThat(s).contains("stdout=16 bytes").contains("stderr=4 bytes").contains("exitCode=0");
    assertThat(s).doesNotContain("secret-token-123").doesNotContain("oops");
  }
}
