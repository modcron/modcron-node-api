// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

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
}
