// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * One run of a script from a folder the server's operator named (since Node API 0.6; {@link
 * Scripts}): its arguments as a vector (never through a shell), what it reads on stdin, the
 * environment it gets beside a clean one, how long it may take and how much of its output is kept.
 *
 * @param folder the script folder's name, as the operator gave it
 * @param name the script's name within the folder, such as {@code backup.sh} or {@code db/dump}
 * @param args its arguments, each passed as it is
 * @param stdin what it reads on stdin, or null for nothing
 * @param env variables it gets beside PATH, LANG and HOME (nothing of the server's own environment)
 * @param timeLimit how long it may run before it and its children are stopped
 * @param outputMax the most bytes of stdout, and separately of stderr, kept (the server's setting
 *     is the most a node may ask for)
 */
public record ScriptRun(
    String folder,
    String name,
    List<String> args,
    byte[] stdin,
    Map<String, String> env,
    Duration timeLimit,
    long outputMax) {

  public ScriptRun {
    java.util.Objects.requireNonNull(folder, "folder");
    java.util.Objects.requireNonNull(name, "name");
    args = args == null ? List.of() : List.copyOf(args);
    env = env == null ? Map.of() : Map.copyOf(env);
    timeLimit = timeLimit == null ? Duration.ofSeconds(60) : timeLimit;
  }

  /** A run of {@code name} in {@code folder} with no arguments, 60 s, the server's output cap. */
  public static ScriptRun of(String folder, String name) {
    return new ScriptRun(folder, name, List.of(), null, Map.of(), Duration.ofSeconds(60), 0);
  }

  public ScriptRun args(List<String> a) {
    return new ScriptRun(folder, name, a, stdin, env, timeLimit, outputMax);
  }

  public ScriptRun stdin(byte[] in) {
    return new ScriptRun(folder, name, args, in, env, timeLimit, outputMax);
  }

  public ScriptRun env(Map<String, String> e) {
    return new ScriptRun(folder, name, args, stdin, e, timeLimit, outputMax);
  }

  public ScriptRun timeLimit(Duration d) {
    return new ScriptRun(folder, name, args, stdin, env, d, outputMax);
  }

  /** The most bytes of each stream kept; 0: the server's setting. */
  public ScriptRun outputMax(long bytes) {
    return new ScriptRun(folder, name, args, stdin, env, timeLimit, bytes);
  }
}
