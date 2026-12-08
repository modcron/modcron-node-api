// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class ConfigsTest {
  enum Mode {
    fast,
    slow
  }

  record Login(@Field(defaultValue = "\"guest\"") String user) {}

  record Rule(@Field(defaultValue = "\"payload\"") String path, int weight) {}

  record Config(
      @Field(defaultValue = "\"payload.reply\"") String resultPath,
      @Field(defaultValue = "3") int retries,
      @Field(defaultValue = "\"30s\"") Duration timeout,
      @Field(defaultValue = "\"slow\"") Mode mode,
      String plain,
      Login login,
      List<Rule> rules) {}

  @Test
  void defaultsFillEveryFieldThatHasOne() {
    Config c = Configs.defaults(Config.class);
    assertThat(c.resultPath()).isEqualTo("payload.reply");
    assertThat(c.retries()).isEqualTo(3);
    assertThat(c.timeout()).isEqualTo(Duration.ofSeconds(30));
    assertThat(c.mode()).isEqualTo(Mode.slow);
    assertThat(c.plain()).isNull();
    assertThat(c.login().user()).isEqualTo("guest");
    assertThat(c.rules()).isNull();
  }

  @Test
  void buildTakesGivenValuesAndDefaultsTheRest() {
    Config c =
        Configs.build(
            Config.class,
            Map.of(
                "retries",
                5,
                "timeout",
                "2m",
                "mode",
                Mode.fast,
                "login",
                Map.of(),
                "rules",
                List.of(Map.of("weight", 2), new Rule("payload.x", 1))));
    assertThat(c.resultPath()).isEqualTo("payload.reply");
    assertThat(c.retries()).isEqualTo(5);
    assertThat(c.timeout()).isEqualTo(Duration.ofMinutes(2));
    assertThat(c.mode()).isEqualTo(Mode.fast);
    assertThat(c.login().user()).isEqualTo("guest");
    assertThat(c.rules()).containsExactly(new Rule("payload", 2), new Rule("payload.x", 1));
    assertThat(Configs.build(Config.class, Map.of("timeout", Duration.ofMillis(1500))).timeout())
        .isEqualTo(Duration.ofMillis(1500));
  }

  @Test
  void fromJsonBindsAsTheEngineDoesAndNamesTheFieldThatDoesNotFit() {
    Config c =
        Configs.fromJson(Config.class, JsonMapper.builder().build().readTree("{\"timeout\": 1.5}"));
    assertThat(c.timeout()).isEqualTo(Duration.ofMillis(1500));
    assertThatThrownBy(() -> Configs.build(Config.class, Map.of("timeout", "soon")))
        .isInstanceOfSatisfying(
            Configs.ConfigError.class, e -> assertThat(e.field()).isEqualTo("timeout"));
    assertThat(Configs.defaults(NoConfig.class)).isEqualTo(new NoConfig());
  }

  /** The message a config gets when it does not fit, and the field it names. */
  static Configs.ConfigError misfit(String json) {
    try {
      Configs.fromJson(Config.class, JsonMapper.builder().build().readTree(json));
    } catch (Configs.ConfigError e) {
      return e;
    }
    throw new AssertionError("it fitted: " + json);
  }

  @Test
  void aValueThatDoesNotFitIsNamedAndExplainedInPlainWordsWithoutJavaTypes() {
    var e = misfit("{\"mode\": \"loud\"}");
    assertThat(e.field()).isEqualTo("mode");
    assertThat(e.getMessage()).isEqualTo("Field 'mode' must be one of: fast, slow (not \"loud\")");
    e = misfit("{\"retries\": \"many\"}");
    assertThat(e.field()).isEqualTo("retries");
    assertThat(e.getMessage()).startsWith("Field 'retries' must be a whole number");
    e = misfit("{\"rules\": [{\"weight\": 1}, {\"weight\": \"x\"}]}");
    assertThat(e.field()).isEqualTo("rules[1].weight");
    assertThat(e.getMessage()).startsWith("Field 'rules[1].weight' must be a whole number");
    e = misfit("{\"rules\": \"one\"}");
    assertThat(e.field()).isEqualTo("rules");
    assertThat(e.getMessage()).startsWith("Field 'rules' must be a list");
    e = misfit("{\"plain\": {\"a\": 1}}");
    assertThat(e.field()).isEqualTo("plain");
    assertThat(e.getMessage()).startsWith("Field 'plain' must be text");
    e = misfit("{\"login\": [1]}");
    assertThat(e.field()).isEqualTo("login");
    assertThat(e.getMessage()).startsWith("Field 'login' must be an object");
    for (String json :
        List.of(
            "{\"mode\": \"loud\"}",
            "{\"retries\": \"many\"}",
            "{\"rules\": \"one\"}",
            "{\"plain\": {\"a\": 1}}",
            "{\"login\": [1]}")) {
      assertThat(misfit(json).getMessage())
          .as(json)
          .doesNotContain("com.modcron")
          .doesNotContain("java.")
          .doesNotContain("deserialize")
          .doesNotContain("Enum");
    }
  }

  record Checked(int size) {
    Checked {
      if (size < 0) {
        throw new IllegalArgumentException("Size must not be negative");
      }
    }
  }

  @Test
  void aRecordsOwnCheckKeepsItsMessage() {
    assertThatThrownBy(() ->
            Configs.fromJson(
                Checked.class, JsonMapper.builder().build().readTree("{\"size\": -1}")))
        .isInstanceOf(Configs.ConfigError.class)
        .hasMessageContaining("Size must not be negative")
        .hasMessageNotContaining("com.modcron");
  }
}
