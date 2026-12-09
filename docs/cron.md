# Cron expressions

The calendar schedules Modcron accepts: the Schedule node's "Cron expression", and
`ScheduleSource.cron(expression, zone, …)` in the Node API ([node-api.md](node-api.md)). The engine parses them itself
(`com.modcron.node.internal.CronSchedule`, in the Node API's jar so that `Cron.check` in a node type's validation
and the scheduler run the same code; the engine has no Spring). The rules are Spring's `CronExpression`, which
the server used before 0.3.0, with the differences listed at the end. A test checks the engine against Spring on fixed
and random expressions (`SchedulerTest` in `modcron-server`).

## Fields

Five fields, or six with seconds first, separated by spaces or tabs (leading and trailing ones are ignored):

| Field | Values | Names |
|---|---|---|
| second (only with six fields; five fields mean second `0`) | 0–59 | |
| minute | 0–59 | |
| hour | 0–23 | |
| day of month | 1–31 | |
| month | 1–12 | `JAN` … `DEC` |
| day of week | 0–7, Sunday is 0 or 7 | `SUN` … `SAT` |

There is no year field. Names are three letters, in any case (`mon`, `Mon`), and may be used wherever a value of their
field may: alone, in ranges, in lists, before a step, and in `dL` and `d#n`.

Or one of these **macros** (any case), and nothing else on the line:

| Macro | Same as |
|---|---|
| `@yearly`, `@annually` | `0 0 0 1 1 *` |
| `@monthly` | `0 0 0 1 * *` |
| `@weekly` | `0 0 0 * * 0` (Sunday midnight) |
| `@daily`, `@midnight` | `0 0 0 * * *` |
| `@hourly` | `0 0 * * * *` |

`@reboot`, `@every …` and other macros are refused.

## In every field

- `*`: any value. `?` means the same as `*`, in every field.
- `5`: one value. Numbers have 1 to 4 digits (`07` is 7).
- `a-b`: a range, from low to high (`9-17`, `MON-FRI`, `JAN-MAR`). A range never wraps around: `22-2` and `FRI-MON`
  are refused. Sunday is the one exception, in the day of the week: `SUN` (or `7`) at the start of a range is 0,
  at the end of one 7 (so is `0` there), so `SUN-WED`, `7-3`, `FRI-SUN`, `SAT-SUN`, `MON-SUN` and `5-0` all work.
- `a-b/n`, `*/n`, `a/n`: steps of `n` (a positive number) through the range, through the whole field, or from `a` to
  the end of the field (`5/15` in the minute: 5, 20, 35, 50). In the day of the week, `*/n` counts from Monday:
  `*/2` is Monday, Wednesday, Friday and Sunday.
- `x,y,z`: a list of any of the above (and, in the day fields, of the forms below): a time matches if one item does.

## Day of month only

- `L`: the last day of the month.
- `L-n`: `n` days before the last day, `n` from 0 to 30 (`L-0` is `L`). Never before the 1st: in a month shorter than
  `n + 1` days it is the 1st.
- `nW`: the weekday (Monday to Friday) nearest day `n`, `n` from 1 to 31, **never leaving the month**: a Saturday
  moves to the Friday before, or to Monday the 3rd if it is the 1st; a Sunday moves to the Monday after, or to the
  Friday before if it is the last day. A month without day `n` (`31W` in April) has no run.
- `LW`: the last weekday of the month.

`L`, `L-n`, `nW` and `LW` take no range or step (`L/2`, `15W/2`, `L-3W` are refused) but may be in a list (`1W,LW`).

## Day of week only

- `dL`: the last day `d` of the month (`5L`, `FRIL`: the last Friday). `L` alone is refused.
- `d#n`: the `n`-th day `d` of the month, `n` from 1 to 5 (`MON#2`: the second Monday). A month without a fifth one has
  no run on `d#5`. `d` is one day, not a range.

## Both day fields

When both the day of month and the day of week are restricted (neither is `*` or `?`), a day must match **both**:
`0 0 13 * FRI` runs on Friday the 13th only. (Classic Unix cron runs when either matches; Spring and Modcron do not.)

## Limits

- **An expression that can never run is refused**, by `Cron.check` (the draft check) and when a trigger registers it: one that no
  date matches, such as `0 0 30 2 *` (30 February), `0 0 31 4 *` or `0 0 1 * 1#2` (the 1st is never a second Monday).
  The check covers 400 years, a whole cycle of the calendar (leap years and weekdays alike), so it is exact: rare but
  real dates pass, such as `0 0 29 2 MON` (29 February on a Monday, 2016 and 2044). It takes a few milliseconds at
  most. A schedule whose every match falls into a daylight-saving gap of its time zone with `*` in the time fields is
  not caught.
- The next run is looked for up to 400 years ahead.
- One second is the finest a schedule runs. For "every 10 seconds" an interval schedule does the same without cron.
- The time zone is given beside the expression, not in it (no `CRON_TZ=`). None given: the server's default time zone,
  `modcron.time-zone` (UTC unless set; `GET /server` says which as `timeZone`).
- A refused expression gives a message naming the field and the reason, such as
  `The minute field is not valid: '60' (values go from 0 to 59).`

## Time zones, clock changes and daylight saving

An expression matches times on the clock of its time zone. How a schedule runs when that clock changes is the
scheduler's business, and the same for every expression: see "The scheduler" in [node-api.md](node-api.md). In short: an expression with fixed seconds, minute and hour (a daily job, say)
runs once at a time skipped when the clocks go forward (just after the jump) and once at a time that happens twice
(the first time); one whose seconds, minute or hour field starts with `*` or `?` (`*/15` too) runs by the clock on
the wall, so nothing in the skipped hour and both times in the repeated one. Ranges and lists count as fixed:
`0 0 9-17 * * *` and `0 0,30 2 * * *` follow the first rule (cron's own).

## Differences from Spring

**The one deliberate difference: a day-of-month rule never leaves its month.**

- `nW`: where the weekday nearest day `n` lies in the next or previous month, Spring skips the month; Modcron takes the
  nearest weekday inside it. `28W` in February 2021 (the 28th is a Sunday, the last day) runs on Friday the 26th;
  Spring runs next on 29 March. The same for `29W`, `30W` and `31W` at the end of a month, which is what `nW` means
  in Quartz, where it comes from.
- `nW` where day `n` is a weekend day: Modcron runs on the weekday it moves to (Saturday the 1st: Monday the 3rd).
  Spring skips the month when its search stands on a day between the two: asked from Sunday the 2nd, or when the
  day of week allows Sunday (`0 0 18 1W 4-9 7,1` from 31 March 2023: Modcron 3 April, which both day fields match;
  Spring 1 May).
- `L-n` with `n` at least the month's length: Modcron runs on the 1st; Spring gives a day of the month before (even
  one earlier than the time it was asked for the next run after).

Beyond that:

- Accepted here, refused by Spring: `?` in the second, minute, hour and month fields (Spring: only in the day
  fields); `L-0`; lower-case `l` and `w`; tabs between fields; `0` ending a day-of-week range (`5-0`).
- Refused here, parsed by Spring: `L-n` with `n` above 30 and `d#n` with `n` above 5, which never run anywhere
  sensible (Spring runs `L-31` in the previous month and never runs `MON#6`), and any expression that never runs.
