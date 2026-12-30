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
   * Asks for more, by the same rules as the first reservation. Called by the thread that uses the
   * lease, one call at a time. Zero or less does nothing.
   *
   * <p>A refusal gives nothing and takes nothing: what the lease held it still holds, and the node
   * may go on with that, ask for less, or close it. {@link Overloaded#never()} says whether waiting
   * can help.
   *
   * @throws Overloaded in words if it cannot be had now
   * @throws IllegalStateException if the node has closed this lease
   * @throws WaitCancelled if the engine took the lease back, at a stop or a reset
   */
  void grow(long more) throws Overloaded;

  /**
   * Asks for more, waiting up to {@code wait} for room, by the rules of {@link
   * NodeMemory#reserve(long, java.time.Duration)}: the wait is bounded by the node's time limit,
   * whose clock does not run while it waits. A reset ends it at once; a stop, or a deploy that
   * changes the node, lets a wait inside {@code onMessage} go on for what is left of the stop wait
   * (a server before Modcron 0.3.284 ended it at once). More than this server could ever give the
   * lease is refused at once. A wait counts once among the
   * server's refused reservations, when it ends without room. Since Node API 0.7.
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

  /**
   * Gives the memory back; closing again does nothing. Does not block and runs no node code on the
   * calling thread; may be called while the node holds its own locks.
   */
  @Override
  void close();

  /**
   * Gives the lease back, as {@link #close()}, and tells the server that {@code block}, an object
   * the node made with it that outlives the lease (a large array a script keeps), still takes
   * {@code bytes} of the heap: the server goes on counting them against every later reservation,
   * the node's own included, until {@code block} is collected or the handler that made it returns
   * (a trigger's, when it stops), whichever comes first. So a block that outlives its lease is
   * never left uncounted while the handler runs. For a block the node keeps beyond its handler (in
   * its own state, for later messages) this is not the call: it would be uncounted from then on.
   * Pass the object whose collection frees the bytes (the array itself, not a wrapper that may be
   * collected before it; matched by identity, the same object, never an equal one) and its own size
   * ({@code bytes} at most what the lease holds; a lease that also held a passing copy gives that
   * back here). With a null {@code block} the bytes stay counted until the handler returns. On a
   * lease given back already it does nothing, as {@link #close()}. A reservation refused only
   * because of such blocks is judged again after a collection, which finds those no longer used.
   * Since Node API 0.20.
   *
   * <p>A server that does not count blocks that outlive their lease closes the lease, as {@link
   * #close()} does.
   */
  default void closeKeepingCounted(Object block, long bytes) {
    close();
  }

  /**
   * As {@link #closeKeepingCounted(Object, long)}, and {@code replaced}, a block given to an
   * earlier {@code closeKeepingCounted} that {@code block} replaces (the old backing array an array
   * leaves when it grows; matched by identity, as {@code block}), is no longer counted from then:
   * the node knows nothing holds it any more. A {@code replaced} the server does not count (null,
   * or one never given to {@code closeKeepingCounted}) changes nothing. Since Node API 0.20.
   *
   * <p>A server that does not count blocks that outlive their lease closes the lease, as {@link
   * #close()} does.
   */
  default void closeKeepingCounted(Object block, long bytes, Object replaced) {
    closeKeepingCounted(block, bytes);
  }
}
