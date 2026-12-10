// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;

class PathTest {
  static final JsonMapper JSON = JsonMapper.builder().build();
  static final JsonNodeFactory F = JsonNodeFactory.instance;

  static JsonNode json(String s) {
    return JSON.readTree(s);
  }

  static Hop hop(String name, String type, String payload) {
    return new Hop(
        "id-" + name, name, type, "out", Instant.EPOCH, json(payload), Set.of(), 5, Map.of());
  }

  final Message msg =
      new TestMessage(
          json("{\"customer\":{\"id\":7},\"items\":[{\"price\":3}],\"content-type\":\"x\"}"),
          Set.of("a"),
          4,
          List.of(
              hop("Receive", "http-in", "{\"body\":1}"),
              hop("Fetch customer", "http-request", "{\"x\":2}")),
          null);

  @Test
  void readsPayloadFieldsAndIndexes() {
    assertThat(msg.valueAt("payload.customer.id").asInt()).isEqualTo(7);
    assertThat(msg.valueAt("payload.items[0].price").asInt()).isEqualTo(3);
    assertThat(msg.valueAt("payload[\"content-type\"]").asString()).isEqualTo("x");
    assertThat(msg.valueAt("payload.missing.deeper")).isNull();
    assertThat(msg.valueAt("payload.items[5]")).isNull();
    assertThat(msg.valueAt("priority").asInt()).isEqualTo(4);
    assertThat(msg.valueAt("tags").get(0).asString()).isEqualTo("a");
    assertThat(msg.valueAt("traceId").asString()).isEqualTo("t1");
    assertThat(msg.valueAt("error")).isNull();
  }

  @Test
  void readsAnErrorsDetailsAndLeavesThemOutWhenThereAreNone() {
    Instant at = Instant.EPOCH;
    var with =
        new TestMessage(
            F.objectNode(),
            Set.of(),
            5,
            List.of(),
            new ErrorRecord("n", "N", "broke off", false, at, json("{\"bytes\":812}")));
    assertThat(with.valueAt("error.details.bytes").asInt()).isEqualTo(812);
    var without =
        new TestMessage(
            F.objectNode(), Set.of(), 5, List.of(), new ErrorRecord("n", "N", "x", false, at));
    assertThat(without.valueAt("error.what").asString()).isEqualTo("x");
    assertThat(without.valueAt("error").has("details")).isFalse();
  }

  @Test
  void readsHistory() {
    assertThat(msg.valueAt("history[-1].payload.x").asInt()).isEqualTo(2);
    assertThat(msg.valueAt("history[-2].nodeName").asString()).isEqualTo("Receive");
    assertThat(msg.valueAt("history[\"Fetch customer\"].payload.x").asInt()).isEqualTo(2);
    assertThat(msg.valueAt("history[type:http-in].payload.body").asInt()).isEqualTo(1);
    assertThat(msg.valueAt("history[-3]")).isNull();
    assertThat(msg.valueAt("history").size()).isEqualTo(2);
  }

  @Test
  void writesCopyingOnlyThePath() {
    Message out = msg.withValueAt("payload.customer.name", F.stringNode("Ann"));
    assertThat(out.valueAt("payload.customer.name").asString()).isEqualTo("Ann");
    assertThat(msg.valueAt("payload.customer.name")).isNull();
    assertThat(out.payload().get("items")).isSameAs(msg.payload().get("items"));

    Message created = msg.withValueAt("payload.a.b.c", F.numberNode(1));
    assertThat(created.valueAt("payload.a.b.c").asInt()).isEqualTo(1);

    Message appended = msg.withValueAt("payload.items[1]", F.numberNode(9));
    assertThat(appended.valueAt("payload.items[1]").asInt()).isEqualTo(9);
    assertThatThrownBy(() -> msg.withValueAt("payload.items[3]", F.numberNode(9)))
        .isInstanceOf(IllegalArgumentException.class);

    assertThat(msg.withValueAt("priority", F.numberNode(0)).priority()).isZero();
    assertThat(msg.withValueAt("tags", json("[\"x\",\"y\"]")).tags())
        .containsExactlyInAnyOrder("x", "y");
    assertThat(msg.withValueAt("payload", F.stringNode("whole")).payload().asString())
        .isEqualTo("whole");
    assertThat(msg.withValueAt("payload.customer", null).valueAt("payload.customer")).isNull();
  }

