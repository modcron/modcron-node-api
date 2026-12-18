// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The {@code secrets} root: secrets read through paths and templates, and shown by name (0.19). */
class PathSecretsTest {
  static final JsonMapper JSON = JsonMapper.builder().build();

  static JsonNode json(String s) {
    return JSON.readTree(s);
  }

  /** A test message whose node may use some secrets, and that records the names asked for. */
  static final class SecretsMessage implements Message {
    final TestMessage m;
    final java.util.Map<String, String> secrets;
    final List<String> asked = new ArrayList<>();

    SecretsMessage(JsonNode payload, java.util.Map<String, String> secrets) {
      this.m = new TestMessage(payload, Set.of(), 5, List.of(), null);
      this.secrets = secrets;
    }

    @Override
    public String secretValue(String name) {
      asked.add(name);
      return secrets.get(name);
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
      return new SecretsMessage(p, secrets);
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

  static final String KEY = "sk-ant/x y?z&=#%+";

  final SecretsMessage msg =
      new SecretsMessage(
          json("{\"id\":\"a b\"}"),
          Map.of("anthropic", KEY, "pw", "p@ss:w/rd", "my key", "k1", "dot", "..", "hook",
              "https://hooks.test/T0/B1/xyz"));

  @Test
  void secretsIsARootThatNamesOneSecret() {
    assertThat(Path.ROOTS).contains("secrets");
    assertThat(Path.parse("secrets.anthropic").isSecret()).isTrue();
    assertThat(Path.parse("secrets.anthropic").secretName()).isEqualTo("anthropic");
    assertThat(Path.parse("secrets[\"my key\"]").secretName()).isEqualTo("my key");
    assertThat(Path.parse("payload.secrets").isSecret()).isFalse();
    assertThatThrownBy(() -> Path.parse("secrets")).hasMessage("Name the secret: secrets.name, for example secrets.gh.");
    assertThatThrownBy(() -> Path.parse("secrets.a.b"))
        .hasMessageStartingWith("A secret is text: nothing comes after its name");
    assertThatThrownBy(() -> Path.parse("secrets[0]"))
        .hasMessageStartingWith("A secret is text: nothing comes after its name");
    assertThat(Path.isValid("secrets.a[\"b\"]")).isFalse();
  }

  @Test
  void readAndRenderGiveTheValue() {
    assertThat(Path.parse("secrets.anthropic").read(msg).asString()).isEqualTo(KEY);
    assertThat(Path.render("x-api-key: {{secrets.anthropic}}", msg)).isEqualTo("x-api-key: " + KEY);
    assertThat(Path.render("{{{secrets[\"my key\"]}}}", msg)).isEqualTo("k1");
    assertThat(Path.render("{\"k\": {{json secrets.anthropic}}}", msg))
        .isEqualTo("{\"k\": " + JSON.getNodeFactory().stringNode(KEY) + "}");
  }

  @Test
  void aMissingSecretIsAnErrorInTheSameWordsEverywhere() {
    String words =
        "No secret 'nope' for this node: secrets.nope could not be filled in. Add it in"
            + " Settings › Secrets (a server secret must be shared with this namespace).";
    assertThatThrownBy(() -> Path.parse("secrets.nope").read(msg))
        .isInstanceOf(SecretMissing.class)
        .hasMessage(words);
    assertThatThrownBy(() -> Path.render("a {{secrets.nope}} b", msg)).hasMessage(words);
    assertThatThrownBy(() -> Path.renderUrl("https://h.test/{{secrets.nope}}", msg))
        .hasMessage(words);
    assertThatThrownBy(() -> msg.valueAt("secrets.nope")).hasMessage(words);
    // a message the engine did not make has none
    TestMessage plain = new TestMessage(json("{}"), Set.of(), 5, List.of(), null);
    assertThatThrownBy(() -> Path.render("{{secrets.anthropic}}", plain))
        .isInstanceOf(SecretMissing.class);
  }

  @Test
  void aSecretCannotBeWritten() {
    assertThatThrownBy(() -> Path.parse("secrets.anthropic").write(msg, json("1")))
        .hasMessage("A secret cannot be changed by a flow: change it in Settings › Secrets.");
  }

  @Test
  void inAUrlASecretIsEncodedWhereverItStandsAndAWholeFieldIsAsItIs() {
    String enc = Path.encodeComponent(KEY);
    assertThat(Path.renderUrl("https://api.test/v1/{{secrets.anthropic}}?k={{secrets.anthropic}}", msg))
        .isEqualTo("https://api.test/v1/" + enc + "?k=" + enc);
    // before the path: accepted and encoded (user info)
    assertThat(Path.renderUrl("https://me:{{secrets.pw}}@h.test/x", msg))
        .isEqualTo("https://me:p%40ss%3Aw%2Frd@h.test/x");
    assertThat(Path.checkUrlTemplate("https://me:{{secrets.pw}}@h.test/x")).isEmpty();
    // as it is: triple braces anywhere, and a whole field
    assertThat(Path.renderUrl("https://h.test/{{{secrets.pw}}}", msg))
        .isEqualTo("https://h.test/p@ss:w/rd");
    assertThat(Path.renderUrl(" {{secrets.hook}} ", msg)).isEqualTo("https://hooks.test/T0/B1/xyz");
    assertThat(Path.renderUrlPath("/v1/{{secrets.anthropic}}", msg)).isEqualTo("/v1/" + enc);
  }

  @Test
  void aDotSegmentSecretIsRefusedWithoutItsValue() {
    assertThatThrownBy(() -> Path.renderUrl("https://h.test/a/{{secrets.dot}}/b", msg))
        .hasMessage(
            "{{secrets.dot}} would be a dot segment in the URL and could climb out of its path")
        .hasMessageNotContaining("'..'");
  }

  @Test
  void theShownRenderingsNeverReadTheValue() {
    SecretsMessage m =
        new SecretsMessage(json("{\"id\":\"a b\"}"), Map.of("anthropic", KEY));
    assertThat(Path.renderShown("x {{secrets.anthropic}} {{payload.id}} {{secrets.nope}}", m))
        .isEqualTo("x \u2039secret anthropic\u203a a b \u2039secret nope\u203a");
    assertThat(Path.renderShown("{\"k\": {{json secrets.anthropic}}}", m))
        .isEqualTo("{\"k\": \"\u2039secret anthropic\u203a\"}");
    assertThat(Path.renderUrlShown("https://me:{{secrets.pw}}@h.test/{{secrets.anthropic}}?q={{payload.id}}", m))
        .isEqualTo("https://me:\u2039secret pw\u203a@h.test/\u2039secret anthropic\u203a?q=a%20b");
    assertThat(Path.renderUrlShown("{{secrets.hook}}", m)).isEqualTo("\u2039secret hook\u203a");
    assertThat(Path.renderUrlPathShown("/v1/{{secrets.anthropic}}", m))
        .isEqualTo("/v1/\u2039secret anthropic\u203a");
    assertThat(m.asked).isEmpty();
    assertThat(Path.shownSecret("gh")).isEqualTo("\u2039secret gh\u203a");
  }

  @Test
  void templatePathsListSecretsForTheCheck() {
    assertThat(Path.templatePaths("{{secrets.a}} {{{json secrets.b}}}"))
        .containsExactly("secrets.a", "secrets.b");
  }

  @Test
  void aRefusedPathOnlyUrlShowsTheSecretByNameNeverItsValue() {
    SecretsMessage m =
        new SecretsMessage(json("{}"), Map.of("x", "evil.example/k3y", "b", "a\\b9q"));
    assertThatThrownBy(() -> Path.renderUrlPath("{{secrets.x}}", m))
        .hasMessage(
            "A path-only URL must start with '/', '?' or '#' (and not '//'), not '\u2039secret x\u203a'")
        .hasMessageNotContaining("k3y");
    assertThatThrownBy(() -> Path.renderUrlPath("x{{secrets.x}}", m))
        .hasMessageContaining("not 'x\u2039secret x\u203a'")
        .hasMessageNotContaining("k3y");
    assertThatThrownBy(() -> Path.renderUrlPath("/{{{secrets.b}}}?q=1", m))
        .hasMessageContaining("not '/\u2039secret b\u203a?q=1'")
        .hasMessageNotContaining("9q");
  }
}
