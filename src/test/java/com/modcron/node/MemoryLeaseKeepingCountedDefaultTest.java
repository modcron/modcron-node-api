// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/**
 * A server that does not count blocks that outlive their lease (a lease with only the methods
 * before 0.20): {@code closeKeepingCounted}, in both forms, gives the lease back as {@code close()}
 * does, once, so a plugin built for 0.20 behaves on that server as it did before.
 */
class MemoryLeaseKeepingCountedDefaultTest {
  /** A lease as an older server gives it. */
  static final class OldLease implements MemoryLease {
    long held = 1 << 20;
    int closed;

    @Override
    public long bytes() {
      return held;
    }

    @Override
    public void grow(long more) {
      held += more;
    }

    @Override
    public Attachment attachment(String name, String contentType, byte[] bytes) {
      throw new UnsupportedOperationException();
    }

    @Override
    public void close() {
      if (held != 0) {
        closed++;
      }
      held = 0;
    }
  }

  @Test
  void closeKeepingCountedGivesTheLeaseBackAsCloseDoes() {
    OldLease lease = new OldLease();
    lease.closeKeepingCounted(new byte[16], 16);
    assertThat(lease.bytes()).isZero();
    assertThat(lease.closed).isEqualTo(1);
  }

  @Test
  void closeKeepingCountedWithAReplacedBlockGivesTheLeaseBackAsCloseDoes() {
    OldLease lease = new OldLease();
    lease.closeKeepingCounted(new double[4], 32, new double[2]);
    assertThat(lease.bytes()).isZero();
    assertThat(lease.closed).isEqualTo(1);
  }

  @Test
  void aReplacedBlockOfNullChangesNothing() {
    OldLease lease = new OldLease();
    lease.closeKeepingCounted(new int[4], 16, null);
    assertThat(lease.bytes()).isZero();
    assertThat(lease.closed).isEqualTo(1);
  }
}
