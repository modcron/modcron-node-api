// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.Objects;

/**
 * How a script run ended (since Node API 0.6; {@link Scripts#run}).
 *
 * @param exitCode its exit code; -1 when it was stopped at its time limit
 * @param stdout what it wrote on stdout, up to the cap
 * @param stderr what it wrote on stderr, up to the cap
 * @param truncated more came on either stream than the cap kept (the rest was read and dropped; the
 *     script was not stopped for it)
 * @param timedOut it ran past its time limit and was stopped, with its children
 * @param took how long it ran
 *     <p>Two results are equal when every part is, the output compared byte by byte (since 0.7;
 *     before, by identity of the arrays). {@link #toString()} gives the sizes of the output, never
 *     its contents, so a result can be logged without what the script wrote.
 */
public record ScriptResult(
    int exitCode,
    byte[] stdout,
    byte[] stderr,
    boolean truncated,
    boolean timedOut,
    Duration took) {

  /** stdout as UTF-8 text. */
  public String text() {
    return new String(stdout, StandardCharsets.UTF_8);
  }

  /** stderr as UTF-8 text. */
  public String errorText() {
    return new String(stderr, StandardCharsets.UTF_8);
  }

  /** Equal when every part is, stdout and stderr compared byte by byte. */
  @Override
  public final boolean equals(Object o) {
    return o instanceof ScriptResult r
        && exitCode == r.exitCode
        && truncated == r.truncated
        && timedOut == r.timedOut
        && Arrays.equals(stdout, r.stdout)
        && Arrays.equals(stderr, r.stderr)
        && Objects.equals(took, r.took);
  }

  @Override
  public final int hashCode() {
    return Objects.hash(
        exitCode, Arrays.hashCode(stdout), Arrays.hashCode(stderr), truncated, timedOut, took);
  }

  /** The exit code, flags, time and the output's sizes; never the output itself. */
  @Override
  public final String toString() {
    return "ScriptResult[exitCode="
        + exitCode
        + ", stdout="
        + (stdout == null ? "null" : stdout.length + " bytes")
        + ", stderr="
        + (stderr == null ? "null" : stderr.length + " bytes")
        + ", truncated="
        + truncated
        + ", timedOut="
        + timedOut
        + ", took="
        + took
        + "]";
  }
}
