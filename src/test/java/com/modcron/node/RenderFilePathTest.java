// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.JsonNodeFactory;

/** A name in a message must not lead out of the folder a setting names. */
class RenderFilePathTest {
  static final JsonNodeFactory F = JsonNodeFactory.instance;

  static Message named(String name) {
    return new TestMessage(F.objectNode().put("name", name), Set.of(), 5, List.of(), null);
  }

  @ParameterizedTest(name = "{0} with {1}")
  @CsvSource({
    "/srv/in/{{payload.name}}, ../x", "/srv/in/{{payload.name}}, a/../../x", "/srv/in/{{payload.name}}, ..",
    "/srv/in/{{payload.name}}, ..\\x", "{{payload.name}}, ../x", "' {{payload.name}}', ' ../x'",
    "'  in/{{payload.name}}', ..", "in/.{{payload.name}}, .", "in/.{{payload.name}}, ./x", "in/.{{payload.name}}., ''",
    "in/{{{payload.name}}}, ../x", "in/{{payload.name}}{{payload.name}}, .", "in/{{json payload.name}}, a/../b",
    "files:{{payload.name}}, ../b.csv", "files:{{payload.name}}, ..", "' files:{{payload.name}}', ..\\b.csv", "files:.{{payload.name}}, ./b.csv",
    "{{payload.name}}, files:../b.csv"
  })
  void aValueThatBringsDotsIntoThePathIsRefused(String template, String name) {
    assertThatThrownBy(() -> Path.renderFilePath(template, named(name)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("The value of {{")
        .hasMessageContaining("payload.name}}")
        .hasMessageContaining("brings a \"..\" into the path");
  }

  @ParameterizedTest(name = "{0} with {1}")
  @CsvSource({
    "{{payload.name}}, /in/a.csv, /in/a.csv", "{{payload.name}}.done, /in/a.csv, /in/a.csv.done",
    "{{payload.name}}, C:/in/a.csv, C:/in/a.csv", "{{payload.name}}, //host/a.csv, //host/a.csv",
    "/backup{{payload.name}}, /in/a.csv, /backup/in/a.csv", "/backup/{{payload.name}}, /in/a.csv, /backup//in/a.csv",
    "in/{{payload.name}}, C:x, in/C:x", "in/{{payload.name}}, sub/a.csv, in/sub/a.csv", "in/{{payload.name}}, a..b, in/a..b",
    "in/{{payload.name}}, ..., in/...", "../{{payload.name}}, x, ../x", "in/{{payload.name}}/../b, a, in/a/../b",
    "in/{{{payload.name}}}, x, in/x", "in/\\{{{payload.name}}, x, in/{{{payload.name}}",
    "'  {{payload.name}}  ', ' /in/a.csv ', '   /in/a.csv   '", "files:in/{{payload.name}}, 'a.csv ', 'files:in/a.csv '",
    "in/{{payload.name}}, '', in/", "in/{{payload.name}}, ., in/.", "in/a.csv, x, in/a.csv",
    "files:../{{payload.name}}, x, files:../x", "files:a:{{payload.name}}, ../b.csv, files:a:../b.csv", "in/a:{{payload.name}}, .., in/a:..",
    "files:out/{{payload.name}}, C:/x, files:out/C:/x", "files:out/{{payload.name}}, C:\\x, files:out/C:\\x",
    "files:out/{{payload.name}}, //host/x, files:out///host/x", "files:out/{{payload.name}}, \\\\host\\x, files:out/\\\\host\\x"
  })
  void anythingElseIsFilledInAsRenderDoes(String template, String name, String path) {
    assertThat(Path.renderFilePath(template, named(name)))
        .isEqualTo(path)
        .isEqualTo(Path.render(template, named(name)));
  }

  @ParameterizedTest(name = "with ''{0}''")
  @CsvSource({"''", "'  '"})
  void aPathThatIsEmptyOnceFilledInIsRefused(String name) {
    assertThatThrownBy(() -> Path.renderFilePath("{{payload.name}}", named(name)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("The path is empty once the message is filled in");
    assertThatThrownBy(() -> Path.renderFilePath(null, named(name)))
        .hasMessage("The path is empty once the message is filled in");
  }

  @Test
  void whatTheOperatorSetMayHoldDotsAndTheMessageBesideItMayNot() {
    for (String base : List.of("{{vars.base}}", "{{secrets.base}}")) {
      assertThat(Path.renderFilePath(base + "/{{payload.name}}", new Operators(named("x"))))
          .isEqualTo("../in/x");
      assertThatThrownBy(
              () -> Path.renderFilePath(base + "/{{payload.name}}", new Operators(named("../x"))))
          .hasMessageContaining("{{payload.name}}")
          .hasMessageNotContaining("../in");
    }
  }

  @ParameterizedTest
  @CsvSource({"in/{{payload.name", "in/{{{payload.name}}", "in/{{nothing.name}}"})
  void aWrongTemplateIsRefusedInTheWordsOfRender(String template) {
    String words = null;
    try {
      Path.render(template, named("x"));
    } catch (IllegalArgumentException e) {
      words = e.getMessage();
    }
    assertThat(words).isNotNull();
    assertThatThrownBy(() -> Path.renderFilePath(template, named("x")))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage(words);
  }

  /** A message whose namespace has a variable and a secret "base". */
  record Operators(Message m) implements Forwarding {
    public JsonNode namespaceVariables() {
      return F.objectNode().put("base", "../in");
    }

    public String secretValue(String name) {
      return name.equals("base") ? "../in" : null;
    }
  }
}
