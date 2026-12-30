// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** What the calls of Node API 0.25 do on a host or a message that does not know them. */
class Defaults025Test {
  @SuppressWarnings("unchecked")
  static <T> T onlyDefaults(Class<T> type, InvocationHandler others) {
    return (T)
        Proxy.newProxyInstance(
            type.getClassLoader(),
            new Class<?>[] {type},
            (p, m, a) -> m.isDefault() ? InvocationHandler.invokeDefault(p, m, a) : others.invoke(p, m, a));
  }

  @Test
  void aSendThatCannotSayWhySaysNotOpen() {
    for (boolean taken : new boolean[] {true, false}) {
      SendResult expected = taken ? SendResult.QUEUED : SendResult.NOT_OPEN;
      List<Object> sent = new ArrayList<>();
      InvocationHandler send = (p, m, a) -> { assertThat(m.getName()).isEqualTo("send"); sent.add(a[a.length - 1]); return taken; };
      WebSocketConnection c = onlyDefaults(WebSocketConnection.class, send);
      WebSocketSender s = onlyDefaults(WebSocketSender.class, send);
      byte[] data = {1};
      assertThat(List.of(c.trySend("a"), c.trySend(data), s.trySend("id", "b"), s.trySend("id", data))).containsOnly(expected);
      assertThat(sent).containsExactly("a", data, "b", data);
    }
  }

  /** Taken as a failure it would start the trigger again, which is what the caller must prevent. */
  @Test
  void aHostThatCannotHardFailSaysSoAndNeverFailsTheTrigger() {
    TriggerHost<?> h = onlyDefaults(TriggerHost.class, (p, m, a) -> { throw new AssertionError(m.getName()); });
    assertThatThrownBy(() -> h.hardFail("The sign-in was refused."))
        .isInstanceOf(UnsupportedOperationException.class).hasMessage("This host cannot hard fail a trigger");
  }

  @Test
  void aDraftThatCannotTellOfAServiceSaysNull() {
    record Settings(String url) {}
    DraftView v = onlyDefaults(DraftView.class, (p, m, x) -> { throw new AssertionError(m.getName()); });
    assertThat(v.service("main", Settings.class)).isNull();
  }

  @Test
  void aHostThatKeepsNoMarkSaysNull() {
    assertThat(onlyDefaults(NodeHost.class, (p, m, x) -> { throw new AssertionError(m.getName()); }).pluginDataMark()).isNull();
  }

  record Data(String name, String contentType, byte[] copyBytes) implements Attachment {
    public long size() { return copyBytes.length; }

    public String checksum() { return ""; }

    public InputStream openStream() { return new ByteArrayInputStream(copyBytes); }

    public ByteBuffer asReadOnlyBuffer() { return ByteBuffer.wrap(copyBytes).asReadOnlyBuffer(); }

    public byte[] bytesDoNotModify() { return copyBytes; }
  }

  record Carrying(Message m, Map<String, Attachment> attachments) implements Forwarding {
    static Carrying of(String... names) {
      Map<String, Attachment> a = new LinkedHashMap<>();
      for (String n : names) a.put(n, new Data(n, "text/plain", n.getBytes()));
      return new Carrying(RenderFilePathTest.named("x"), a);
    }

    public Message withAttachment(String name, String type, byte[] bytes) {
      Map<String, Attachment> a = new LinkedHashMap<>(attachments);
      a.put(name, new Data(name, type, bytes));
      return new Carrying(m, a);
    }

    public Message withoutAttachment(String name) {
      Map<String, Attachment> a = new LinkedHashMap<>(attachments);
      a.remove(name);
      return new Carrying(m, a);
    }
  }

  @Test
  void aRenamedAttachmentKeepsItsDataAndIsTheLast() {
    Message m = Carrying.of("a", "b", "c");
    Message to = m.withAttachmentRenamed("a", "d", null);
    assertThat(to.attachments().keySet()).containsExactly("b", "c", "d");
    assertThat(to.attachments().get("d").contentType()).isEqualTo("text/plain");
    assertThat(to.attachments().get("d").copyBytes()).isEqualTo("a".getBytes());
    assertThat(m.withAttachmentRenamed("a", "a", "text/csv").attachments().get("a").contentType()).isEqualTo("text/csv");
    assertThat(m.withAttachmentRenamed("a", "b", null).attachments().keySet()).containsExactly("c", "b");
    assertThat(m.withAttachmentRenamed("a", "b", null).attachments().get("b").copyBytes()).isEqualTo("a".getBytes());
    assertThat(m.attachments().keySet()).containsExactly("a", "b", "c");
    assertThatThrownBy(() -> m.withAttachmentRenamed("z", "y", null))
        .isInstanceOf(IllegalArgumentException.class).hasMessage("The message has no attachment named 'z'");
  }
}