  @Test
  void refusesBadPathsAndWrites() {
    assertThatThrownBy(() -> Path.parse("body.x")).hasMessageContaining("Unknown path root");
    assertThatThrownBy(() -> Path.parse("payload.items[-1]")).hasMessageContaining("history only");
    assertThatThrownBy(() -> Path.parse("payload[type:x]")).hasMessageContaining("history only");
    assertThatThrownBy(() -> Path.parse("payload.")).isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Path.parse("payload[\"x"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> msg.withValueAt("history[-1].payload", F.nullNode()))
        .hasMessageContaining("Only payload");
    assertThat(Path.isValid("payload.a_b-c[2][\"d e\"]")).isTrue();
  }

  @Test
  void rendersTemplates() {
    assertThat(
            Path.render(
                "Customer {{payload.customer.id}} / {{payload.customer}} / {{payload.none}}", msg))
        .isEqualTo("Customer 7 / {\"id\":7} / ");
    assertThat(Path.render("literal \\{{ here", msg)).isEqualTo("literal {{ here");
    assertThat(Path.templatePaths("a {{ payload.x }} b {{tags}}"))
        .containsExactly("payload.x", "tags");
  }

  // ------------------------------------------------------------ templates in URLs

  final Message urlMsg =
      new TestMessage(
          json(
              "{\"city\":\"New York\",\"slash\":\"a/b\",\"q\":\"a?b\",\"amp\":\"a&b=c\","
                  + "\"hash\":\"a#b\",\"pct\":\"100%\",\"plus\":\"a+b\",\"e\":\"café\","
                  + "\"tokyo\":\"東京\",\"emoji\":\"😀\",\"enc\":\"a%20b\",\"n\":42,"
                  + "\"obj\":{\"a\":1},\"nul\":null,\"host\":\"example.com\",\"port\":8443,"
                  + "\"url\":\"https://example.com/x?y=1 2\",\"base\":\"https://api.test/v1\","
                  + "\"user\":\"ann\",\"empty\":\"\",\"unreserved\":\"AZaz09-._~\"}"),
          Set.of(),
          4,
          List.of(),
          null);

  String url(String template) {
    return Path.renderUrl(template, urlMsg);
  }

  @Test
  void renderUrlEncodesValuesInThePath() {
    assertThat(url("https://h/w/{{payload.city}}")).isEqualTo("https://h/w/New%20York");
    assertThat(url("https://h/{{payload.slash}}")).isEqualTo("https://h/a%2Fb");
    assertThat(url("https://h/{{payload.q}}")).isEqualTo("https://h/a%3Fb");
    assertThat(url("https://h/{{payload.amp}}")).isEqualTo("https://h/a%26b%3Dc");
    assertThat(url("https://h/{{payload.hash}}")).isEqualTo("https://h/a%23b");
    assertThat(url("https://h/{{payload.pct}}")).isEqualTo("https://h/100%25");
    assertThat(url("https://h/{{payload.plus}}")).isEqualTo("https://h/a%2Bb");
    assertThat(url("https://h/{{payload.unreserved}}")).isEqualTo("https://h/AZaz09-._~");
  }

  @Test
  void renderUrlEncodesNonAsciiAsUtf8() {
    assertThat(url("https://h/{{payload.e}}")).isEqualTo("https://h/caf%C3%A9");
    assertThat(url("https://h/{{payload.tokyo}}")).isEqualTo("https://h/%E6%9D%B1%E4%BA%AC");
    assertThat(url("https://h/{{payload.emoji}}")).isEqualTo("https://h/%F0%9F%98%80");
  }

  @Test
  void renderUrlEncodesAnAlreadyEncodedValueAgain() {
    assertThat(url("https://h/{{payload.enc}}")).isEqualTo("https://h/a%2520b");
    assertThat(url("https://h/{{{payload.enc}}}")).isEqualTo("https://h/a%20b");
  }

  @Test
  void renderUrlTurnsNonTextValuesIntoJsonThenEncodes() {
    assertThat(url("https://h/n/{{payload.n}}")).isEqualTo("https://h/n/42");
    assertThat(url("https://h/?o={{payload.obj}}")).isEqualTo("https://h/?o=%7B%22a%22%3A1%7D");
    assertThat(url("https://h/?o={{{payload.obj}}}")).isEqualTo("https://h/?o={\"a\":1}");
  }

  @Test
  void renderUrlInsertsNothingForNullAndMissingValues() {
    assertThat(url("https://h/a/{{payload.nul}}/b")).isEqualTo("https://h/a//b");
    assertThat(url("https://h/a/{{payload.none}}/b")).isEqualTo("https://h/a//b");
    assertThat(url("https://h/a?x={{{payload.none.deeper}}}")).isEqualTo("https://h/a?x=");
    assertThat(url("{{payload.none}}")).isEmpty();
    assertThat(url("https://{{{payload.none}}}/a")).isEqualTo("https:///a");
    // The same as Path.render.
    assertThat(Path.render("[{{payload.nul}}][{{payload.none}}]", urlMsg)).isEqualTo("[][]");
  }

