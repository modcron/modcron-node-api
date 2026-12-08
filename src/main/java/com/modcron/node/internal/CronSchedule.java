// SPDX-License-Identifier: Apache-2.0
package com.modcron.node.internal;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.time.zone.ZoneOffsetTransition;
import java.time.zone.ZoneRules;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * <b>Not part of the Node API:</b> the one cron parser, here so that {@link com.modcron.node.Cron}
 * (for a node type's validation) and the engine's scheduler (at start) run the same code. Plugins
 * use {@link com.modcron.node.Cron#check}; this class may change without notice.
 *
 * <p>A parsed cron expression: five fields (minute hour day-of-month month day-of-week), or six
 * with seconds first, or a macro ({@code @yearly}, {@code @annually}, {@code @monthly},
 * {@code @weekly}, {@code @daily}, {@code @midnight}, {@code @hourly}). Each field takes {@code *},
 * {@code ?}, values, ranges {@code a-b}, steps {@code * /n} and {@code a-b/n} and {@code a/n}, and
 * lists; months and days of the week also by name ({@code JAN}, {@code MON}); Sunday is 0 or 7. The
 * day of the month also takes {@code L} (the last day), {@code L-n} (n days before it), {@code nW}
 * (the weekday nearest day n, in the same month) and {@code LW} (the last weekday); the day of the
 * week {@code dL} (the last such day of the month) and {@code d#n} (the n-th such day). When both
 * day fields are restricted, a day must match both. A step from {@code *} in the day of the week
 * counts from Monday ({@code *}{@code /2} is Monday, Wednesday, Friday, Sunday); Sunday ({@code
 * SUN} or 7) starting a range is 0, so {@code SUN-WED} and {@code FRI-SUN} are both ranges. These
 * are the rules of Spring's cron expressions, which the server used before 0.3.0, except that a
 * day-of-month rule never leaves its month: Spring skips a month where nW would leave it (28W in a
 * February whose 28th is a Sunday is the 26th here), and L-n is never before the 1st. The engine
 * has a parser of its own because it has no Spring and the test harness needs a real cron. The
 * whole dialect, with its limits: {@code docs/cron.md}.
 *
 * <p><b>Clock changes</b> follow cron's usual rule, for a time zone with daylight saving: a local
 * time that does not exist on a day (skipped when the clocks go forward) runs once, just after the
 * jump; a local time that occurs twice (when the clocks go back) runs once, the first time. That
 * applies to an expression whose seconds, minute and hour fields are all fixed (none starts with
 * {@code *} or {@code ?}), as a daily job is. An expression with {@code *} in one of them runs by
 * the clock on the wall as it is: in the skipped hour nothing, in the repeated hour both times.
 */
public final class CronSchedule {
  private static final int YEARS_AHEAD = 400;

  /** Where the check for an expression that never runs starts: 400 years from it cover all. */
  private static final LocalDateTime NEVER_FROM = LocalDateTime.of(1999, 12, 31, 23, 59, 59);

  private static final String[] FIELD_NAMES = {
    "second", "minute", "hour", "day of month", "month", "day of week"
  };
  private static final String MONTHS = "JAN FEB MAR APR MAY JUN JUL AUG SEP OCT NOV DEC";
  private static final String DAYS = "SUN MON TUE WED THU FRI SAT";

  private final String expression;
  private final BitSet seconds;
  private final BitSet minutes;
  private final BitSet hours;
  private final BitSet months;
  private final Predicate<LocalDate> dayOfMonth;
  private final Predicate<LocalDate> dayOfWeek;
  private final boolean fixedTime;

  private CronSchedule(String expression, String[] f) {
    this.expression = expression;
    seconds = bits(f[0], 0, 0, 59);
    minutes = bits(f[1], 1, 0, 59);
    hours = bits(f[2], 2, 0, 23);
    months = bits(f[4], 4, 1, 12);
    dayOfMonth = dayOfMonth(f[3]);
    dayOfWeek = dayOfWeek(f[5]);
    fixedTime = !(wild(f[0]) || wild(f[1]) || wild(f[2]));
  }

  /**
   * Parses an expression.
   *
   * @throws IllegalArgumentException with a message for a person if it is not valid or never runs
   *     (no date in the calendar matches it)
   */
  public static CronSchedule parse(String expression) {
    if (expression == null || expression.isBlank()) {
      throw new IllegalArgumentException("A cron expression is required.");
    }
    String e = expression.strip();
    String macro =
        switch (e.toLowerCase(Locale.ROOT)) {
          case "@yearly", "@annually" -> "0 0 0 1 1 *";
          case "@monthly" -> "0 0 0 1 * *";
          case "@weekly" -> "0 0 0 * * 0";
          case "@daily", "@midnight" -> "0 0 0 * * *";
          case "@hourly" -> "0 0 * * * *";
          default -> null;
        };
    if (macro == null && e.startsWith("@")) {
      throw new IllegalArgumentException(
          "Unknown cron macro '"
              + e
              + "': use @yearly, @annually, @monthly, @weekly, @daily, @midnight or @hourly.");
    }
    String[] f = (macro != null ? macro : e).split("\\s+");
    if (f.length == 5) {
      String[] six = new String[6];
      six[0] = "0";
      System.arraycopy(f, 0, six, 1, 5);
      f = six;
    } else if (f.length != 6) {
      throw new IllegalArgumentException(
          "A cron expression has five fields, or six with seconds first: '" + expression + "'");
    }
    CronSchedule c = new CronSchedule(e, f);
    // The calendar (leap years and weekdays alike) repeats every 400 years, and nextMatch looks
    // YEARS_AHEAD (400) years ahead: no match from any start means no match ever. A few ms at most.
    if (c.nextMatch(NEVER_FROM) == null) {
      throw new IllegalArgumentException(
          "The cron expression '"
              + e
              + "' never runs: no date matches it (such as 30 February, or a day of the month"
              + " together with a day of the week it never falls on).");
    }
    return c;
  }

  /** The expression as given (trimmed). */
  public String expression() {
    return expression;
  }

  /**
   * True if the seconds, minute and hour fields are all fixed (none starts with {@code *} or {@code
   * ?}): such a schedule follows cron's rule for clock changes.
   */
  public boolean fixedTime() {
    return fixedTime;
  }

  /** The first local time strictly after {@code after} that matches, or null if none does. */
  public LocalDateTime nextMatch(LocalDateTime after) {
    LocalDateTime t = after.withNano(0).plusSeconds(1);
    int lastYear = after.getYear() + YEARS_AHEAD;
    while (t.getYear() <= lastYear) {
      if (!months.get(t.getMonthValue())) {
        int m = months.nextSetBit(t.getMonthValue() + 1);
        t =
            m < 0
                ? LocalDateTime.of(t.getYear() + 1, 1, 1, 0, 0)
                : LocalDateTime.of(t.getYear(), m, 1, 0, 0);
        continue;
      }
      LocalDate d = t.toLocalDate();
      if (!(dayOfMonth.test(d) && dayOfWeek.test(d))) {
        t = d.plusDays(1).atStartOfDay();
        continue;
      }
      if (!hours.get(t.getHour())) {
        int h = hours.nextSetBit(t.getHour() + 1);
        t = h < 0 ? d.plusDays(1).atStartOfDay() : d.atTime(h, 0);
        continue;
      }
      if (!minutes.get(t.getMinute())) {
        int m = minutes.nextSetBit(t.getMinute() + 1);
        t = m < 0 ? t.withMinute(0).withSecond(0).plusHours(1) : t.withMinute(m).withSecond(0);
        continue;
      }
      if (!seconds.get(t.getSecond())) {
        int s = seconds.nextSetBit(t.getSecond() + 1);
        t = s < 0 ? t.withSecond(0).plusMinutes(1) : t.withSecond(s);
        continue;
      }
      return t;
    }
    return null;
  }

  /**
   * The first scheduled time strictly after {@code after} in {@code zone}, with cron's rule for
   * clock changes (see the class comment), or null if there is none.
   */
  public Instant next(Instant after, ZoneId zone) {
    ZoneRules rules = zone.getRules();
    // Start from the earliest local reading of `after`: inside a repeated hour, its second
    // occurrence may still be ahead.
    LocalDateTime local = LocalDateTime.ofInstant(after, rules.getOffset(after));
    List<ZoneOffset> valid = rules.getValidOffsets(local);
    if (valid.size() > 1) {
      // The smallest offset gives the earliest local time.
      ZoneOffset smallest =
          valid.stream().min(Comparator.comparingInt(ZoneOffset::getTotalSeconds)).orElseThrow();
      local = LocalDateTime.ofInstant(after, smallest);
    }
    LocalDateTime candidate = nextMatch(local.minusSeconds(1));
    while (candidate != null) {
      for (Instant i : instants(candidate, rules)) {
        if (i.isAfter(after)) {
          return i;
        }
      }
      candidate = nextMatch(candidate);
    }
    return null;
  }

  /** The instants a matching local time runs at, in order (none, one or two). */
  private List<Instant> instants(LocalDateTime local, ZoneRules rules) {
    List<ZoneOffset> valid = rules.getValidOffsets(local);
    if (valid.size() == 1) {
      return List.of(local.toInstant(valid.getFirst()));
    }
    if (valid.isEmpty()) {
      // Skipped when the clocks went forward: a fixed time runs once, just after the jump.
      ZoneOffsetTransition gap = rules.getTransition(local);
      return fixedTime && gap != null ? List.of(gap.getInstant()) : List.of();
    }
    List<Instant> both = new ArrayList<>();
    for (ZoneOffset o : valid) {
      both.add(local.toInstant(o));
    }
    both.sort(Comparator.naturalOrder());
    // Repeated when the clocks went back: a fixed time runs once, the first time.
    return fixedTime ? List.of(both.getFirst()) : both;
  }

  private static boolean wild(String field) {
    return field.startsWith("*") || field.startsWith("?");
  }

  private static BitSet bits(String field, int kind, int min, int max) {
    BitSet b = new BitSet(max + 1);
    for (String part : field.split(",", -1)) {
      int step = 1;
      String range = part;
      int slash = part.indexOf('/');
      if (slash >= 0) {
        step = number(part.substring(slash + 1), kind, part);
        if (step < 1) {
          throw bad(kind, field, "the step must be a positive number");
        }
        range = part.substring(0, slash);
      }
      int from;
      int to;
      if (range.equals("*") || range.equals("?")) {
        from = min;
        to = max;
      } else {
        String[] ends = range.split("-", -1);
        if (ends.length > 2) {
          throw bad(kind, field, "too many '-'");
        }
        from = value(ends[0], kind, field);
        to = ends.length == 2 ? value(ends[1], kind, field) : slash >= 0 ? max : from;
        if (kind == 5 && ends.length == 2 && from == 7 && to != 7) {
          // Sunday (7 or SUN) starting a range is 0, so SUN-SAT and 7-3 are ranges (as Spring's).
          from = 0;
        } else if (kind == 5 && ends.length == 2 && to == 0 && from > 0) {
          // Sunday as 0 ending a range is 7, so 5-0 is Friday to Sunday, as FRI-SUN is (Spring
          // refuses 5-0, so this only accepts more).
          to = 7;
        }
      }
      if (from < min || from > max || to < min || to > max) {
        throw bad(kind, field, "values go from " + min + " to " + max);
      }
      if (from > to) {
        throw bad(kind, field, "a range goes from low to high");
      }
      for (int i = from; i <= to; i += step) {
        b.set(i);
      }
    }
    return b;
  }

  private Predicate<LocalDate> dayOfMonth(String field) {
    Predicate<LocalDate> any = null;
    for (String part : field.split(",", -1)) {
      String p = part.toUpperCase(Locale.ROOT);
      Predicate<LocalDate> one;
      if (p.equals("*") || p.equals("?")) {
        return d -> true;
      } else if (p.equals("L")) {
        one = d -> d.getDayOfMonth() == d.lengthOfMonth();
      } else if (p.startsWith("L-")) {
        int n = number(p.substring(2), 3, field);
        if (n < 0 || n > 30) {
          throw bad(3, field, "L-n takes n from 0 to 30");
        }
        one = d -> d.getDayOfMonth() == Math.max(1, d.lengthOfMonth() - n);
      } else if (p.equals("LW")) {
        one = d -> d.equals(nearestWeekday(d.with(TemporalAdjusters.lastDayOfMonth())));
      } else if (p.endsWith("W")) {
        int n = number(p.substring(0, p.length() - 1), 3, field);
        if (n < 1 || n > 31) {
          throw bad(3, field, "values go from 1 to 31");
        }
        one = d -> n <= d.lengthOfMonth() && d.equals(nearestWeekday(d.withDayOfMonth(n)));
      } else {
        BitSet b = bits(part, 3, 1, 31);
        one = d -> b.get(d.getDayOfMonth());
      }
      any = any == null ? one : any.or(one);
    }
    return any;
  }

  /** The weekday nearest {@code d}, in the same month. */
  private static LocalDate nearestWeekday(LocalDate d) {
    return switch (d.getDayOfWeek()) {
      case SATURDAY -> d.getDayOfMonth() == 1 ? d.plusDays(2) : d.minusDays(1);
      case SUNDAY -> d.getDayOfMonth() == d.lengthOfMonth() ? d.minusDays(2) : d.plusDays(1);
      default -> d;
    };
  }

  private Predicate<LocalDate> dayOfWeek(String field) {
    Predicate<LocalDate> any = null;
    for (String part : field.split(",", -1)) {
      String p = part.toUpperCase(Locale.ROOT);
      Predicate<LocalDate> one;
      if (p.equals("*") || p.equals("?")) {
        return d -> true;
      } else if (p.length() > 1 && p.endsWith("L")) {
        DayOfWeek day = day(value(p.substring(0, p.length() - 1), 5, field));
        one = d -> d.getDayOfWeek() == day && d.plusWeeks(1).getMonth() != d.getMonth();
      } else if (p.contains("#")) {
        String[] dn = p.split("#", -1);
        DayOfWeek day = day(value(dn[0], 5, field));
        int n = number(dn[1], 5, field);
        if (n < 1 || n > 5) {
          throw bad(5, field, "d#n takes n from 1 to 5");
        }
        one = d -> d.getDayOfWeek() == day && (d.getDayOfMonth() - 1) / 7 + 1 == n;
      } else {
        // A step from * counts from Monday (1 to 7), as the scheduler before 0.3.0 (Spring's) did:
        // */2 is Monday, Wednesday, Friday and Sunday.
        BitSet b =
            part.startsWith("*") || part.startsWith("?")
                ? bits(part, 5, 1, 7)
                : bits(part, 5, 0, 7);
        one =
            d ->
                b.get(d.getDayOfWeek().getValue() % 7)
                    || (b.get(7) && d.getDayOfWeek() == DayOfWeek.SUNDAY);
      }
      any = any == null ? one : any.or(one);
    }
    return any;
  }

  private static DayOfWeek day(int cronDay) {
    if (cronDay < 0 || cronDay > 7) {
      throw new IllegalArgumentException(
          "The day of week field is not valid: values go from 0 to 7.");
    }
    return cronDay == 0 || cronDay == 7 ? DayOfWeek.SUNDAY : DayOfWeek.of(cronDay);
  }

  private static int value(String text, int kind, String field) {
    String upper = text.toUpperCase(Locale.ROOT);
    if (kind == 4 && upper.length() == 3 && MONTHS.contains(upper)) {
      int i = MONTHS.indexOf(upper);
      if (i % 4 == 0) {
        return i / 4 + 1;
      }
    }
    if (kind == 5 && upper.length() == 3 && DAYS.contains(upper)) {
      int i = DAYS.indexOf(upper);
      if (i % 4 == 0) {
        // SUN is 7, so it can end a range (FRI-SUN); as the start of one it is 0 (see bits).
        return i == 0 ? 7 : i / 4;
      }
    }
    return number(text, kind, field);
  }

  private static int number(String text, int kind, String field) {
    if (!text.matches("[0-9]{1,4}")) {
      throw bad(kind, field, "'" + text + "' is not a value");
    }
    return Integer.parseInt(text);
  }

  private static IllegalArgumentException bad(int kind, String field, String why) {
    return new IllegalArgumentException(
        "The " + FIELD_NAMES[kind] + " field is not valid: '" + field + "' (" + why + ").");
  }

  @Override
  public String toString() {
    return expression;
  }
}
