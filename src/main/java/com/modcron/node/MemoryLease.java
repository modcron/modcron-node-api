// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Working memory a node has been given ({@link NodeMemory#reserve}) for something large it builds
 * while it handles a message: an unpacked archive, a parsed document, the rows of a file. The
 * server counts it from the moment it is given, so what the node builds can never take the server
 * down unnoticed; it is given back when the lease is closed or, whatever the node forgot, when the
 * handler returns (a trigger's, when it stops).
 *
 * <p>A large result can leave the lease without being copied: {@link #attachment} makes an {@link
 * Attachment} of a byte array the node gives up, and the lease shrinks by its length (the message
 * that carries it is counted from then on). Not for use by two threads at once.
 */
public interface MemoryLease extends AutoCloseable {
  /** The bytes held now. */
  long bytes();

  /**
   * Asks for more, by the same rules as the first reservation.
   *
   * @throws Overloaded in words if it cannot be had now; what is held stays held
   */
  void grow(long more) throws Overloaded;

  /**
   * Asks for more, waiting up to {@code wait} for room, by the rules of {@link
   * NodeMemory#reserve(long, java.time.Duration)}: the wait is bounded by the node's time limit,
   * whose clock does not run while it waits; a stop, reset or deploy ends it at once; more than
   * this server could ever give the lease is refused at once. A wait counts once among the
   * server's refused reservations, when it ends without room. Since Node API 0.7. Since 0.11, while
   * another node that holds working memory waits for more, this one is given now or refused at
   * once rather than made to wait.
   *
   * @throws Overloaded in words if there is no room within the wait; what is held stays held
   */
  default void grow(long more, java.time.Duration wait) throws Overloaded {
    grow(more);
  }

  /**
   * An attachment of these bytes, without copying them: the array is given up (the node must not
   * change or reuse it), and the lease shrinks by its length. Put it on a message with {@link
   * Message#withAttachment(Attachment)}.
   */
  Attachment attachment(String name, String contentType, byte[] bytes);

  /** Gives the memory back; closing again does nothing. */
  @Override
  void close();
}
