// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.function.Consumer;

/**
 * The engine-provided scheduler for triggers. Plugins never run their own clocks.
 *
 * <p>Intervals count elapsed time, so a change of the wall clock does not move them. Cron schedules
 * are computed on the wall clock, which the scheduler reads again at least once a minute: a run is
 * identified by its scheduled time and runs never twice for the same scheduled time, unless the
 * clock itself was corrected by more than three hours (the engine then says so once, as an event),
 * a step or slew of the clock cannot fire it twice or make it more than a minute late, and daylight
 * saving follows cron's usual rule (a local time skipped when the clocks go forward runs once, just
 * after the jump; a local time repeated when they go back runs once, the first time; for a schedule
 * with fixed seconds, minute and hour). A trigger that wants this to hold across restarts keeps the
 * scheduled time of its last run (in node context, say) and gives it back at start.
 * A server start and a deploy use {@code lastRun} as given; an enable starts the trigger again but
 * never with a run due at once.
 */
public interface ScheduleSource {
  /** Ticks at a fixed interval, the first one interval from now. */
  Registration every(Duration interval, Consumer<ScheduledRun> tick);

  /**
   * Ticks at a fixed interval counted from the last run: the first tick one interval after {@code
   * lastRun}, at once if that has passed (its {@code scheduledAt} is then when it fell due), and
   * never later than one interval from now. A null {@code lastRun} is {@link #every(Duration,
   * Consumer)}.
   *
   * <p>After an enable (of a disabled trigger, or of one that safe start held), no tick is due at
   * once: the first is the next time on the schedule that follows {@code lastRun} by whole
   * intervals, never later than one interval from now. A trigger that must run as soon as it starts
   * runs once in its own {@code start()}.
   */
  default Registration every(Duration interval, Instant lastRun, Consumer<ScheduledRun> tick) {
    if (lastRun == null) {
      return every(interval, tick);
    }
    throw new UnsupportedOperationException("This host cannot count from a last run");
  }

  /**
   * Ticks on a cron expression: five fields, or six with seconds first. A null {@code zone} is the
   * server's default time zone (UTC unless the server sets one).
   */
  Registration cron(String expression, ZoneId zone, Consumer<ScheduledRun> tick);

  /**
   * Ticks on a cron expression, never at or before {@code lastRun} (the scheduled time of the last
   * run the trigger saw, or null). With {@code runMissed}, if a scheduled time fell after {@code
   * lastRun} and up to now (the server was down, say), the latest such time runs once, at once.
   *
   * <p>After an enable (of a disabled trigger, or of one that safe start held), {@code lastRun} and
   * {@code runMissed} are not used: the first run is the next scheduled time.
   */
  default Registration cron(
      String expression,
      ZoneId zone,
      Instant lastRun,
      boolean runMissed,
      Consumer<ScheduledRun> tick) {
    if (lastRun == null) {
      return cron(expression, zone, tick);
    }
    throw new UnsupportedOperationException("This host cannot count from a last run");
  }
}
