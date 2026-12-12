// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** An attachment's size in its words reads as the server says every size: KB, MB and GB. */
class AttachmentNotKeptTest {
  private static final long KB = 1024;
  private static final long MB = 1024 * KB;
  private static final long GB = 1024 * MB;

  @Test
  void sizesReadAsTheServerSaysThem() {
    assertThat(AttachmentNotKept.size(0)).isEqualTo("0 bytes");
    assertThat(AttachmentNotKept.size(1)).isEqualTo("1 KB");
    assertThat(AttachmentNotKept.size(1025)).isEqualTo("2 KB");
    assertThat(AttachmentNotKept.size(100 * KB)).isEqualTo("100 KB");
    assertThat(AttachmentNotKept.size(MB / 10)).isEqualTo("103 KB");
    assertThat(AttachmentNotKept.size(MB / 10 + 1)).isEqualTo("0.1 MB");
    assertThat(AttachmentNotKept.size(2 * MB)).isEqualTo("2.0 MB");
    assertThat(AttachmentNotKept.size(9 * MB + MB * 96 / 100)).isEqualTo("10 MB");
    assertThat(AttachmentNotKept.size(24 * MB)).isEqualTo("24 MB");
    assertThat(AttachmentNotKept.size(1023 * MB)).isEqualTo("1023 MB");
    assertThat(AttachmentNotKept.size(1023 * MB + MB * 6 / 10)).isEqualTo("1.0 GB");
    assertThat(AttachmentNotKept.size(3 * GB / 2)).isEqualTo("1.5 GB");
    assertThat(AttachmentNotKept.size(12 * GB)).isEqualTo("12 GB");
  }
}
