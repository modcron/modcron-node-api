// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import tools.jackson.databind.JsonNode;

/** One member of an endpoint, as of its {@link Members} snapshot. Since Node API 0.8. */
public interface Member {
  String nodeId();

  /** The node's name in the editor. */
  String name();

  String namespaceId();

  String flowName();

  /** Its node type's id. */
  String type();

  /**
   * False for a disabled member: it is listed, flagged, and the endpoint must never offer it (a
   * tool list, a route): {@link #serve} refuses it.
   */
  boolean enabled();

  /**
   * The config fields its type shows the endpoint ({@link Served#shown}), as JSON. Fields of kind
   * SECRET are removed by name: a type must never put a secret's value under another name.
   */
  JsonNode shown();

  /**
   * Hands a request to this member: its type's {@link Served#serve} runs on the member's own host,
   * so everything after it is the member's (its trace, held caller, reply connector, counts,
   * error output) as if it had received the request itself.
   *
   * <p>This call waits only for the member's type to <b>take</b> the request (its {@code
   * Served.serve}, normally one held emit; on a thread of the member's, at most the member's time
   * limit), never for the flow: the answer comes later, through {@code caller}. It returns once the
   * request is the member's, and {@code caller} is then answered exactly once as {@link HeldCaller}
   * says.
   *
   * <p>When it throws, the request was not taken and {@code caller} is not kept: the endpoint
   * answers its client itself. (A type that fails after it has emitted the request held has taken
   * it: then this returns normally, and {@code caller} hears from the member as usual.) A failure
   * or a time-out inside the member's type counts against the member (as a crash, in its log),
   * never the endpoint, and reaches the endpoint as a {@link NodeError} in words. Catch {@link
   * MemberGone} before {@link TriggerDisabled}, which it extends: a gone member is not switched
   * off.
   *
   * @param request what the member's type takes as its request
   * @param deadline how long the caller is held, longer than zero
   * @param caller the endpoint's own caller, which answers in the endpoint's protocol
   * @throws MemberGone the member went away or was redeployed since this snapshot: read the members
   *     again
   * @throws TriggerDisabled the member is disabled, or the server is stopping
   * @throws Overloaded the member's flow is backed up (the caller is not kept: answer it)
   * @throws NodeError the member's type refused the request, or failed or ran out of time taking
   *     it, in words
   * @throws IllegalStateException for a processing member ({@link Members#processing}): it takes no
   *     requests
   */
  void serve(JsonNode request, Duration deadline, HeldCaller caller) throws NodeError;

  /**
   * Has the engine offer this member's oldest handed-back ("not yet") message again now, as if its
   * recall time had come (since Node API 0.10): a link's word that something changed for it (an
   * acknowledgement in, the connection back). The member gets one {@code onMessage} with it; there
   * {@code inbox()} and {@code take(id)} reach the rest. Nudges while that one still waits offered
   * do nothing; no 100 ms floor.
   *
   * @return true if one was offered; false for a member no longer deployed (an old snapshot's), a
   *     trigger member, a disabled or stopping node, one with nothing handed back, or one whose
   *     nudged message still waits
   */
  default boolean offerAgain() {
    return false;
  }

  /**
   * Hands a whole message to this member with no caller (since Node API 0.10): an event that comes
   * from far away, an answer to no one. Its type's {@link Served#emit} runs on the member's own
   * host, under its time limit; the default emits it on the first output. As {@link #call} for the
   * rest: a new own id, the same trace, the same refusals.
   *
   * <p>The message is handed over as it is, not copied: do not change it, or anything it holds,
   * after this call, even when it returns.
   */
  default void emit(Message message) throws NodeError {
    throw new UnsupportedOperationException("This server cannot hand a message to a member");
  }

  /**
   * Hands a whole message to this member (since Node API 0.10): its type's {@link Served#call} runs
   * on the member's own host and emits it held, so the message goes on in its own trace, with its
   * history, tags and priority, and a new own id; the caller is answered once by the reply that
   * reaches the member's reply connector, or by {@link NodeHost#answerCall} in any node after it.
   * What the message was carrying for an earlier caller (an HTTP request's reply handle) is not
   * carried into the call; a caller held for it by a node before it still waits, and an answer
   * inside the call's flow goes to this call's caller.
   *
   * <p>Waits only for the member's type to take the message, as {@link #serve}; the same refusals.
   *
   * <p>The message is handed over as it is, not copied: do not change it, or anything it holds,
   * after this call, even when it returns.
   *
   * @param message the message to hand over: one this node received, or one a service made
   * @param deadline how long the caller is held, longer than zero
   * @param caller answered exactly once: the answer, the deadline, or gone
   * @throws NodeError also for the hop limit, in words
   */
  default void call(Message message, Duration deadline, HeldCaller caller) throws NodeError {
    throw new UnsupportedOperationException("This server cannot hand a message to a member");
  }
}
