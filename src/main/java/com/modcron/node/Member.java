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
   * so everything downstream is the member's (its trace, held caller, reply connector, counts,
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
}
