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
  void manyMessagesSentAsRoomAllowsAreMarkedSoAndStaySoWhenMoreIsAdded() {
    Outputs o = Outputs.toAllAsRoomAllows("out", List.of(m, m, m));
    assertThat(o.isAsRoomAllows()).isTrue();
    assertThat(o.emissions())
        .extracting(Outputs.Emission::output)
        .containsExactly("out", "out", "out");
    assertThat(o.and("done", m).isAsRoomAllows()).isTrue();
    assertThat(o.andNotYet(m, null).isAsRoomAllows()).isTrue();
    assertThat(Outputs.toAll("out", List.of(m)).isAsRoomAllows()).isFalse();
    // it cannot also be all or nothing as a whole, nor carry a stream
    assertThatThrownBy(o::allOrNothing)
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("cannot also be all or nothing as one");
    assertThatThrownBy(() -> o.andStream("s", m, null, (StreamWriter) w -> {}))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("given a stream");
  }

  @Test
  void messagesToSeveralOutputsSentAsRoomAllowsKeepTheirOrder() {
    Outputs o =
        Outputs.toAllAsRoomAllows(
            List.of(
                new Outputs.Emission("a", m),
                new Outputs.Emission("b", m),
                new Outputs.Emission("a", m)));
    assertThat(o.isAsRoomAllows()).isTrue();
    assertThat(o.emissions()).extracting(Outputs.Emission::output).containsExactly("a", "b", "a");
  }

  @Test
  void errorCarriesNothingElse() {
    Outputs e = Outputs.error(m, "bad");
    assertThat(e.isError()).isTrue();
    assertThat(e.errorWhat()).isEqualTo("bad");
    assertThatThrownBy(() -> e.and("a", m)).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void anErrorMayCarryDetailsAsAJsonObjectAndAnEmptyOneIsNone() {
    var d = JsonNodeFactory.instance.objectNode().put("bytes", 812);
    Outputs e = Outputs.error(m, "broke off", d);
    assertThat(e.isError()).isTrue();
    assertThat(e.errorDetails()).isEqualTo(d);
    assertThat(Outputs.error(m, "x").errorDetails()).isNull();
    assertThat(Outputs.error(m, "x", JsonNodeFactory.instance.objectNode()).errorDetails())
        .isNull();
    assertThatThrownBy(() -> Outputs.error(m, "x", JsonNodeFactory.instance.textNode("no")))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void anErrorRecordWithoutDetailsIsAsBefore() {
    var r = new ErrorRecord("n", "N", "bad", false, java.time.Instant.EPOCH);
    assertThat(r.details()).isNull();
    assertThat(r).isEqualTo(new ErrorRecord("n", "N", "bad", false, java.time.Instant.EPOCH, null));
  }
}
