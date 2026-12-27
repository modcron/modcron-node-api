// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.nio.charset.Charset;
import java.time.Duration;
import java.util.OptionalLong;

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
   * Reserves working memory now. Since 0.20 it may wait up to a few seconds when only blocks that
   * outlive their lease ({@link MemoryLease#closeKeepingCounted}) stand in the way, for the server
   * to see whether they are still used; never past the node's own time limit for a message, as
   * {@link #reserve(long, Duration)}.
   *
   * @throws Overloaded in words that name what holds the memory and what would free it, if it
   *     cannot be had now; the message then goes to the node's error output as any refusal does
   */
  MemoryLease reserve(long bytes) throws Overloaded;

  /**
   * Reserves working memory, waiting for room up to {@code wait}, and never past the node's own
   * time limit for a message.
   *
   * @throws Overloaded if there is still no room when the wait ends
   * @throws WaitCancelled if the node is stopped or reset meanwhile: let it propagate
   */
  MemoryLease reserve(long bytes, Duration wait) throws Overloaded;

  /**
   * Reserves working memory for the value parsed from this JSON text, for a node that parses it and
   * emits it whole: what {@link MemoryEstimate#jsonTree(CharSequence)} counts. Refused at once,
   * with {@link Overloaded#never()} true, when the inboxes after this node could never take the
   * message, however empty: ask before parsing, and nothing is built for a message that cannot
   * travel. The text is read once, not copied.
   *
   * <p>A reservation is no promise that the emit succeeds: the inboxes may be full by then. Do not
   * use it for a value of which the node emits only a part. A text that is not JSON is never
   * refused as too large for the inboxes: the node's own parser says what is wrong with it.
   *
   * <p>The server does not know which output a message will take: it refuses a message only when it
   * is too large for every connected output. An output that is not connected is not checked, so a
   * message meant for one can be refused because of the connected outputs.
   *
   * <p>A host that has no inboxes to judge by, such as a stand-in in a plugin's own test, only
   * reserves: it never refuses a message as too large for the inboxes.
   *
   * @throws Overloaded as {@link #reserve(long)}, and as above
   * @since 0.23
   */
  default MemoryLease reserveToEmitJson(CharSequence json) throws Overloaded {
    return reserve(jsonBytes(MemoryEstimate.jsonTree(json), json.length()));
  }

  /**
   * As {@link #reserveToEmitJson(CharSequence)}, waiting for room as {@link #reserve(long,
   * Duration)} does; a message the inboxes could never take is refused without waiting.
   *
   * @throws Overloaded if there is still no room when the wait ends, or at once as above
   * @throws WaitCancelled if the node is stopped or reset meanwhile: let it propagate
   * @since 0.23
   */
  default MemoryLease reserveToEmitJson(CharSequence json, Duration wait) throws Overloaded {
    return reserve(jsonBytes(MemoryEstimate.jsonTree(json), json.length()), wait);
  }

  /**
   * {@link #reserveToEmitJson(CharSequence)} for JSON text held as bytes in this charset, as {@link
   * MemoryEstimate#jsonTree(byte[], Charset)} reads it.
   *
   * @since 0.23
   */
  default MemoryLease reserveToEmitJson(byte[] json, Charset charset) throws Overloaded {
    return reserve(jsonBytes(MemoryEstimate.jsonTree(json, charset), json.length));
  }

  /**
   * {@link #reserveToEmitJson(CharSequence, Duration)} for JSON text held as bytes in this charset.
   *
   * @since 0.23
   */
  default MemoryLease reserveToEmitJson(byte[] json, Charset charset, Duration wait)
      throws Overloaded {
    return reserve(jsonBytes(MemoryEstimate.jsonTree(json, charset), json.length), wait);
  }

  /** Not JSON as the estimate reads it: a more lenient parser may still build a value from it. */
  private static long jsonBytes(OptionalLong tree, long length) {
    return tree.orElseGet(() -> MemoryEstimate.jsonTreeTypical(length));
  }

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
