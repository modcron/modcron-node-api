// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

/**
 * A NODES field's items (0.15): a node or a whole flow by id, exactly one, never blank; stored as
 * {@code {"node": id}} or {@code {"flow": id}}, read back through the API's own config binding.
 */
class NodeRefTest {
  record Config(@Field(kind = FieldKind.NODES) List<NodeRef> nodes) {}

  static final JsonMapper JSON = JsonMapper.builder().build();

  @Test
  void aNodeOrAFlow() {
    assertThat(NodeRef.node("a").node()).isEqualTo("a");
    assertThat(NodeRef.node("a").isFlow()).isFalse();
    assertThat(NodeRef.flow("f").flow()).isEqualTo("f");
    assertThat(NodeRef.flow("f").isFlow()).isTrue();
  }

  @Test
  void bothNeitherOrBlankAreRefusedInWords() {
    for (var bad :
        List.<Runnable>of(
            () -> new NodeRef("a", "f"),
            () -> new NodeRef(null, null),
            () -> NodeRef.node(""),
            () -> NodeRef.flow("  "),
            () -> NodeRef.node(null)))
      assertThatThrownBy(bad::run)
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageContaining("not both and not neither");
  }

  @Test
  void theStoredShapeReadsBackThroughTheConfigBinding() {
    Config c =
        Configs.fromJson(Config.class, JSON.readTree("{\"nodes\":[{\"node\":\"a\"},{\"flow\":\"f\"}]}"));
    assertThat(c.nodes()).containsExactly(NodeRef.node("a"), NodeRef.flow("f"));
    // an item with the other one null, as a mapper may write it, reads the same
    Config same =
        Configs.fromJson(
            Config.class, JSON.readTree("{\"nodes\":[{\"node\":\"a\",\"flow\":null}]}"));
    assertThat(same.nodes()).containsExactly(NodeRef.node("a"));
    // and one that names neither does not fit
    assertThatThrownBy(
            () -> Configs.fromJson(Config.class, JSON.readTree("{\"nodes\":[{\"node\":\"\"}]}")))
        .isInstanceOf(Configs.ConfigError.class);
  }
}
