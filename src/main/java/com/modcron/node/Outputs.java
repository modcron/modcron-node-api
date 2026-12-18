// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import tools.jackson.databind.JsonNode;

/** What a processing node returns: messages, each for one named output. Immutable. */
public final class Outputs {

  /** One message for one output. */
  public record Emission(String output, Message message) {
    public Emission {
      Objects.requireNonNull(output, "output");
      Objects.requireNonNull(message, "message");
    }
  }

  /** One message the handler is processing, for the error output, with what went wrong. */
  public record Failure(Message message, String what) {
    public Failure {
      Objects.requireNonNull(message, "message");
      what = what == null ? "" : what;
    }
  }

  /**
   * One message the handler is processing, handed back: it returns to its place in the inbox and is
   * not offered again until {@code recallAfter} has passed. Something new arriving does not recall
   * it: the new message is offered, and that handler call sees it in {@link NodeHost#inbox()} and
   * can {@link NodeHost#take(String) take} it. With {@code recallAfter} null it is offered again
   * only to a new instance (reset, a deploy that changes the node, a restart); until then only a
   * later handler call can take it.
   */
  public record NotYet(Message message, Duration recallAfter) {
    public NotYet {
      Objects.requireNonNull(message, "message");
      if (recallAfter != null && (recallAfter.isZero() || recallAfter.isNegative())) {
        throw new IllegalArgumentException("recallAfter must be above zero, or null");
      }
    }
  }

  /**
   * A stream this result opens on one of the node's stream outputs (see {@link #andStream}).
   *
   * @param origin the message the stream starts from and carries: its {@code ended} messages
   *     descend from it, as its errors do
   */
  public record Opening(String output, Message origin, StreamInfo info, StreamWriter writer) {
    public Opening {
      Objects.requireNonNull(output, "output");
      Objects.requireNonNull(origin, "origin");
      Objects.requireNonNull(writer, "writer");
      info = info == null ? StreamInfo.NONE : info;
    }
  }

  private static final Outputs NONE =
      new Outputs(List.of(), List.of(), List.of(), null, null, false, List.of());

  private final List<Emission> emissions;
  private final List<Failure> failures;
  private final List<NotYet> notYet;
  private final Message errorMessage;
  private final String errorWhat;
  private final boolean allOrNothing;
  private final List<Opening> streams;
  private final JsonNode errorDetails;
  private final boolean asRoomAllows;

  private Outputs(
      List<Emission> emissions,
      List<Failure> failures,
      List<NotYet> notYet,
      Message errorMessage,
      String errorWhat,
      boolean allOrNothing,
      List<Opening> streams) {
    this(emissions, failures, notYet, errorMessage, errorWhat, allOrNothing, streams, null);
  }

  private Outputs(
      List<Emission> emissions,
      List<Failure> failures,
      List<NotYet> notYet,
      Message errorMessage,
      String errorWhat,
      boolean allOrNothing,
      List<Opening> streams,
      JsonNode errorDetails) {
    this(
        emissions,
        failures,
        notYet,
        errorMessage,
        errorWhat,
        allOrNothing,
        streams,
        errorDetails,
        false);
  }

  private Outputs(
      List<Emission> emissions,
      List<Failure> failures,
      List<NotYet> notYet,
      Message errorMessage,
      String errorWhat,
      boolean allOrNothing,
      List<Opening> streams,
      JsonNode errorDetails,
      boolean asRoomAllows) {
    this.asRoomAllows = asRoomAllows;
    this.errorDetails = errorDetails;
    this.allOrNothing = allOrNothing;
    this.streams = streams;
    this.emissions = emissions;
    this.failures = failures;
    this.notYet = notYet;
    this.errorMessage = errorMessage;
    this.errorWhat = errorWhat;
  }

  /** Nothing goes onward. */
  public static Outputs none() {
    return NONE;
  }

  /** One message to one output. */
  public static Outputs to(String output, Message message) {
    return NONE.and(output, message);
  }

  /** Several messages to one output, in that order. */
  public static Outputs toAll(String output, List<? extends Message> messages) {
    Objects.requireNonNull(output, "output");
    List<Emission> list = new ArrayList<>(messages.size());
    for (Message m : messages) {
      list.add(new Emission(output, m));
    }
    return new Outputs(
        Collections.unmodifiableList(list), List.of(), List.of(), null, null, false, List.of());
  }

