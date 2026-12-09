// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class FactsTest {
  @Test
  void factsAreValuesAndTheThreeCasesStayApart() {
    assertThat(Fact.addsTag("end-of-stream")).isEqualTo(Fact.addsTag("end-of-stream"));
    assertThat(Fact.addsTag("a")).isNotEqualTo(Fact.needsTag("a"));
    assertThat(Fact.addsTag("a").tag()).isEqualTo("a");
    assertThat(Fact.needsOrder().tag()).isNull();
    assertThat(Fact.needsOrder().name()).isEqualTo("needs-order");
    assertThatThrownBy(() -> Fact.addsTag(" ")).isInstanceOf(IllegalArgumentException.class);

    Facts some = Facts.of(Fact.addsTag("end-of-stream"), Fact.callsOut());
    assertThat(some.has(Fact.addsTag("end-of-stream"))).isTrue();
    assertThat(some.has(Fact.needsOrder())).isFalse();
    assertThat(some.isScript()).isFalse();
    assertThat(Facts.of()).isSameAs(Facts.none());
    assertThat(Facts.none().isScript()).isFalse();
    assertThat(Facts.script().isScript()).isTrue();
    assertThat(Facts.script()).isNotEqualTo(Facts.none());
  }
}
