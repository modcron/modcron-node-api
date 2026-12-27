// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

/**
 * A member type that says nothing of its own hands on what it was given: the caller's own object,
 * unchanged, on its first output. The caller may keep that object and rely on it.
 */
class ServedHandsOnTest {
  private static final class Plain implements Served<NoConfig> {}

  /** What the member's host was asked to emit: the output, then the message or payload. */
  private final List<Object> emitted = new ArrayList<>();

  @SuppressWarnings("unchecked")
  private final TriggerHost<NoConfig> host =
      (TriggerHost<NoConfig>)
          Proxy.newProxyInstance(
              TriggerHost.class.getClassLoader(),
              new Class<?>[] {TriggerHost.class},
              (proxy, method, args) ->
                  switch (method.getName()) {
                    case "outputs" ->
                        List.of(
                            new OutputInfo("first", true, List.of()),
                            new OutputInfo("second", true, List.of()));
                    case "newMessage" -> {
                      emitted.add(args[0]);
                      yield null;
                    }
                    case "emit", "emitHeld" -> {
                      emitted.add(args[0]);
                      emitted.add(args[1]);
                      yield null;
                    }
                    default -> throw new AssertionError("not expected: " + method);
                  });

  private final Message message =
      (Message)
          Proxy.newProxyInstance(
              Message.class.getClassLoader(),
              new Class<?>[] {Message.class},
              (proxy, method, args) -> {
                throw new AssertionError("the message is only passed on, not read: " + method);
              });

  @Test
  void aMessageHandedOverIsEmittedAsItIs() throws Exception {
    new Plain().emit(host, message);
    assertThat(emitted).hasSize(2);
    assertThat(emitted.get(0)).isEqualTo("first");
    assertThat(emitted.get(1) == message).as("the very message").isTrue();
  }

  @Test
  void aMessageOfACallIsEmittedHeldAsItIs() throws Exception {
    new Plain().call(host, message, Duration.ofSeconds(1), null);
    assertThat(emitted).hasSize(2);
    assertThat(emitted.get(0)).isEqualTo("first");
    assertThat(emitted.get(1) == message).as("the very message").isTrue();
  }

  @Test
  void aRequestIsThePayloadAsItIs() throws Exception {
    ObjectNode request = JsonNodeFactory.instance.objectNode().put("q", 1);
    ObjectNode before = request.deepCopy();
    new Plain().serve(host, request, Duration.ofSeconds(1), null);
    assertThat(emitted.getFirst()).isSameAs(request);
    assertThat(request).isEqualTo(before);
  }
}