  /**
   * Several messages to one output, in that order, sent on as the nodes after it have room (since
   * 0.14): for a result of many messages, such as Split's parts. The engine sends them on a few at
   * a time, each share of the result sized by its own measure of what the messages hold, all or
   * nothing, after a bounded wait for room: each share waits at most the server's result wait
   * (modcron.inboxes.result-wait), so such a result may take longer than the node's time limit,
   * which measures its handler only. The next share follows once the previous one is in. If a later
   * share gets no room in time, the message being processed leaves by the error output once, in
   * words saying how many of the messages were sent ("3,000 of 4,000 messages were sent; the rest
   * were not"); none is sent twice, and the message is not handed back. The node's worker stays
   * with this message until the last of them has gone or the sending ended, so the node's messages
   * go out in the same order as any results do. Other nodes' messages may arrive in between. A
   * plugin does not size the shares itself. A server that does not yet send such a result in shares
   * delivers it as {@link #toAll} does: all at once, with no shares.
   *
   * <p>Messages added with {@link #and}, and messages handed back or failed ({@link #andNotYet},
   * {@link #andError}), go after the last share, all or nothing with it. Such a result cannot also
   * be all or nothing as one: {@link #allOrNothing()} and {@link #andStream} on it throw {@link
   * IllegalStateException}.
   */
  public static Outputs toAllAsRoomAllows(String output, List<? extends Message> messages) {
    Outputs all = toAll(output, messages);
    return new Outputs(
        all.emissions, List.of(), List.of(), null, null, false, List.of(), null, true);
  }

  /**
   * As {@link #toAllAsRoomAllows(String, List)}, for messages to several outputs, in the order
   * given (since 0.14): such as a script's returned list of output and message pairs. The shares
   * are cut across the outputs, in that order; the same rules apply. A message to the error output
   * in the list is sent as any message to the error output is, and is not part of the shares.
   */
  public static Outputs toAllAsRoomAllows(List<Emission> emissions) {
    Objects.requireNonNull(emissions, "emissions");
    return new Outputs(
        List.copyOf(emissions), List.of(), List.of(), null, null, false, List.of(), null, true);
  }

  /**
   * Hands a message it is processing back ("not yet"): offered again once {@code recallAfter} has
   * passed, not when something new arrives. With {@code recallAfter} null it is offered again only
   * to a new instance; until then only a later handler call can take it. See {@link NotYet}.
   */
  public static Outputs notYet(Message message, Duration recallAfter) {
    return NONE.andNotYet(message, recallAfter);
  }

  /** Also sends a message to an output (the same output may be named more than once). */
  public Outputs and(String output, Message message) {
    requireNotError();
    return new Outputs(
        add(emissions, new Emission(output, message)),
        failures,
        notYet,
        null,
        null,
        allOrNothing,
        streams,
        null,
        asRoomAllows);
  }

  /** Also sends one message it is processing to the error output, with what went wrong. */
  public Outputs andError(Message message, String what) {
    requireNotError();
    return new Outputs(
        emissions,
        add(failures, new Failure(message, what)),
        notYet,
        null,
        null,
        allOrNothing,
        streams,
        null,
        asRoomAllows);
  }

  /** Also hands a message it is processing back ("not yet"); see {@link NotYet}. */
  public Outputs andNotYet(Message message, Duration recallAfter) {
    requireNotError();
    return new Outputs(
        emissions,
        failures,
        add(notYet, new NotYet(message, recallAfter)),
        null,
        null,
        allOrNothing,
        streams,
        null,
        asRoomAllows);
  }

  /**
   * Asks that the messages of this result be delivered all or nothing. Since 0.16 every result is:
   * room is reserved at every node its messages go to (this node's own inbox too, for a message it
   * sends back to itself) before any is delivered. With no room now, the result waits for room a
   * bounded time (the lesser of the server's result wait and the node's time limit), keeping its
   * turn; if room does not come in time, or never could, none is delivered and the message it was
   * processing leaves by the error output once, in words saying how many messages for which outputs
   * were not delivered. So this call changes nothing now; it is kept so plugins built for earlier
   * versions still build and say what they rely on. A result sent on as the nodes after it have
   * room ({@link #toAllAsRoomAllows}) is all or nothing share by share instead, and cannot also ask
   * for this.
   */
  public Outputs allOrNothing() {
    requireNotError();
    requireNotAsRoomAllows("all or nothing as one");
    return new Outputs(emissions, failures, notYet, null, null, true, streams, null, asRoomAllows);
  }

  /**
   * Also opens a stream on one of the node's stream outputs ({@link NodeType#streamOutputs}),
   * starting from {@code origin} (usually the message being handled). The engine runs {@code
   * writer} on the stream's own virtual thread once this result has been accepted, so the node's
   * worker is not held while the bytes flow, and nothing is sent before the handler returns. The
   * writer's writes wait while the nodes reading the stream are behind. Returning from it ends the
   * stream cleanly; throwing fails the whole stream.
   *
   * <p>The stream is part of the result, which is then all or nothing ({@link #allOrNothing()}):
   * when the server has no room for another stream, nothing of the result is delivered and the
   * message leaves by the error output in words. A stream output connected to nothing opens no
   * stream and runs no writer.
   *
   * <p><b>Provisional: may change before 1.0</b>, with {@link #allOrNothing()}.
   */
  public Outputs andStream(String output, Message origin, StreamInfo info, StreamWriter writer) {
    requireNotError();
    requireNotAsRoomAllows("given a stream");
    return new Outputs(
        emissions,
        failures,
        notYet,
        null,
        null,
        true,
        add(streams, new Opening(output, origin, info, writer)),
        null,
        asRoomAllows);
  }

