// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.util.List;

/**
 * A processing node: it has an inbox (owned by the engine) and handles one message at a time. Its
 * only way to emit is returning from {@link #onMessage}.
 *
 * <p>Its calls ({@code start}, each message, a wake, {@code stop}) run one at a time but not
 * always on the same thread: the engine may move a node to a thread of its own between messages.
 * So keep no thread-bound state (a {@code ThreadLocal}, an entered script context, a thread kept
 * from {@code start}) from one call to the next.
 *
 * @param <C> the node config record ({@link NoConfig} if none)
 */
public interface ProcessNode<C extends Record> {

  /** Called before the first message. */
  default void start(NodeHost<C> host) throws Exception {}

  /**
   * Handles one message. Throw {@link NodeError} for an expected failure (the message leaves by the
   * error output); anything else thrown is a crash.
   */
  Outputs onMessage(Message in, NodeHost<C> host) throws Exception;

  /**
   * Called when the wake this node asked for with {@link NodeHost#wakeAfter} is due (since Node API
   * 0.9): between messages, on one of its workers; the result is sent as {@link #onMessage}'s is
   * (time limit, error output, crash). Throw {@link NodeError} for an expected failure: its words
   * are logged and the node's error count goes up (there is no message to send on). Nothing by
   * default.
   */
  default Outputs onWake(NodeHost<C> host) throws Exception {
    return Outputs.none();
  }

  /** Called after the last message. */
  default void stop(NodeHost<C> host) {}

  /**
   * What is true of a node of this config, for the draft check's hints (since Node API 0.8): a few
   * {@link Fact}s ({@link Facts#of}), {@link Facts#none()}, or {@link Facts#script()} when it
   * depends on code. Must be quick and do no I/O; asked only by the draft check. Null (the
   * default): not declared, which the rules treat as {@link Facts#script()}, so a type that says
   * nothing about itself never causes a hint.
   */
  default Facts facts(C config) {
    return null;
  }

  /** Output names for a given config, or null for the names in {@link NodeType#outputs()}. */
  default List<String> outputs(C config) {
    return null;
  }

  /** Problems with this config in this draft. Must be quick and do no I/O. */
  /**
   * The long-lived connections a node of this config holds while it runs (since 0.3): what the
   * deploy counts against the server's connections share (it warns when they will not fit, never
   * refuses), and the only needs the node may open with {@code host.connections().open}. {@code
   * services} reads the services the config names, as {@code host.service} would at start. Key a
   * connection by what identifies it, such as a broker's settings, so nodes that share one declare
   * one. None by default.
   */
  default List<ConnectionNeed> connections(C config, ServiceView services) {
    return List.of();
  }

  /**
   * Whether a node of this config does not check the TLS certificates of the servers it connects to
   * (since Node API 0.5): only such a node is given {@link TlsTrust#UNVERIFIED} by the host. The
   * draft check warns about it in one line, the node log says so when the node starts, and {@code
   * GET /running} marks the node. {@code services} as in {@code connections}. Asked once when the
   * node starts (a change to a service it reads counts from the node's next start). Default: false.
   */
  default boolean skipsTlsChecks(C config, ServiceView services) {
    return false;
  }

  /**
   * The live choices of a field with {@code @Field(optionsFrom = source)} (since Node API 0.6),
   * asked only when a configuration form is open: never by a deploy, simulate or the draft check.
   * {@code config} is what the form shows now (it may be incomplete). Throw a {@link NodeError} in
   * words when they cannot be had (the form then takes free text and shows the words). Return at
   * most 1,000 (more are built in memory before the server cuts them). Stop when interrupted (the
   * server gives up after 5 seconds and a call that keeps running still counts against the few at
   * once), give your HTTP client a timeout, and never busy-wait.
   */
  default List<Choice> options(String source, C config, FormView form) throws NodeError {
    return List.of();
  }

  /**
   * The parameters of a PARAMS field with {@code @Field(paramsFrom = source)} (since Node API 0.6),
   * asked as {@link #options} is. At most 200 are kept.
   */
  default List<Param> params(String source, C config, FormView form) throws NodeError {
    return List.of();
  }

  default List<Problem> validate(C config, DraftView draft) {
    return List.of();
  }
}
