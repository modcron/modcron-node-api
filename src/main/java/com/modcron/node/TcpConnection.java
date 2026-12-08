// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * An open TCP connection a node made with {@link Network#connect}. The engine owns it: it is
 * counted in the server's memory for connections while open, and closed by the engine when the node
 * stops, is reset or replaced, whatever the node did. A call blocked on it then throws {@link
 * WaitCancelled}; let that propagate. Not for use by two threads at once.
 */
public interface TcpConnection extends AutoCloseable {

  /**
   * The next frame, waiting at most the read time limit.
   *
   * @throws NodeError in words if the time passes, the peer closes the connection, or sends more
   *     than the largest frame without ending one (the connection is closed then)
   */
  byte[] read() throws NodeError;

  /**
   * Sends these bytes as they are (no framing is added), waiting at most the write time limit for a
   * slow peer.
   *
   * @throws NodeError in words if the time passes or the connection is closed
   */
  void write(byte[] bytes) throws NodeError;

  /**
   * Sends a request and reads one frame back, the two within one read time limit from the start: a
   * question and its answer.
   */
  byte[] request(byte[] bytes) throws NodeError;

  /** Whether it is still open (a read or write may still find it closed by the peer). */
  boolean isOpen();

  /** Closes it; closing again does nothing. */
  @Override
  void close();
}
