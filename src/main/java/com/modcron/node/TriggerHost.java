// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import tools.jackson.databind.JsonNode;

/** The handle a trigger receives from the engine. */
public interface TriggerHost<C extends Record> extends NodeHost<C> {

  /** A new message with a new own id and trace id, default priority 5. */
  Message newMessage(JsonNode payload);

  /**
   * Reserves working memory for the value parsed from this JSON text, for a trigger that parses it
   * and emits it whole in a message made with {@link #newMessage(JsonNode)}. As {@link
   * NodeMemory#reserveToEmitJson(CharSequence)}, but more messages that could never be taken are
   * refused before parsing: the inboxes count the lists and objects of a new message twice, once in
   * its first history entry and once as the room they keep for a node's copy. A message brought in
   * with its history ({@link #newMessage(Incoming)}) may need less: for such a message, use {@code
   * memory().reserveToEmitJson}.
   *
   * @throws Overloaded as {@link NodeMemory#reserveToEmitJson(CharSequence)}
   * @since 0.23
   */
  default MemoryLease reserveToEmitNewMessageJson(CharSequence json) throws Overloaded {
    return memory().reserveToEmitJson(json);
  }

  /**
   * As {@link #reserveToEmitNewMessageJson(CharSequence)}, waiting for room as {@link
   * NodeMemory#reserveToEmitJson(CharSequence, java.time.Duration)} does.
   *
   * @since 0.23
   */
  default MemoryLease reserveToEmitNewMessageJson(CharSequence json, java.time.Duration wait)
      throws Overloaded {
    return memory().reserveToEmitJson(json, wait);
  }

  /**
   * {@link #reserveToEmitNewMessageJson(CharSequence)} for JSON text held as bytes in this charset.
   *
   * @since 0.23
   */
  default MemoryLease reserveToEmitNewMessageJson(
      byte[] json, java.nio.charset.Charset charset) throws Overloaded {
    return memory().reserveToEmitJson(json, charset);
  }

  /**
   * {@link #reserveToEmitNewMessageJson(CharSequence, java.time.Duration)} for JSON text held as
   * bytes in this charset.
   *
   * @since 0.23
   */
  default MemoryLease reserveToEmitNewMessageJson(
      byte[] json, java.nio.charset.Charset charset, java.time.Duration wait) throws Overloaded {
    return memory().reserveToEmitJson(json, charset, wait);
  }

  /**
   * A message arriving from another server or an app, brought in as it came (since Node API 0.10):
   * a new id of this server's, the trace, tags and priority it came with, and its history, each
   * entry naming the server it was made on; emit it as any message ({@link #emit}, {@link
   * #emitHeld}), and this trigger's own entry follows the ones it came with. Its history is bounded
   * as any message's (the origin and the latest 100 entries, the payloads by the server's setting),
   * and its hop limit counts from its arrival: it rested on its way.
   *
   * @throws IllegalArgumentException in words: no history, an entry naming no server or with no
   *     time, a trace or server id that is not 1 to 64 letters, digits, {@code -}, {@code _} or
   *     {@code .}, a priority outside 0 to 9, a name, id or tag past 200 characters, more than 100
   *     tags (see {@link Incoming})
   * @throws IllegalStateException on a server before Node API 0.10
   */
  default Message newMessage(Incoming incoming) {
    throw new IllegalStateException("This server cannot bring in a message as it came");
  }

  /**
   * Emits through the engine, into the inboxes of the nodes wired to that output.
   *
   * @throws TriggerDisabled if the trigger is disabled
   */
  void emit(String output, Message message);

  /**
   * Emits a message whose caller this trigger holds, owed one answer: a message that later reaches
   * this node's reply connector and descends from {@code request} (through any nodes, Joins
   * included) is handed to {@code caller}, written at once (no inbox, nothing queued). The engine
   * keeps the caller until then, or until {@code deadline} ({@link HeldCaller#timedOut}), or until
   * the exchange cannot finish ({@link HeldCaller#gone}); one way or the other, exactly once. Each
   * finished exchange is reported by the node's {@code done} output. Only for a node type with
   * {@link NodeType#replyConnector}, and one held caller per request (a message from {@link
   * #newMessage}). Since Node API 0.6.
   *
   * @param deadline longer than zero; it starts once the request is on its way
   * @throws TriggerDisabled if the trigger is disabled or the server is stopping (the caller is not
   *     kept: answer it yourself)
   * @throws Overloaded if the flow is backed up (the caller is not kept: answer it yourself)
   * @throws IllegalArgumentException if the deadline is missing or not positive
   * @throws IllegalStateException if the node type has no reply connector
   */
  default void emitHeld(
      String output, Message request, java.time.Duration deadline, HeldCaller caller) {
    throw new UnsupportedOperationException("This host holds no callers");
  }

  /**
   * Emits a message and opens a stream with it, on one of the trigger's stream outputs (the body of
   * a request, say): the stream starts from the message, which is its origin. All or nothing: the
   * stream's room is taken before the message is admitted; with no room for the stream, {@link
   * ConnectionsFull} is thrown and nothing is emitted (HTTP Stream In answers 503); with the
   * message refused ({@link Overloaded}), the stream is not started either. Since Node API 0.7.
   */
  default void emit(String output, Message message, Outputs.Opening stream) {
    throw new UnsupportedOperationException("This host starts no streams");
  }

