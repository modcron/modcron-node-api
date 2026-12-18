// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The {@code vars} root: namespace variables read through paths and templates (0.18). */
class PathVariablesTest {
  static final JsonMapper JSON = JsonMapper.builder().build();

  static JsonNode json(String s) {
    return JSON.readTree(s);
  }

  /** A test message that sees namespace variables and records the misses it is told of. */
  static final class VarsMessage implements Message {
    final TestMessage m;
    final JsonNode vars;
    final List<String> missed = new ArrayList<>();

    VarsMessage(JsonNode payload, JsonNode vars) {
      this.m = new TestMessage(payload, Set.of(), 5, List.of(), null);
      this.vars = vars;
    }

    @Override
    public JsonNode namespaceVariables() {
      return vars;
    }

    @Override
    public void namespaceVariableMissing(String name) {
      missed.add(name);
    }

    public String id() {
      return m.id();
    }

    public String parentId() {
      return m.parentId();
    }

    public String traceId() {
      return m.traceId();
    }

    public JsonNode payload() {
      return m.payload();
    }

    public Set<String> tags() {
      return m.tags();
    }

    public int priority() {
      return m.priority();
    }

    public java.util.Map<String, Attachment> attachments() {
      return m.attachments();
    }

    public ErrorRecord error() {
      return null;
    }

    public List<Hop> history() {
      return List.of();
    }

    public Message withPayload(JsonNode p) {
      return new VarsMessage(p, vars);
    }

    public Message withValueAt(String path, JsonNode value) {
      return Path.parse(path).write(this, value);
    }

    public JsonNode valueAt(String path) {
      return Path.parse(path).read(this);
    }

    public Message withTags(Set<String> t) {
      return this;
    }

    public Message withPriority(int p) {
      return this;
    }

    public Message withAttachment(String name, String contentType, byte[] bytes) {
      throw new UnsupportedOperationException();
    }

    public Message withoutAttachment(String name) {
      return this;
    }

    public Message withReplyHandle(PendingReply reply) {
      return this;
    }

    public Hop previous(int hopsBack) {
      return null;
    }

    public Hop previousByType(String type) {
      return null;
    }

    public Hop previousByName(String name) {
      return null;
    }
  }

  final VarsMessage msg =
      new VarsMessage(
          json("{\"id\":\"a b\"}"),
          json(
              "{\"baseUrl\":\"https://api.test/v1\",\"room\":\"Kitchen\",\"limit\":42,"
                  + "\"on\":true,\"cfg\":{\"max\":3,\"list\":[1,2]},\"a name\":\"x\"}"));

  @Test
  void varsIsARoot() {
    assertThat(Path.ROOTS).contains("vars");
    assertThat(Path.VARIABLES).isEqualTo("vars");
    assertThat(Path.parse("vars.baseUrl").isVariables()).isTrue();
    assertThat(Path.parse("vars.baseUrl").variableName()).isEqualTo("baseUrl");
    assertThat(Path.parse("vars[\"a name\"].x").variableName()).isEqualTo("a name");
    assertThat(Path.parse("vars").variableName()).isNull();
    assertThat(Path.parse("payload.vars").isVariables()).isFalse();
  }

  @Test
  void readsTypedValues() {
    assertThat(msg.valueAt("vars.room").asString()).isEqualTo("Kitchen");
    assertThat(msg.valueAt("vars.limit").asInt()).isEqualTo(42);
    assertThat(msg.valueAt("vars.on").asBoolean()).isTrue();
    assertThat(msg.valueAt("vars.cfg.max").asInt()).isEqualTo(3);
    assertThat(msg.valueAt("vars.cfg.list[1]").asInt()).isEqualTo(2);
    assertThat(msg.valueAt("vars[\"a name\"]").asString()).isEqualTo("x");
    assertThat(msg.valueAt("vars").size()).isEqualTo(6);
  }

