// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Cron.check: the scheduler's own parser, in plain words, for a node type's validation. */
class CronTest {
  @Test
  void aValidExpressionHasNoProblems() {
    for (String ok :
        List.of(
            "0 9 * * MON-FRI",
            "*/15 * * * *",
            "0 0 12 1 JAN *",
            "0 0 L * *",
            "0 0 * * 5#2",
            "@daily",
            "0 0 * * SAT-SUN",
            "0 0 29 2 MON")) {
      assertThat(Cron.check(ok)).as(ok).isEmpty();
    }
  }

  @Test
  void aBadExpressionHasOneProblemNamingTheField() {
    assertThat(Cron.check("61 * * * *"))
        .containsExactly("The minute field is not valid: '61' (values go from 0 to 59).");
    assertThat(Cron.check("* *"))
        .containsExactly("A cron expression has five fields, or six with seconds first: '* *'");
    assertThat(Cron.check("")).containsExactly("A cron expression is required.");
    assertThat(Cron.check(null)).containsExactly("A cron expression is required.");
    assertThat(Cron.check("@reboot")).singleElement().asString().contains("Unknown cron macro");
  }

  /** an expression no date matches is refused, not accepted to never run. */
  @Test
  void anExpressionThatCanNeverRunIsRefused() {
    assertThat(Cron.check("0 0 30 2 *"))
        .singleElement()
        .asString()
        .startsWith("The cron expression '0 0 30 2 *' never runs");
    assertThat(Cron.check("0 0 1 * 1#2")).singleElement().asString().contains("never runs");
  }
}
