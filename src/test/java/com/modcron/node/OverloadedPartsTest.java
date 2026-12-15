// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OverloadedPartsTest {
  @Test
  void aRefusalThatDoesNotSayItsPartsIsAllFact() {
    var o = new Overloaded("No room.");
    assertThat(o.getMessage()).isEqualTo("No room.");
    assertThat(o.fact()).isEqualTo("No room.");
    assertThat(o.advice()).isEmpty();
  }

  @Test
  void aRefusalInTwoPartsKeepsTheMessageAsItWasGiven() {
    var o = new Overloaded("It asked for 4 MB. Try again later.", "It asked for 4 MB.", "Try again later.");
    assertThat(o.getMessage()).isEqualTo("It asked for 4 MB. Try again later.");
    assertThat(o.fact()).isEqualTo("It asked for 4 MB.");
    assertThat(o.advice()).isEqualTo("Try again later.");
  }

  @Test
  void adviceMayBeEmptyAndNullsDoNotLeak() {
    var o = new Overloaded("Full.", "Full.", "");
    assertThat(o.advice()).isEmpty();
    var n = new Overloaded("Full.", null, null);
    assertThat(n.fact()).isEqualTo("Full.");
    assertThat(n.advice()).isEmpty();
  }
}
