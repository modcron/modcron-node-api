// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;

/**
 * Asking before building something large ({@code host.memory()}). Every message, inbox and log is
 * counted by the server, but what a node builds while it handles a message is not until the node
 * says so: reserve an estimate first (see {@link MemoryEstimate}), build within it, and close the
 * lease. The server gives working memory from a share of its own; when nothing else holds it, one
 * reservation larger than the share is given alone if the heap has room for it. A lease that grows
 * ({@link MemoryLease#grow}) counts as alone while it is the only one holding.
 */
public interface NodeMemory {
  /**
   * Reserves working memory now.
   *
   * @throws Overloaded in words that name what holds the memory and what would free it, if it
   *     cannot be had now; the message then goes to the node's error output as any refusal does
   */
  MemoryLease reserve(long bytes) throws Overloaded;

  /**
   * Reserves working memory, waiting for room up to {@code wait}, and never past the node's own
   * time limit for a message.
   *
   * <p>Since Node API 0.11: while another node that holds working memory waits for more, a node
   * that holds some itself is not made to wait: it is given now, or refused at once with {@link
   * Overloaded}, in words that say so (two such waits could hold each other up). A node that holds
   * nothing, or the only holder waiting, waits as before. "Alone" counts what the node itself holds
   * as its own: a second reservation beside its first may be given alone.
   *
   * @throws Overloaded if there is still no room when the wait ends
   * @throws WaitCancelled if the node is stopped or reset meanwhile: let it propagate
   */
  MemoryLease reserve(long bytes, Duration wait) throws Overloaded;

  /**
   * The server's working memory in bytes: the share reservations are given from (a single one past
   * it only when nothing else is held and the heap has room). For words that name the limit, such
   * as "at most 16 MiB on this server". 0: not counted (a host without a server). Since Node API
   * 0.6.
   */
  default long share() {
    return 0;
  }

  /** No counting at all: for hosts without a server (every reservation is given). */
  NodeMemory UNCOUNTED =
      new NodeMemory() {
        @Override
        public MemoryLease reserve(long bytes) {
          return uncounted(bytes);
        }

        @Override
        public MemoryLease reserve(long bytes, Duration wait) {
          return uncounted(bytes);
        }
      };

  private static MemoryLease uncounted(long bytes) {
    long[] held = {bytes};
    return new MemoryLease() {
      @Override
      public long bytes() {
        return held[0];
      }

      @Override
      public void grow(long more) {
        held[0] += more;
      }

      @Override
      public Attachment attachment(String name, String contentType, byte[] b) {
        throw new UnsupportedOperationException("This host makes no attachments");
      }

      @Override
      public void close() {
        held[0] = 0;
      }
    };
  }
}
