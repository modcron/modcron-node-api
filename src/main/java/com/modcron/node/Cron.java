// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import com.modcron.node.internal.CronSchedule;
import java.util.List;

/**
 * Cron expressions as the engine's scheduler takes them (see {@code docs/cron.md}): five
 * fields, or six with seconds first, or a macro such as {@code @daily}.
 */
public final class Cron {
  private Cron() {}

  /**
   * What is wrong with a cron expression, in plain words for the person who wrote it; empty if the
   * scheduler takes it. Refuses an expression that is not valid, and one that can never run (no
   * date matches it, such as {@code 0 0 30 2 *}). The same code the scheduler runs when a trigger
   * registers the expression, so what passes here starts there. A pure function, fast (a few
   * milliseconds at most): call it from a node type's {@code validate}.
   */
  public static List<String> check(String expression) {
    try {
      CronSchedule.parse(expression);
      return List.of();
    } catch (IllegalArgumentException e) {
      return List.of(e.getMessage());
    }
  }
}