  /**
   * As {@link #andStream(String, Message, StreamInfo, StreamWriter)}, with a writer that ends with
   * a result of its own ({@link ResultWriter}). Since Node API 0.8.
   *
   * <ul>
   *   <li>The stream ended cleanly ({@code write} returned without throwing and the stream was not
   *       cut afterwards by a reader failing or a stop): the writer's result is sent after the
   *       stream's {@code ended}, as a handler's result is.
   *   <li>No room for another stream: as with a plain writer, nothing of this result is delivered
   *       and the message leaves by the error output in words; {@link ResultWriter#refused} is
   *       called besides, and its result is sent.
   *   <li>Nothing connected to the output: this result is delivered as usual (no stream, no {@code
   *       write}); {@link ResultWriter#refused} is called besides, and its result is sent.
   * </ul>
   */
  public Outputs andStream(String output, Message origin, StreamInfo info, ResultWriter writer) {
    return andStream(output, origin, info, new ResultWriter.Writing(writer));
  }

  /** The streams this result opens (from {@link #andStream}). */
  public List<Opening> streams() {
    return streams;
  }

  /**
   * Whether its messages are sent on as the nodes after it have room ({@link #toAllAsRoomAllows}).
   * Since 0.14.
   */
  public boolean isAsRoomAllows() {
    return asRoomAllows;
  }

  /** Whether {@link #allOrNothing()} was asked for (since 0.16 every result is delivered so). */
  public boolean isAllOrNothing() {
    return allOrNothing;
  }

  private void requireNotAsRoomAllows(String what) {
    if (asRoomAllows) {
      throw new IllegalStateException(
          "A result sent on as the nodes after it have room (toAllAsRoomAllows) cannot also be "
              + what);
    }
  }

  private void requireNotError() {
    if (isError()) {
      throw new IllegalStateException("An error result cannot carry other outputs");
    }
  }

  private static <T> List<T> add(List<T> list, T item) {
    List<T> out = new ArrayList<>(list.size() + 1);
    out.addAll(list);
    out.add(item);
    return Collections.unmodifiableList(out);
  }

  /**
   * Every message the handler is processing leaves by the error output; this one in place of the
   * message with its id. Same effect as throwing {@link NodeError}.
   */
  public static Outputs error(Message message, String what) {
    Objects.requireNonNull(message, "message");
    return new Outputs(
        List.of(), List.of(), List.of(), message, what == null ? "" : what, false, List.of());
  }

  /**
   * As {@link #error(Message, String)}, with details: a small JSON object saying more than the
   * words (what a far end answered, how far a stream got), carried in {@link ErrorRecord#details()}
   * and shown with the error. The engine keeps at most 4 KB of it as JSON text; a larger one is
   * replaced by {@code {"truncated": true, "bytes": n}} and the node's log says so. Since Node API
   * 0.9.
   *
   * @param details a JSON object, or null for none
   * @throws IllegalArgumentException when details is not a JSON object
   */
  public static Outputs error(Message message, String what, JsonNode details) {
    Objects.requireNonNull(message, "message");
    if (details != null && !details.isObject())
      throw new IllegalArgumentException("details must be a JSON object");
    return new Outputs(
        List.of(),
        List.of(),
        List.of(),
        message,
        what == null ? "" : what,
        false,
        List.of(),
        details == null || details.isEmpty() ? null : details);
  }

  public List<Emission> emissions() {
    return emissions;
  }

  /** Messages it was processing, for the error output, one by one (from {@link #andError}). */
  public List<Failure> failures() {
    return failures;
  }

  /** Messages it was processing, handed back. */
  public List<NotYet> notYet() {
    return notYet;
  }

  /** True for {@link #error}: every message it is processing leaves by the error output. */
  public boolean isError() {
    return errorMessage != null;
  }

  /** The message for the error output, or null. */
  public Message errorMessage() {
    return errorMessage;
  }

  /** What went wrong, or null. */
  public String errorWhat() {
    return errorWhat;
  }

  /** The error's details ({@link #error(Message, String, JsonNode)}), or null. Since 0.9. */
  public JsonNode errorDetails() {
    return errorDetails;
  }
}
