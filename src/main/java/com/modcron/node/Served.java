// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import tools.jackson.databind.JsonNode;

/**
 * A trigger type an endpoint can hand requests to ({@link ServiceEndpoint}, {@link Member#serve}):
 * implemented next to {@link TriggerNode}. Its nodes are members of the endpoint whose service
 * their service field names. Its own Simulate and trigger by hand are untouched. Since Node API
 * 0.8.
 *
 * @param <C> the node config record
 */
public interface Served<C extends Record> {

  /**
   * What a member shows the endpoint, as JSON. Null (the default) shows every config field that is
   * not of kind SECRET. Fields of kind SECRET are removed by name whatever this returns: never put
   * a secret's value under another name.
   */
  default JsonNode shown(C config) {
    return null;
  }

  /**
   * One request handed over by the endpoint, on this member's own host, under its time limit (a
   * failure or a time-out counts against the member, as a crash does). The default emits it held on
   * the first output, as HTTP In does; a type may check or reshape the request first, and throw
   * {@link NodeError} to refuse it in words. Holding the caller needs a reply connector: the type
   * says {@code replyConnector = true} (or {@code streamReply}).
   */
  default void serve(TriggerHost<C> host, JsonNode request, Duration deadline, HeldCaller caller)
      throws Exception {
    host.emitHeld(host.outputs().getFirst().name(), host.newMessage(request), deadline, caller);
  }

  /**
   * A whole message handed over with no caller ({@link Member#emit}: an event from far away), on
   * this member's own host, under its time limit. The default emits it on the first output. Since
   * Node API 0.10.
   *
   * <p>The message is the caller's own, not a copy: do not change it, or anything it holds. To send
   * something different, make a new message ({@code withPayload}, {@code withTags} …).
   */
  default void emit(TriggerHost<C> host, Message message) throws Exception {
    host.emit(host.outputs().getFirst().name(), message);
  }

  /**
   * A whole message handed over by a caller ({@link Member#call}: an Agent calling a tool, a
   * service handing over what came from far away), on this member's own host, under its time limit,
   * as {@link #serve}. The message keeps its trace, history, tags and priority; the engine gives it
   * a new own id. The default emits it held on the first output; a type may check it or add to it
   * first, and throw {@link NodeError} to refuse it in words. Holding a caller needs a reply
   * connector: the type says {@code replyConnector = true} (or {@code streamReply}). Since Node API
   * 0.10.
   *
   * <p>The message is the caller's own, not a copy: do not change it, or anything it holds. To send
   * something different, make a new message ({@code withPayload}, {@code withTags} …).
   */
  default void call(TriggerHost<C> host, Message message, Duration deadline, HeldCaller caller)
      throws Exception {
    host.emitHeld(host.outputs().getFirst().name(), message, deadline, caller);
  }
}