  @Test
  void rendersInTemplates() {
    assertThat(Path.render("{{vars.baseUrl}}/api/{{payload.id}}", msg))
        .isEqualTo("https://api.test/v1/api/a b");
    assertThat(Path.render("n={{vars.limit}} {{json vars.room}} {{vars.cfg}}", msg))
        .isEqualTo("n=42 \"Kitchen\" {\"max\":3,\"list\":[1,2]}");
    assertThat(Path.renderUrl("{{{vars.baseUrl}}}/items/{{payload.id}}?r={{vars.room}}", msg))
        .isEqualTo("https://api.test/v1/items/a%20b?r=Kitchen");
    assertThat(Path.renderUrlPath("/rooms/{{vars.room}}", msg)).isEqualTo("/rooms/Kitchen");
    assertThat(Path.checkUrlTemplate("{{{vars.baseUrl}}}/x/{{vars.room}}")).isEmpty();
    assertThat(Path.templatePaths("{{vars.a}} {{json vars.b}}")).containsExactly("vars.a", "vars.b");
  }

  /**
   * In a URL field a namespace variable before the path (a base address) goes in as it is, with no
   * error: it is the operator's configuration, not message data. After the path
   * starts it is encoded like any value; a message's value before the path is still refused.
   */
  @Test
  void aVariableBeforeThePathOfAUrlIsInsertedAsItIs() {
    VarsMessage m =
        new VarsMessage(
            json("{\"id\":\"a b\",\"host\":\"evil.test\"}"),
            json(
                "{\"plain\":\"http://host:8080\",\"withPath\":\"https://host/api/v2\","
                    + "\"q\":\"two words&x=1\",\"seg\":\"a/b\"}"));
    assertThat(Path.renderUrl("{{vars.plain}}/x", m)).isEqualTo("http://host:8080/x");
    // the base's own path stays: where the path starts is read from the template's text only
    assertThat(Path.renderUrl("{{vars.withPath}}/items/{{payload.id}}", m))
        .isEqualTo("https://host/api/v2/items/a%20b");
    assertThat(Path.renderUrl("{{vars.plain}}/s?q={{vars.q}}&p={{vars.seg}}", m))
        .isEqualTo("http://host:8080/s?q=two%20words%26x%3D1&p=a%2Fb");
    assertThat(Path.renderUrl("{{{vars.seg}}}", m)).isEqualTo("a/b");
    assertThat(Path.checkUrlTemplate("{{vars.plain}}/x")).isEmpty();
    assertThat(Path.checkUrlTemplate("{{vars.withPath}}/items/{{payload.id}}?q={{vars.q}}"))
        .isEmpty();
    // a message's value before the path is refused as before
    assertThat(Path.checkUrlTemplate("{{payload.host}}/x")).hasSize(1);
    assertThatThrownBy(() -> Path.renderUrl("https://{{payload.host}}/x", m))
        .hasMessageContaining("{{{payload.host}}}");
    // a path-only URL has nothing before its path: a variable is encoded there
    assertThat(Path.renderUrlPath("/f/{{vars.seg}}", m)).isEqualTo("/f/a%2Fb");
  }

  @Test
  void aMissingVariableInsertsNothingAndIsToldOnce() {
    assertThat(Path.render("[{{vars.nope}}]", msg)).isEqualTo("[]");
    assertThat(Path.render("{{json vars.nope}}", msg)).isEqualTo("null");
    assertThat(msg.valueAt("vars.nope.deeper")).isNull();
    assertThat(msg.missed).containsExactly("nope", "nope", "nope");
    // a missing field inside a set variable is not a missing variable
    assertThat(msg.valueAt("vars.cfg.nope")).isNull();
    assertThat(msg.missed).hasSize(3);
  }

  @Test
  void aMessageWithoutVariablesReadsNothing() {
    Message plain = new TestMessage(json("{}"), Set.of(), 5, List.of(), null);
    assertThat(plain.namespaceVariables()).isNull();
    assertThat(Path.render("[{{vars.baseUrl}}]", plain)).isEqualTo("[]");
    assertThat(plain.valueAt("vars")).isNull();
  }

  @Test
  void variablesAreReadOnly() {
    assertThatThrownBy(() -> msg.withValueAt("vars.room", json("\"Hall\"")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("A variable cannot be changed by a flow (vars.room): change it in Settings › Variables.");
    assertThatThrownBy(() -> msg.withValueAt("vars", json("{}")))
        .hasMessageContaining("cannot be changed by a flow (vars)");
    assertThat(msg.valueAt("vars.room").asString()).isEqualTo("Kitchen");
  }
}
