// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** A host older than Node API 0.8 has neither {@code sameFile} nor {@code copyTo}, and says so. */
class FileRefDefaultsTest {
  /** A file ref of a host that knows only the calls before 0.8. */
  static final class Old implements FileRef {
    public String area() {
      return "files";
    }

    public String path() {
      return "a.txt";
    }

    public boolean exists() {
      return true;
    }

    public boolean isDirectory() {
      return false;
    }

    public long size() {
      return 0;
    }

    public Instant modified() {
      return null;
    }

    public InputStream read() {
      return InputStream.nullInputStream();
    }

    public void write(WriteMode mode, FileWriter body) {}

    public FilePage list(String after, int max) {
      return null;
    }

    public void delete() {}

    public void moveTo(FileRef to) {}
  }

  @Test
  void anOlderHostSaysItCannot() {
    FileRef f = new Old();
    assertThatThrownBy(() -> f.sameFile(new Old()))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessage("This host cannot tell whether two files are the same");
    assertThatThrownBy(() -> f.copyTo(new Old()))
        .isInstanceOf(UnsupportedOperationException.class)
        .hasMessage("This host does not copy files");
  }
}
