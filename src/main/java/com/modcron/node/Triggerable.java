// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

/**
 * A trigger type that can be triggered by hand: a person or a bot makes it do one run now, from the
 * UI or the Server API. A trigger type opts in by implementing this next to {@link TriggerNode};
 * one that does not cannot be triggered by hand.
 *
 * <p>Called on its own virtual thread; may take time; may emit nothing, one or many messages. The
 * engine calls it on the node's current listener (the instance whose {@link TriggerNode#start} has
 * returned) with the same host, and only once at a time per node. Every message emitted through
 * {@link TriggerHost#emit} on that thread while it runs gets the request's tags and priority and is
 * marked as triggered by hand; the caller is told each one, in emit order.
 *
 * <p>A trigger by hand does the same bookkeeping as a scheduled run: a poller that fails leaves its
 * saved place exactly as a failed scheduled poll would.
 *
 * <p>Not counted as a crash when it throws: the error is reported to the caller and logged. Throw a
 * {@link NodeError} for an expected refusal or failure, in words for the caller (a Server API call
 * answers 400 with them), such as "This trigger takes no payload" for a type that refuses one;
 * {@link AlreadyBeingTriggered} if a run that this one would overlap is still under way (409).
 *
 * @param <C> the node config record
 */
public interface Triggerable<C extends Record> {

  /**
   * Does one run now. The default emits {@code payload} (an empty object if null) as a new message
   * on the first output, as the Manual trigger does.
   *
   * @param payload the payload the caller gave, or null if none
   */
  default void trigger(TriggerHost<C> host, JsonNode payload) throws Exception {
    if (host.outputs().isEmpty()) {
      throw new NodeError("This trigger has no output to emit on");
    }
    JsonNode p = payload == null ? JsonNodeFactory.instance.objectNode() : payload;
    host.emit(host.outputs().getFirst().name(), host.newMessage(p));
  }
}
