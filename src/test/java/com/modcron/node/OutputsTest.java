// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.JsonNodeFactory;

class OutputsTest {
  final Message m =
      new TestMessage(JsonNodeFactory.instance.objectNode(), Set.of(), 5, List.of(), null);

  @Test
  void collectsEmissions() {
    Outputs o = Outputs.to("a", m).and("b", m).and("a", m);
    assertThat(o.emissions()).extracting(Outputs.Emission::output).containsExactly("a", "b", "a");
    assertThat(o.isError()).isFalse();
    assertThat(Outputs.none().emissions()).isEmpty();
  }

  @Test
  void errorCarriesNothingElse() {
    Outputs e = Outputs.error(m, "bad");
    assertThat(e.isError()).isTrue();
    assertThat(e.errorWhat()).isEqualTo("bad");
    assertThatThrownBy(() -> e.and("a", m)).isInstanceOf(IllegalStateException.class);
  }
}
