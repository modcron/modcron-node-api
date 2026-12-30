// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AttachmentNamesTest {
  @Test
  void aBadNameIsToldWhy() {
    assertThat(AttachmentNames.problem(null)).isEqualTo("it is empty");
    assertThat(AttachmentNames.problem("")).isEqualTo("it is empty");
    for (String bad : new String[] {"a\nb", "a\u0000", "\u0085a", "a\u007f"})
      assertThat(AttachmentNames.problem(bad)).startsWith("it has a control character");
    assertThat(AttachmentNames.problem("a".repeat(256))).isEqualTo("it is 256 bytes in UTF-8, more than 255");
    assertThat(AttachmentNames.problem("é".repeat(128))).isEqualTo("it is 256 bytes in UTF-8, more than 255");
  }

  @ParameterizedTest
  @ValueSource(strings = {"a", " ", "in/a.csv", "..", "a\u2028b", "\uD83D\uDE00.png"})
  void everyOtherCharacterIsAPlainOne(String name) {
    assertThat(AttachmentNames.problem(name)).isNull();
  }

  @Test
  void aNameOfTheMostBytesIsGood() {
    assertThat(AttachmentNames.problem("a".repeat(255))).isNull();
    assertThat(AttachmentNames.problem("é".repeat(127) + "a")).isNull();
  }

  @ParameterizedTest(name = "{0}")
  @CsvSource({
    "image.png, image (2).png", "image, image (2)", ".profile, .profile (2)", "a.tar.gz, a.tar (2).gz", "in/a.csv, in/a (2).csv"
  })
  void theNumberStandsBeforeTheLastExtension(String name, String free) {
    assertThat(AttachmentNames.freeName(name, Set.of())).isEqualTo(name);
    assertThat(AttachmentNames.freeName(name, Set.of(name))).isEqualTo(free);
  }

  /** The names that released plugins give already: a change here renames people's files. */
  @Test
  void aNameFromAFarEndIsMadeGood() {
    String emoji = "\uD83D\uDE00";
    String[][] cases = {
      {"a\nb\r\tc\u0000d\u007fe\u0085f\u009f.png", "abcdef.png"},
      {"", "attachment"},
      {"\n\u0000", "attachment"},
      {null, "attachment"},
      {"../a/b\\c 'd' \u2028\u2029é.txt", "../a/b\\c 'd' \u2028\u2029é.txt"},
      {"x".repeat(296) + ".png", "x".repeat(251) + ".png"},
      {"x".repeat(255), "x".repeat(255)},
      {"x".repeat(256), "x".repeat(255)},
      {emoji.repeat(80) + ".jpeg", emoji.repeat(62) + ".jpeg"},
      {"é".repeat(200), "é".repeat(127)},
      {"x".repeat(300) + "." + "e".repeat(15), "x".repeat(239) + "." + "e".repeat(15)},
      {"x".repeat(250) + "." + "e".repeat(16), "x".repeat(250) + ".eeee"},
      {"\u07ff".repeat(200), "\u07ff".repeat(127)},
      {"\u0800".repeat(100), "\u0800".repeat(85)},
      {"\uffff".repeat(100), "\uffff".repeat(85)},
      {"\ud800\udc00".repeat(100), "\ud800\udc00".repeat(63)},
    };
    for (String[] c : cases) {
      assertThat(AttachmentNames.clean(c[0])).isEqualTo(c[1]);
      assertThat(AttachmentNames.problem(c[1])).isNull();
      assertThat(AttachmentNames.clean(c[1])).as("a good name stays").isEqualTo(c[1]);
    }
  }

  @Test
  void aLongNameIsNumberedWithinTheLimit() {
    String cut = "x".repeat(251) + ".png";
    assertThat(AttachmentNames.freeName(cut, Set.of(cut))).isEqualTo("x".repeat(247) + " (2).png");
    String longExtension = "a." + "e".repeat(253);
    assertThat(AttachmentNames.freeName(longExtension, Set.of(longExtension)))
        .isEqualTo("a." + "e".repeat(249) + " (2)");
    assertThat(AttachmentNames.freeName("x (2).png", Set.of("x (2).png"))).isEqualTo("x (2) (2).png");
  }

  @Test
  void aNumberThatIsTakenIsPassedOver() {
    assertThat(AttachmentNames.freeName("a.png", Set.of("a.png", "a (2).png", "a (3).png", "a (5).png")))
        .isEqualTo("a (4).png");
  }

  @Test
  void aNewNameIsCutToTheMostBytesAndKeepsWholeCharactersAndAShortExtension() {
    String emoji = "\uD83D\uDE00";
    for (String name : new String[] {"a".repeat(251) + ".png", emoji.repeat(62) + "abc.png", "a." + "b".repeat(253)}) {
      String free = AttachmentNames.freeName(name, Set.of(name));
      assertThat(free).isNotEqualTo(name).contains(" (2)");
      assertThat(free.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(255).isGreaterThan(251);
      assertThat(new String(free.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8)).isEqualTo(free);
      if (name.endsWith(".png")) assertThat(free).endsWith(" (2).png");
      assertThat(AttachmentNames.problem(free)).isNull();
    }
  }
}
