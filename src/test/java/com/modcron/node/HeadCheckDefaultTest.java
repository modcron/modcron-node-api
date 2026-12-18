// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** A host that cannot ask before reading (the defaults): the same outcome for the sender. */
class HeadCheckDefaultTest {
  private static final JsonMapper JSON = JsonMapper.builder().build();

  /** A listener that only reads bodies whole and hands each request straight on. */
  static final class OldHost implements HttpSource {
    HttpHandler plain;
    StreamingHttpHandler streaming;

    @Override
    public Registration listen(String method, String path, HttpHandler handler) {
      plain = handler;
      return () -> {};
    }

    @Override
    public Registration listenStreamingBody(
        String method, String path, StreamingHttpHandler handler) {
      streaming = handler;
      return () -> {};
    }
  }

  static final class Reply implements PendingReply {
    final List<HttpReply> sent = new ArrayList<>();

    @Override
    public boolean send(HttpReply reply) {
      sent.add(reply);
      return true;
    }

    @Override
    public boolean isOpen() {
      return sent.isEmpty();
    }
  }

  static HttpRequest request(String key) {
    return new HttpRequest(
        "POST",
        "/orders",
        Map.of(),
        key == null ? Map.of() : Map.of("x-api-key", List.of(key)),
        "application/json",
        "{\"a\":1}".getBytes(StandardCharsets.UTF_8));
  }

  static HeadCheck keys(Map<String, ObjectNode> records, List<HttpRequest> asked) {
    return head -> {
      asked.add(head);
      String key = head.header("x-api-key");
      ObjectNode found = key == null ? null : records.get(key); // Map.of refuses a null key
      return found == null
          ? HeadVerdict.refuse(HttpReply.text(401, "A key is needed."))
          : HeadVerdict.letIn(found);
    };
  }

  @Test
  void aRefusedRequestIsAnsweredAndNeverReachesTheHandler() {
    OldHost host = new OldHost();
    List<HttpRequest> handled = new ArrayList<>();
    List<HttpRequest> asked = new ArrayList<>();
    host.listen("POST", "/orders", (r, p) -> handled.add(r), null, keys(Map.of(), asked));
    Reply reply = new Reply();
    host.plain.handle(request("nope"), reply);
    assertThat(handled).isEmpty();
    assertThat(reply.sent).extracting(HttpReply::status).containsExactly(401);
    assertThat(asked.getFirst().bodyLength()).isZero(); // the check sees the head only
  }

  @Test
  void aRequestLetInCarriesTheValueToTheHandlerAndKeepsItsBody() {
    OldHost host = new OldHost();
    List<HttpRequest> handled = new ArrayList<>();
    ObjectNode caller = JSON.createObjectNode().put("name", "shop");
    host.listen(
        "POST", "/orders", (r, p) -> handled.add(r), null, keys(Map.of("k1", caller), new ArrayList<>()));
    Reply reply = new Reply();
    host.plain.handle(request("k1"), reply);
    assertThat(reply.sent).isEmpty();
    assertThat(handled.getFirst().letInWith()).isEqualTo(caller);
    assertThat(handled.getFirst().bodyText()).isEqualTo("{\"a\":1}");
  }

  @Test
  void aCheckThatGivesNoVerdictOrThrowsLetsNothingIn() {
    for (HeadCheck broken :
        List.<HeadCheck>of(
            head -> null,
            head -> {
              throw new IllegalStateException("store gone");
            },
            head -> {
              throw new NoClassDefFoundError("a plugin class being replaced");
            })) {
      OldHost host = new OldHost();
      List<HttpRequest> handled = new ArrayList<>();
      host.listen("POST", "/orders", (r, p) -> handled.add(r), null, broken);
      Reply reply = new Reply();
      host.plain.handle(request("k1"), reply);
      assertThat(handled).isEmpty();
      assertThat(reply.sent).singleElement().satisfies(r -> {
        assertThat(r.status()).isEqualTo(503);
        assertThat(r.headers()).containsEntry("Retry-After", "5");
      });
    }
  }

  @Test
  void aStreamingPathIsCheckedTheSameWayBeforeItsBodyIsTouched() {
    OldHost host = new OldHost();
    List<HttpRequest> handled = new ArrayList<>();
    host.listenStreamingBody(
        "POST", "/up", (r, body, p) -> handled.add(r), keys(Map.of(), new ArrayList<>()));
    Reply reply = new Reply();
    InputStream body = new ByteArrayInputStream(new byte[1024]);
    host.streaming.handle(request(null), body, reply);
    assertThat(handled).isEmpty();
    assertThat(reply.sent).extracting(HttpReply::status).containsExactly(401);
    assertThat(((ByteArrayInputStream) body).available()).isEqualTo(1024); // not a byte read
  }

  @Test
  void withoutACheckTheOverloadsListenAsBefore() {
    OldHost host = new OldHost();
    HttpHandler h = (r, p) -> {};
    host.listen("POST", "/orders", h, null, null);
    assertThat(host.plain).isSameAs(h);
  }

  @Test
  void theCarriedValueIsACopy() {
    ObjectNode caller = JSON.createObjectNode().put("plan", "free");
    HeadVerdict v = HeadVerdict.letIn(caller);
    caller.put("plan", "gold");
    assertThat(v.carried().get("plan").asString()).isEqualTo("free");
    HttpRequest r = request("k").withLetInWith(v.carried());
    ((ObjectNode) r.letInWith()).put("plan", "gold");
    assertThat(r.letInWith().get("plan").asString()).isEqualTo("free");
  }
}
