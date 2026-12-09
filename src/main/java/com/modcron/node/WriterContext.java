// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/** What a {@link ResultWriter} has of its own while it writes. Since Node API 0.8. */
public interface WriterContext {

  /**
   * Working memory for this writer: reserve before building something large, as a handler does. Its
   * leases belong to the writer: they are closed when {@link ResultWriter#write} or {@link
   * ResultWriter#refused} returns, however it ends, and never by a handler's return.
   */
  NodeMemory memory();

  /** The node's log, for this stream. */
  Logger log();

  /** No memory counted and the node's log nowhere: a writer run outside an engine. */
  WriterContext NONE =
      new WriterContext() {
        @Override
        public NodeMemory memory() {
          return NodeMemory.UNCOUNTED;
        }

        @Override
        public Logger log() {
          return new Logger() {
            @Override
            public void debug(String message) {}

            @Override
            public void info(String message) {}

            @Override
            public void warn(String message) {}

            @Override
            public void error(String message, Throwable cause) {}
          };
        }
      };
}