  /**
   * As {@link #emitHeld(String, Message, java.time.Duration, HeldCaller)}, opening a stream with
   * the request as {@link #emit(String, Message, Outputs.Opening)} does. Since Node API 0.7.
   */
  default void emitHeld(
      String output,
      Message request,
      java.time.Duration deadline,
      HeldCaller caller,
      Outputs.Opening stream) {
    throw new UnsupportedOperationException("This host starts no streams");
  }

  /** The engine-provided HTTP listener. */
  HttpSource http();

  /** The engine-provided WebSocket listener and client, on the default HTTP listener. */
  default WebSocketSource webSocket() {
    throw new UnsupportedOperationException("This host offers no WebSockets");
  }

  /**
   * The HTTP listener for flows of that name, a server setting. The default listener ({@code
   * "default"}) puts the namespace in the path; others may have free paths.
   */
  default HttpSource http(String listener) {
    throw new UnsupportedOperationException("This host offers no other HTTP listeners");
  }

  /** WebSocket on the HTTP listener of that name. */
  default WebSocketSource webSocket(String listener) {
    throw new UnsupportedOperationException("This host offers no other HTTP listeners");
  }

  /**
   * For a node type with a reply connector: whether a node of the deployed flow connects to this
   * node's reply connector now. Read it per request: a redeploy that keeps this node running may
   * change it. {@code false} for a node type that has no reply connector. The same meaning as
   * {@link DraftView#replyConnected()}, for the running version of the flow instead of the draft.
   * A call that gets no answer from a flow with nothing on its reply connector can be refused at
   * once instead of held until its deadline.
   *
   * <p>A server before Node API 0.17 answers {@code true} (unknown), so callers are held as before.
   * Since Node API 0.17.
   */
  default boolean replyConnected() {
    return true;
  }

  /** The engine-provided scheduler. */
  ScheduleSource schedule();

  /** Reports that the listener died. Counts as a crash. */
  void fail(Throwable cause);

  /**
   * Hard fails this trigger at once ({@link NodeStatus#HARD_FAILED}), with no restart, until a
   * person resets it, a deploy changes it or its plugin is updated. For a fault that trying again makes worse (a refused
   * sign-in that may lock the account); for any other, {@link #fail}. It is no crash and is not
   * counted as one. May be called from {@code start} too. The engine calls {@code stop}, as after a
   * crash.
   *
   * <p>A restart of the server starts the trigger again, once: hard failed is not kept over a
   * restart.
   *
   * <p>A server always does this. A host that is not a server's, such as a test's own or a wrapper
   * that does not hand the call on, throws {@link UnsupportedOperationException}: it never takes the
   * call as {@link #fail}, which would start the trigger again.
   *
   * @param why what happened and what to do, in words for the operator: shown in the alarm, the
   *     node's log and the event. No secrets
   * @throws UnsupportedOperationException if this host cannot do it; the trigger then goes on as it
   *     was
   * @since 0.25
   */
  default void hardFail(String why) {
    throw new UnsupportedOperationException("This host cannot hard fail a trigger");
  }

  /** The server's file areas this node's namespace may use; none if the server names none. */
  default Files files() {
    return Files.NONE;
  }

  /**
   * This plugin's own folder for this node's namespace, for data the plugin keeps between messages
   * and restarts: a SQLite database, a cache, an index. It is made on the first call and the plugin
   * chooses what goes inside. All nodes of the plugin in the namespace share it; another plugin or
   * namespace never sees it.
   *
   * <p>It stays when a node or flow is removed and when the plugin is uninstalled; it goes when its
   * namespace is deleted, and moves with it when the namespace's id changes. It is not part of an
   * export. A plugin keeps its folder across versions when its jar names a {@code
   * Modcron-Plugin-Id} in its manifest; without one, the jar's file name stands in for the id.
   *
   * <p>The server does not meter writes here: keep what you write bounded, and expect the disk to
   * fill like any other. While the node is being simulated (a test run) this throws {@link
   * NotWhenSimulating}: a test run changes nothing, and a folder cannot be handed out read-only.
   *
   * @return the folder, existing
   * @throws NotWhenSimulating in a test run
   * @throws NodeError if this server keeps no plugin data, or the folder cannot be made (the words
   *     say why)
   */
  default java.nio.file.Path pluginData() throws NodeError {
    throw new NodeError("This server keeps no plugin data.");
  }

  /**
   * TCP and UDP for this node: connections the engine opens, counts and closes (see {@link
   * Network}). In a test run every call throws {@link NotWhenSimulating}.
   */
  /**
   * Working memory for something large this trigger builds: reserve before building (see {@link
   * NodeMemory}) and close each lease when done. A trigger has no handler that returns, so what it
   * does not close is given back only when it stops. Without a server, nothing is counted.
   */
  default NodeMemory memory() {
    return NodeMemory.UNCOUNTED;
  }

  default Network network() {
    return new Network() {
      @Override
      public TcpConnection connect(String host, int port, TcpOptions options) throws NodeError {
        throw new NodeError("This host cannot use the network.");
      }

      @Override
      public void sendUdp(String host, int port, byte[] datagram) throws NodeError {
        throw new NodeError("This host cannot use the network.");
      }
    };
  }

  /**
   * The network sockets the server's operator named for flows (TCP and UDP); none by default, so
   * listening is refused in words.
   */
  default SocketSource sockets() {
    return (name, framing, handler) -> {
      throw new NodeError("This server has no network sockets for flows.");
    };
  }

  /** The engine's watch of folders in file areas; none on a server without file areas. */
  default FileWatchSource fileWatch() {
    return (folder, options, on) -> {
      throw new NodeError("This server cannot watch folders for this node.");
    };
  }
}
