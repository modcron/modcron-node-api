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
   * {@link NodeError} to refuse it in words.
   */
  default void serve(TriggerHost<C> host, JsonNode request, Duration deadline, HeldCaller caller)
      throws Exception {
    host.emitHeld(host.outputs().getFirst().name(), host.newMessage(request), deadline, caller);
  }
}