  @Test
  void renderUrlInsertsAWholeFieldPlaceholderAsItIs() {
    assertThat(url("{{payload.url}}")).isEqualTo("https://example.com/x?y=1 2");
    assertThat(url("  {{{payload.url}}}  ")).isEqualTo("https://example.com/x?y=1 2");
    assertThat(url("{{ payload.url }}")).isEqualTo("https://example.com/x?y=1 2");
  }

  @Test
  void renderUrlRefusesADoublePlaceholderBeforeThePath() {
    assertThatThrownBy(() -> url("https://{{payload.host}}/a"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "{{payload.host}} is in the host part of the URL; write {{{payload.host}}} to insert"
                + " it as it is");
    assertThatThrownBy(() -> url("https://api.{{payload.host}}?x=1"))
        .hasMessageContaining("the host part");
    assertThatThrownBy(() -> url("https://example.com:{{payload.port}}/a"))
        .hasMessageStartingWith("{{payload.port}} is in the port of the URL");
    assertThatThrownBy(() -> url("https://{{payload.user}}@example.com/a"))
        .hasMessageContaining("the user info");
    assertThatThrownBy(() -> url("{{payload.base}}://example.com/a"))
        .hasMessageContaining("the scheme");
    assertThatThrownBy(() -> url("https://example.com{{payload.slash}}"))
        .hasMessageContaining("the host part");
    // No scheme: everything before the first '/', '?' or '#' counts.
    assertThatThrownBy(() -> url("{{payload.base}}/users/{{payload.user}}"))
        .hasMessage(
            "{{payload.base}} is before the first '/', '?' or '#' of the URL; write"
                + " {{{payload.base}}} to insert it as it is");
  }

  @Test
  void renderUrlAppliesTheHostRuleToAProtocolRelativeUrl() {
    assertThatThrownBy(() -> url("//{{payload.host}}/items"))
        .hasMessage(
            "{{payload.host}} is in the host part of the URL; write {{{payload.host}}} to insert"
                + " it as it is");
    assertThatThrownBy(() -> url("  //h:{{payload.port}}/items"))
        .hasMessageContaining("in the port of the URL");
    assertThat(url("//{{{payload.host}}}/items")).isEqualTo("//example.com/items");
    assertThat(url("//{{{payload.host}}}/w/{{payload.city}}"))
        .isEqualTo("//example.com/w/New%20York");
    assertThat(Path.checkUrlTemplate("//{{payload.host}}/items")).hasSize(1);
    assertThat(Path.checkUrlTemplate("//{{{payload.host}}}/items")).isEmpty();
  }

  @Test
  void renderUrlInsertsATriplePlaceholderBeforeThePathAsItIs() {
    assertThat(url("https://{{{payload.host}}}/w/{{payload.city}}"))
        .isEqualTo("https://example.com/w/New%20York");
    assertThat(url("https://{{{payload.host}}}:{{{payload.port}}}/a"))
        .isEqualTo("https://example.com:8443/a");
    assertThat(url("https://{{{payload.user}}}@{{{payload.host}}}/"))
        .isEqualTo("https://ann@example.com/");
    assertThat(url("{{{payload.base}}}/cities/{{payload.city}}"))
        .isEqualTo("https://api.test/v1/cities/New%20York");
    assertThat(url("{{{payload.base}}}?q={{payload.amp}}"))
        .isEqualTo("https://api.test/v1?q=a%26b%3Dc");
  }

  @Test
  void renderUrlEncodesInTheQueryAndTheFragment() {
    assertThat(url("https://h/search?q={{payload.city}}&c={{payload.amp}}"))
        .isEqualTo("https://h/search?q=New%20York&c=a%26b%3Dc");
    assertThat(url("https://h?q={{payload.plus}}")).isEqualTo("https://h?q=a%2Bb");
    assertThat(url("https://h/p#{{payload.hash}}")).isEqualTo("https://h/p#a%23b");
    assertThat(url("https://h#{{payload.city}}")).isEqualTo("https://h#New%20York");
    // A '://' inside the query does not make the text before it a scheme.
    assertThat(url("{{{payload.base}}}?next=https://x/{{payload.slash}}"))
        .isEqualTo("https://api.test/v1?next=https://x/a%2Fb");
  }

  @Test
  void renderUrlHandlesSeveralPlaceholdersAndLeavesItsOwnTextAlone() {
    assertThat(
            url(
                "https://{{{payload.host}}}/{{payload.tokyo}}/{{payload.n}}"
                    + "?a={{payload.city}}&b={{{payload.enc}}}#{{payload.e}}"))
        .isEqualTo("https://example.com/%E6%9D%B1%E4%BA%AC/42?a=New%20York&b=a%20b#caf%C3%A9");
    assertThat(url("https://h/a b/{{payload.n}}")).isEqualTo("https://h/a b/42");
    assertThat(url("https://h/\\{{x}}/{{payload.n}}")).isEqualTo("https://h/{{x}}/42");
    assertThat(url("https://h/plain")).isEqualTo("https://h/plain");
    assertThat(Path.renderUrl(null, urlMsg)).isNull();
  }

  @Test
  void renderUrlRefusesBadTemplates() {
    assertThatThrownBy(() -> url("https://h/{{payload.n")).hasMessageContaining("Unclosed '{{'");
    assertThatThrownBy(() -> url("https://h/{{{payload.n}}"))
        .hasMessageContaining("Unclosed '{{{'");
    assertThatThrownBy(() -> url("https://h/{{body.n}}")).hasMessageContaining("Unknown path root");
  }

  @Test
  void tripleBracesAreOnePlaceholderNotABraceAndADouble() {
    assertThat(Path.render("{{{payload.n}}}", urlMsg)).isEqualTo("42");
    assertThat(Path.render("x{{{payload.city}}}y", urlMsg)).isEqualTo("xNew Yorky");
    assertThat(Path.render("{{{ payload.obj }}}", urlMsg)).isEqualTo("{\"a\":1}");
    // A stray '}' is text.
    assertThat(Path.render("{\"n\":{{payload.n}}}", urlMsg)).isEqualTo("{\"n\":42}");
    assertThat(Path.render("{{{payload.n}}}}", urlMsg)).isEqualTo("42}");
    assertThat(Path.render("} {{payload.n}} }}", urlMsg)).isEqualTo("} 42 }}");
    assertThat(Path.render("{ {{payload.n}}}", urlMsg)).isEqualTo("{ 42}");
    assertThat(url("https://h/{{payload.n}}}")).isEqualTo("https://h/42}");
    assertThat(Path.render("\\{{{payload.n}}", urlMsg)).isEqualTo("{{{payload.n}}");
    assertThatThrownBy(() -> Path.render("{{{payload.n}}", urlMsg))
        .hasMessageContaining("Unclosed '{{{'");
  }

  @Test
  void templatePathsReportsBothForms() {
    assertThat(Path.templatePaths("https://{{{ payload.host }}}/{{payload.a}}?b={{{payload.b}}}"))
        .containsExactly("payload.host", "payload.a", "payload.b");
    assertThat(Path.templatePaths("{\"n\":{{payload.n}}} }")).containsExactly("payload.n");
    assertThat(Path.templatePaths("\\{{{payload.n}}")).isEmpty();
    assertThat(Path.templatePaths("a {{{payload.x")).containsExactly("payload.x");
    assertThat(Path.templatePaths("a {{{payload.x}}")).containsExactly("payload.x}}");
  }

  /**
   * Path.render exactly as it was before relative URL templates, to check nothing changed for
   * existing templates.
   */
  static String oldRender(String template, Message message) {
    if (template == null || template.indexOf('{') < 0) {
      return template;
    }
    StringBuilder out = new StringBuilder();
    int i = 0;
    while (i < template.length()) {
      if (template.startsWith("\\{{", i)) {
        out.append("{{");
        i += 3;
      } else if (template.startsWith("{{", i)) {
        int end = template.indexOf("}}", i + 2);
        if (end < 0) {
          throw new IllegalArgumentException("Unclosed '{{' in text");
        }
        JsonNode v = Path.parse(template.substring(i + 2, end)).read(message);
        if (v != null && !v.isNull()) {
          out.append(v.isString() ? v.asString() : v.toString());
        }
        i = end + 2;
      } else {
        out.append(template.charAt(i));
        i++;
      }
    }
    return out.toString();
  }

  static String outcome(java.util.concurrent.Callable<String> c) {
    try {
      return "ok:" + c.call();
    } catch (Exception e) {
      return e.getClass().getSimpleName() + ":" + e.getMessage();
    }
  }

  @Test
  void renderIsUnchangedForTemplatesThatWorkedBefore() {
    List<String> templates =
        List.of(
            "",
            "plain",
            "{",
            "}",
            "{}",
            "{{}}",
            "{{ }}",
            "{{payload.city}}",
            "{{ payload.city }}",
            "a {{payload.n}} b {{payload.obj}} c {{payload.none}} d {{payload.nul}}",
            "{\"a\":{{payload.n}}}",
            "{\"a\":{\"b\":{{payload.obj}}}}",
            "{\"a\":\"{{payload.city}}\"}}",
            "\\{{payload.n}}",
            "\\{{{payload.n}}",
            "\\{{\\{{",
            "{ {{payload.n}} }",
            "{{payload.n}}}}}}",
            "}}{{payload.n}}",
            "{{payload.n",
            "{{body.x}}",
            "{{payload[\"a}\"]}}",
            "{{payload[\"{{{\"]}}",
            "https://h/{{payload.city}}?q={{payload.amp}}",
            "{{payload.n}}{{payload.n}}",
            "{{payload.tokyo}}{{payload.emoji}}");
    for (String t : templates) {
      assertThat(outcome(() -> Path.render(t, urlMsg)))
          .as(t)
          .isEqualTo(outcome(() -> oldRender(t, urlMsg)));
    }
    // Every template with "{{{" failed before; now it means {{path}}.
    assertThat(outcome(() -> oldRender("{{{payload.n}}}", urlMsg)))
        .startsWith("IllegalArgumentException");
  }

  // ------------------------------------------------- relative URL templates and checks

  final Message relMsg =
      new TestMessage(
          json(
              "{\"id\":\"AA/b c\",\"path\":\"/a/b\",\"rel\":\"a/b\",\"q\":\"x&y\","
                  + "\"full\":\"/me?x=1\",\"at\":\"@evil.example/x\",\"host\":\"evil.example\","
                  + "\"abs\":\"https://evil.example/x\",\"dbl\":\"//evil.example/x\","
                  + "\"empty\":\"\"}"),
          Set.of(),
          4,
          List.of(),
          null);

  String rel(String template) {
    return Path.renderUrlPath(template, relMsg);
  }

  @Test
  void renderUrlPathEncodesEveryDoublePlaceholder() {
    assertThat(rel("/me/messages/{{payload.id}}")).isEqualTo("/me/messages/AA%2Fb%20c");
    assertThat(rel("{{{payload.path}}}?x={{payload.q}}")).isEqualTo("/a/b?x=x%26y");
    assertThat(rel("/files/{{payload.rel}}")).isEqualTo("/files/a%2Fb");
    assertThat(rel("/files/{{{payload.rel}}}")).isEqualTo("/files/a/b");
    assertThat(rel("?x={{payload.q}}")).isEqualTo("?x=x%26y");
    assertThat(rel("/me#{{payload.q}}")).isEqualTo("/me#x%26y");
    assertThat(rel("/x/{{payload.none}}")).isEqualTo("/x/");
    assertThat(rel("  /me  ")).isEqualTo("/me");
    assertThat(rel("")).isEmpty();
    assertThat(rel("{{payload.none}}")).isEmpty();
    assertThat(rel("{{payload.empty}}?x={{payload.q}}")).isEqualTo("?x=x%26y");
    assertThat(Path.renderUrlPath(null, relMsg)).isNull();
    // A whole-field placeholder is still inserted as it is.
    assertThat(rel("{{payload.full}}")).isEqualTo("/me?x=1");
    assertThat(rel(" {{{payload.path}}} ")).isEqualTo("/a/b");
    // The same kind of template under renderUrl is refused: there it is before the path.
    assertThatThrownBy(() -> Path.renderUrl("{{payload.path}}?x={{payload.q}}", relMsg))
        .hasMessageContaining("{{{payload.path}}}");
    assertThatThrownBy(() -> rel("/x/{{payload.q")).hasMessageContaining("Unclosed '{{'");
  }

  @Test
  void renderUrlPathRefusesAResultThatDoesNotStartWithSlashQuestionMarkOrHash() {
    // {{payload.path}} = "/a/b" is encoded, so it starts with %2F.
    assertThatThrownBy(() -> rel("{{payload.path}}?x={{payload.q}}"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(
            "A path-only URL must start with '/', '?' or '#' (and not '//'), not"
                + " '%2Fa%2Fb?x=x%26y'");
    assertThatThrownBy(() -> rel("{{{payload.at}}}")).hasMessageEndingWith("'@evil.example/x'");
    assertThatThrownBy(() -> rel("{{payload.host}}")).hasMessageEndingWith("'evil.example'");
    assertThatThrownBy(() -> rel("{{{payload.abs}}}"))
        .hasMessageEndingWith("'https://evil.example/x'");
    assertThatThrownBy(() -> rel("{{{payload.abs}}}?a=1"))
        .hasMessageEndingWith("'https://evil.example/x?a=1'");
    assertThatThrownBy(() -> rel("{{{payload.dbl}}}")).hasMessageEndingWith("'//evil.example/x'");
    assertThatThrownBy(() -> rel("//evil.example/{{payload.q}}"))
        .hasMessageEndingWith("'//evil.example/x%26y'");
    assertThatThrownBy(() -> rel("/{{{payload.dbl}}}")).hasMessageContaining("'///evil");
    assertThatThrownBy(() -> rel("me/messages")).hasMessageEndingWith("'me/messages'");
    assertThatThrownBy(() -> rel("{{{payload.rel}}}")).hasMessageEndingWith("'a/b'");
  }

  @Test
  void checkUrlTemplateReportsWhatDependsOnlyOnTheTemplate() {
    assertThat(Path.checkUrlTemplate("https://{{{payload.h}}}/a/{{payload.b}}?c={{payload.c}}"))
        .isEmpty();
    assertThat(Path.checkUrlTemplate("{{payload.url}}")).isEmpty();
    assertThat(Path.checkUrlTemplate(" {{{payload.url}}} ")).isEmpty();
    assertThat(Path.checkUrlTemplate(null)).isEmpty();
    assertThat(Path.checkUrlTemplate("")).isEmpty();
    assertThat(Path.checkUrlTemplate("https://{{payload.host}}/a"))
        .containsExactly(
            "{{payload.host}} is in the host part of the URL; write {{{payload.host}}} to insert"
                + " it as it is");
    assertThat(
            Path.checkUrlTemplate(
                "{{payload.s}}://{{payload.u}}@{{payload.h}}:{{payload.p}}"
                    + "/{{body.x}}/{{payload.ok}}"))
        .containsExactly(
            "{{payload.s}} is in the scheme of the URL; write {{{payload.s}}} to insert it as it"
                + " is",
            "{{payload.u}} is in the user info of the URL; write {{{payload.u}}} to insert it as"
                + " it is",
            "{{payload.h}} is in the host part of the URL; write {{{payload.h}}} to insert it as"
                + " it is",
            "{{payload.p}} is in the port of the URL; write {{{payload.p}}} to insert it as it is",
            "Invalid path in {{body.x}}: Unknown path root 'body'; expected one of "
                + Path.ROOTS.stream().sorted().toList());
    assertThat(Path.checkUrlTemplate("https://h/{{payload.a}}/{{payload.b"))
        .containsExactly("Unclosed '{{' in text");
    assertThat(Path.checkUrlTemplate("https://h/{{body}}/{{{payload.b}}"))
        .hasSize(2)
        .first()
        .isEqualTo("Unclosed '{{{' in text");
    assertThat(Path.checkUrlTemplate("{{payload.base}}/x"))
        .singleElement()
        .asString()
        .startsWith("{{payload.base}} is before the first '/'");
    assertThat(Path.checkUrlTemplate("{{body.x}}")).hasSize(1);
  }

  @Test
  void checkUrlPathTemplateHasNoHostRuleButChecksTheStart() {
    assertThat(Path.checkUrlPathTemplate("/me/messages/{{payload.id}}")).isEmpty();
    assertThat(Path.checkUrlPathTemplate("{{{payload.path}}}?x={{payload.q}}")).isEmpty();
    assertThat(Path.checkUrlPathTemplate("  ?x={{payload.q}}")).isEmpty();
    assertThat(Path.checkUrlPathTemplate("#{{payload.q}}")).isEmpty();
    assertThat(Path.checkUrlPathTemplate("{{payload.full}}")).isEmpty();
    assertThat(Path.checkUrlPathTemplate("")).isEmpty();
    assertThat(Path.checkUrlPathTemplate(null)).isEmpty();
    assertThat(Path.checkUrlPathTemplate("{{payload.path}}?x={{payload.q}}"))
        .containsExactly(
            "{{payload.path}} starts the path-only URL, but its value is encoded and so cannot"
                + " start with '/'; write {{{payload.path}}} to insert it as it is");
    assertThat(Path.checkUrlPathTemplate("//evil.example/{{payload.q}}"))
        .containsExactly("A path-only URL must not start with '//': that names another host");
    assertThat(Path.checkUrlPathTemplate("me/{{payload.q}}"))
        .containsExactly("A path-only URL must start with '/', '?' or '#', not 'me/'");
    assertThat(Path.checkUrlPathTemplate("{{body.x}}?{{payload.q"))
        .containsExactly(
            "Unclosed '{{' in text",
            "Invalid path in {{body.x}}: Unknown path root 'body'; expected one of "
                + Path.ROOTS.stream().sorted().toList(),
            "{{body.x}} starts the path-only URL, but its value is encoded and so cannot start"
                + " with '/'; write {{{body.x}}} to insert it as it is");
    assertThat(Path.checkUrlTemplate("{{payload.path}}?x={{payload.q}}")).hasSize(1);
  }

  @Test
  void checkAgreesWithRender() {
    for (String t :
        List.of(
            "https://{{payload.id}}/x",
            "https://{{{payload.id}}}/{{payload.q}}",
            "{{payload.path}}?x={{payload.q}}",
            "{{{payload.path}}}?x={{payload.q}}",
            "{{payload.full}}",
            "/a/{{payload.q",
            "/a/{{bad.x}}",
            "//h/{{payload.q}}",
            "me/{{payload.q}}",
            "/me/{{payload.id}}",
            "x{{payload.q}}")) {
      assertThat(Path.checkUrlTemplate(t).isEmpty())
          .as(t)
          .isEqualTo(outcome(() -> Path.renderUrl(t, relMsg)).startsWith("ok:"));
      assertThat(Path.checkUrlPathTemplate(t).isEmpty())
          .as(t)
          .isEqualTo(outcome(() -> Path.renderUrlPath(t, relMsg)).startsWith("ok:"));
    }
  }

  @Test
  void renderUrlPathRefusesABackslashBeforeTheQuery() {
    Message m =
        new TestMessage(
            json("{\"bs\":\"/\\\\evil.example/x\",\"mid\":\"/a\\\\b\",\"q\":\"a\\\\b\"}"),
            Set.of(),
            4,
            List.of(),
            null);
    assertThatThrownBy(() -> Path.renderUrlPath("{{{payload.bs}}}", m))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("must not hold a '\\'")
        .hasMessageEndingWith("'/\\evil.example/x'");
    assertThatThrownBy(() -> Path.renderUrlPath("{{payload.bs}}", m)) // whole field: as it is
        .hasMessageContaining("must not hold a '\\'");
    assertThatThrownBy(() -> Path.renderUrlPath("/x{{{payload.mid}}}", m))
        .hasMessageContaining("must not hold a '\\'");
    assertThatThrownBy(() -> Path.renderUrlPath("/\\evil.example/x", m))
        .hasMessageContaining("must not hold a '\\'");
    // Encoded, a backslash is %5C and harmless; after ? or # it is not checked.
    assertThat(Path.renderUrlPath("/x/{{payload.bs}}", m)).isEqualTo("/x/%2F%5Cevil.example%2Fx");
    assertThat(Path.renderUrlPath("/x?q={{{payload.q}}}", m)).isEqualTo("/x?q=a\\b");
    assertThat(Path.renderUrlPath("/x#\\y", m)).isEqualTo("/x#\\y");
    // The check sees a backslash in the template's own text.
    assertThat(Path.checkUrlPathTemplate("/\\evil.example/x"))
        .containsExactly(
            "A path-only URL must not hold a '\\' before its query, as some parsers read it as"
                + " '/'");
    assertThat(Path.checkUrlPathTemplate("/x?q=\\")).isEmpty();
    assertThat(Path.checkUrlTemplate("https://h/\\x")).isEmpty(); // renderUrl: not this rule
  }

  @Test
  void aDotSegmentValueIsRefusedInUrls() {
    Message m =
        new TestMessage(
            json("{\"one\":\".\",\"two\":\"..\",\"three\":\"...\",\"name\":\"a.b\"}"),
            Set.of(),
            4,
            List.of(),
            null);
    assertThatThrownBy(() -> Path.renderUrl("https://h/me/{{payload.two}}/x", m))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("{{payload.two}} is '..'");
    assertThatThrownBy(() -> Path.renderUrl("https://h/me/{{payload.one}}", m))
        .hasMessageStartingWith("{{payload.one}} is '.'");
    assertThatThrownBy(() -> Path.renderUrlPath("/me/{{ payload.two }}", m))
        .hasMessageStartingWith("{{payload.two}} is '..'");
    assertThatThrownBy(() -> Path.renderUrlPath("/me?x={{payload.two}}", m))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(Path.renderUrlPath("/me/{{payload.three}}/{{payload.name}}", m))
        .isEqualTo("/me/.../a.b");
    // {{{ }}} is inserted as it is: the node type's own address check is the guard there.
    assertThat(Path.renderUrlPath("/me/{{{payload.two}}}", m)).isEqualTo("/me/..");
    assertThat(Path.render("{{payload.two}}", m)).isEqualTo("..");
  }

  /** A history entry's attachment a later node removed: its description, not its data. */
  static final class Released implements Attachment {
    @Override
    public String name() {
      return "call.mp3";
    }

    @Override
    public String contentType() {
      return "audio/mpeg";
    }

    @Override
    public long size() {
      return 24L << 20;
    }

    @Override
    public String checksum() {
      return "ab12";
    }

    @Override
    public java.io.InputStream openStream() {
      throw new AttachmentNotKept(this);
    }

    @Override
    public java.nio.ByteBuffer asReadOnlyBuffer() {
      throw new AttachmentNotKept(this);
    }

    @Override
    public byte[] copyBytes() {
      throw new AttachmentNotKept(this);
    }

    @Override
    public byte[] bytesDoNotModify() {
      throw new AttachmentNotKept(this);
    }

    @Override
    public boolean kept() {
      return false;
    }

    @Override
    public String removedBy() {
      return "Speech to Text";
    }
  }

  @Test
  void aHistoryAttachmentNoLongerKeptIsListedAsSuchAndItsWordsSayWhoRemovedIt() {
    Hop h =
        new Hop(
            "id-rec",
            "Recording",
            "rec",
            "out",
            Instant.EPOCH,
            json("{}"),
            Set.of(),
            5,
            Map.of("call.mp3", new Released()));
    Message m = new TestMessage(json("{}"), Set.of(), 4, List.of(h), null);
    JsonNode a = m.valueAt("history[0].attachments[\"call.mp3\"]");
    assertThat(a.path("size").asLong()).isEqualTo(24L << 20);
    assertThat(a.path("kept").asBoolean(true)).isFalse();
    assertThat(a.path("removedBy").asString()).isEqualTo("Speech to Text");
    assertThat(m.valueAt("attachments")).isEmpty(); // a kept one lists neither
    assertThatThrownBy(() -> new Released().copyBytes())
        .isInstanceOf(AttachmentNotKept.class)
        .hasMessage(
            "The data of attachment 'call.mp3' (audio/mpeg, 24 MiB) is no longer kept: 'Speech"
                + " to Text' removed it from the message, and the message's history keeps only its"
                + " description");
  }

  @Test
  void theJsonFormAlwaysInsertsJson() {
    Message m =
        new TestMessage(
            json(
                "{\"text\":\"say \\\"hi\\\"\\nand go\",\"n\":4.5,\"b\":true,\"o\":{\"a\":[1]},"
                    + "\"l\":[\"x\"],\"nul\":null}"),
            Set.of(),
            4,
            List.of(),
            null);
    String out =
        Path.render(
            "{\"t\": {{json payload.text}}, \"n\": {{json payload.n}}, \"b\": {{ json  payload.b"
                + " }}, \"o\": {{{json payload.o}}}, \"l\": {{json payload.l}}, \"nul\": {{json"
                + " payload.nul}}, \"none\": {{json payload.none.deeper}}}",
            m);
    assertThat(out)
        .isEqualTo(
            "{\"t\": \"say \\\"hi\\\"\\nand go\", \"n\": 4.5, \"b\": true, \"o\": {\"a\":[1]},"
                + " \"l\": [\"x\"], \"nul\": null, \"none\": null}");
    assertThat(json(out).path("t").asString()).isEqualTo("say \"hi\"\nand go");
    // the plain form is unchanged: a string as it is, absent as nothing
    assertThat(Path.render("[{{payload.text}}][{{payload.nul}}]", m))
        .isEqualTo("[say \"hi\"\nand go][]");
  }

  @Test
  void jsonNeedsTheSpaceSoJsonAloneOrJsonDotIsAPath() {
    assertThatThrownBy(() -> Path.render("{{json}}", msg))
        .hasMessageContaining("Unknown path root 'json'");
    assertThatThrownBy(() -> Path.render("{{json.x}}", msg))
        .hasMessageContaining("Unknown path root 'json'");
    assertThatThrownBy(() -> Path.render("{{jsonpayload}}", msg))
        .hasMessageContaining("Unknown path root 'jsonpayload'");
    assertThatThrownBy(() -> Path.render("{{json nope.x}}", msg))
        .hasMessageContaining("Unknown path root 'nope'");
    assertThat(Path.templatePaths("a {{json payload.x}} b {{{ json  tags }}} {{payload.y}}"))
        .containsExactly("payload.x", "tags", "payload.y");
  }

  @Test
  void inUrlsTheJsonTextIsEncodedLikeAnyValue() {
    assertThat(url("https://h/a?q={{json payload.city}}"))
        .isEqualTo("https://h/a?q=%22New%20York%22");
    assertThat(url("https://h/a?q={{json payload.nul}}")).isEqualTo("https://h/a?q=null");
    assertThat(url("https://h/a?q={{{json payload.obj}}}")).isEqualTo("https://h/a?q={\"a\":1}");
    assertThat(url("{{json payload.city}}")).isEqualTo("\"New York\""); // whole field: as it is
    assertThat(Path.checkUrlTemplate("https://{{json payload.host}}/x"))
        .singleElement()
        .asString()
        .startsWith(
            "{{json payload.host}} is in the host part of the URL; write {{{json payload.host}}}");
    assertThat(Path.checkUrlTemplate("https://h/{{json payload.city}}")).isEmpty();
  }
}
