// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Proxy;
import org.junit.jupiter.api.Test;

class ReplyConnectedDefaultTest {
  @SuppressWarnings("unchecked")
  @Test
  void aServerThatDoesNotSayAnswersTrueSoCallersAreHeldAsBefore() throws Exception {
    // the default is on the interface: a host that does not override it (a server before 0.17)
    Object host =
        Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[] {TriggerHost.class},
            (proxy, method, args) ->
                method.isDefault()
                    ? java.lang.invoke.MethodHandles.privateLookupIn(
                            TriggerHost.class, java.lang.invoke.MethodHandles.lookup())
                        .unreflectSpecial(method, TriggerHost.class)
                        .bindTo(proxy)
                        .invokeWithArguments(args == null ? new Object[0] : args)
                    : null);
    assertThat(((TriggerHost<?>) host).replyConnected()).isTrue();
  }
}
