// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.io.OutputStream;

/**
 * A stream writer that ends with a result ({@link Outputs#andStream(String, Message, StreamInfo,
 * ResultWriter)}): it writes the stream on the stream's own thread, as a {@link StreamWriter} does,
 * and returns what the node sends once the stream has ended cleanly: after the stream's {@code
 * ended}, delivered exactly as a handler's result is (the same admission; a refusal leaves by the
 * error output in words), its messages descending from the stream's origin. The result may not open
 * a stream. It has its own working memory and log ({@link WriterContext}). Since Node API 0.8.
 */
public interface ResultWriter {

  /**
   * Writes the stream and returns what to send when it has ended cleanly ({@link Outputs#none()}
   * for nothing). Throwing fails the stream as a {@link StreamWriter} does: no result is sent, and
   * the failure goes where stream failures go.
   */
  Outputs write(OutputStream out, WriterContext ctx) throws Exception;

  /**
   * The stream was not opened: called once instead of {@link #write}, on a thread of its own, with
   * why in words. What it returns is sent as {@link #write}'s result would be (an error, say), in
   * addition to what happens to the handler's own result:
   *
   * <ul>
   *   <li>no room in the flow for another stream: the handler's result is not delivered and its
   *       message leaves by the error output in words, as for a plain writer;
   *   <li>nothing connected to the output: the handler's result is delivered as usual;
   *   <li>the node stopping: it is still called (to let go of what the writer holds), but nothing
   *       it returns is sent.
   * </ul>
   *
   * <p>Throwing is as a throwing {@link #write}: nothing is sent, and the failure is in the node's
   * log. The default sends nothing.
   */
  default Outputs refused(String why, WriterContext ctx) throws Exception {
    return Outputs.none();
  }

  /**
   * The stream failed after {@link #write} began (its write threw, or a node reading it failed):
   * called once, on a thread of its own, after the stream's {@code ended} (failed), with why in
   * words. What it returns is sent as {@link #write}'s result would be. When its own write failed,
   * anything but {@link Outputs#none()} is the node's word on the failure: the error the engine
   * would otherwise send from the stream's origin is not sent, so one failure gives one error
   * message. When a node reading the stream failed, that node's error goes as well (it is that
   * node's failure). With {@code none()}, the default, the engine's error goes as before.
   *
   * <p>Not called for a stream that was stopped rather than failed (the node stopping, a deploy,
   * its idle time). It runs under the node's time limit: past it, it is interrupted and the
   * engine's error goes. Throwing: nothing is sent, the engine's error goes as before, and the
   * failure is in the node's log. Since Node API 0.9.
   */
  default Outputs failed(String why, WriterContext ctx) throws Exception {
    return Outputs.none();
  }

  /**
   * How a {@link ResultWriter} travels in an {@link Outputs.Opening}: the engine runs the writer
   * itself. Run as a plain {@link StreamWriter} (an engine without results), it writes with {@link
   * WriterContext#NONE}, whose memory is never counted (every reservation succeeds), and its result
   * is dropped.
   */
  final class Writing implements StreamWriter {
    private final ResultWriter writer;

    public Writing(ResultWriter writer) {
      this.writer = java.util.Objects.requireNonNull(writer, "writer");
    }

    public ResultWriter writer() {
      return writer;
    }

    @Override
    public void write(OutputStream out) throws Exception {
      writer.write(out, WriterContext.NONE);
    }
  }
}
