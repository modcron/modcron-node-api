# Node API (provisional)

The Java library for building node types. Package `com.modcron.node`, artifact `com.modcron:modcron-node-api`.
It depends on Jackson 3 (`tools.jackson.core:jackson-databind`) and nothing else.

**Status:** provisional (before 1.0). Not published; it may change freely until it is.

The implementing bot may adjust signatures where Java requires it, and must report each change so this file and the decision log are updated. It must not change the rules in "Rules the engine guarantees".

## A node type in one class

```java
@NodeType(id = "change", name = "Change", category = "logic", icon = "adjustments-horizontal",
          description = "Sets or alters the payload, tags and priority.", simulateSafe = true)
public class Change implements ProcessNode<Change.Config> {

    public record Config(
        @Field(label = "Set", kind = FieldKind.ROWS, help = "Path and value pairs to set.") List<SetRule> set,
        @Field(label = "Add tags") List<String> addTags) {}

    public record SetRule(@Field(label = "Path", kind = FieldKind.PATH) String path,
                          @Field(label = "Value", kind = FieldKind.JSON) JsonNode value) {}

    @Override
    public Outputs onMessage(Message in, NodeHost<Config> host) {
        Message out = in;
        for (SetRule r : host.config().set()) out = out.withValueAt(r.path(), r.value());
        return Outputs.to("out", out);
    }
}
```

## Annotations

```java
@Target(TYPE) @Retention(RUNTIME)
public @interface NodeType {
    String id();                         // [a-z][a-z0-9-]*, permanent: it is stored in configurations
    String name();                       // shown in the palette
    String shortName() default "";       // for tight places, e.g. "JS f()"; empty = the name
    String summary() default "";        // since 0.13: one or two sentences, at most 160 characters, for a person choosing a node; empty = the description's first sentence
    String description() default "";     // the full reference, in paragraphs (see "Writing the description")
    String category() default "general"; // palette section: triggers, logic, code, flow-control, stores, output, general
    String icon() default "";            // a Tabler outline icon name, e.g. "adjustments-horizontal"
    String[] outputs() default {"out"};  // the error output is implicit and never listed
    String outputsNote() default "";     // dynamic outputs only: one sentence on how they come about (max 200 chars); since 0.3
    boolean simulateSafe() default false; // true only if handling a message has no effect outside Modcron
    boolean actsOnNodes() default false;  // must be true to use NodeHost.control()
    boolean takesOutsideInput() default false;  // the message carries content that someone outside the server wrote
    boolean oneWorker() default false;           // since 0.6: holds messages back or looks into its inbox; see Workers
    boolean palette() default true;              // since 0.9: false = kept for old flows, not offered for new nodes; see Kept for old flows
    String replacedBy() default "";              // since 0.9: with palette = false, the type that replaces it ("typeId" or "pluginId:typeId")
}

@Target(RECORD_COMPONENT) @Retention(RUNTIME)
public @interface Field {
    String label() default "";
    String help() default "";
    FieldKind kind() default FieldKind.AUTO;   // AUTO picks from the Java type
    boolean required() default false;
    String defaultValue() default "";          // JSON text
    String[] options() default {};             // for SELECT and MULTISELECT; a String SELECT's value that is none of them is a check warning (for now)
    String[] optionLabels() default {};        // since 0.25: the words shown for each of options(), same order and count; empty = the options
    String language() default "";              // for CODE: "javascript", "json", "text"
    String showWhen() default "";              // "otherField=value", "otherField=a|b|c", "otherField!=a|b"
    String[] nodeTypes() default {};           // for NODE: allowed node type ids; empty = any
    boolean processingOnly() default false;    // for NODE: no triggers
    String actionsOf() default "";             // for NODE_ACTION: the NODE field whose node's actions are offered
    boolean templates() default false;         // for TEXT, MULTILINE, JSON, KEY_VALUE, LIST: the text may hold {{path}} templates
    String optionsFrom() default "";           // since 0.6: SELECT/MULTISELECT choices come live (see "Live choices and parameters")
    String[] optionsDependOn() default {};     // since 0.6: the fields the live list depends on
    String paramsFrom() default "";            // since 0.6: for PARAMS
    Snippet[] snippets() default {};           // since 0.13: for CODE, the Insert menu
    String reference() default "";             // since 0.13: for CODE, a short reference beside the editor
    String serviceType() default "";           // for SERVICE: the service type id a chosen service must have
    String pathField() default "";             // for LISTENER: the field with the path (cross-namespace check)
    String methodField() default "";           // for LISTENER: the field with the HTTP method
    boolean webSocket() default false;         // for LISTENER: the path is a WebSocket path
    boolean notCopiedOnDuplicate() default false; // in a service type: a value two services must not share (left empty on duplicate)
}

public enum FieldKind { AUTO, TEXT, MULTILINE, NUMBER, BOOLEAN, SELECT, MULTISELECT, SECRET, VARIABLE,
                        DURATION, SCHEDULE, KEY_VALUE, ROWS, LIST, CODE, PATH, JSON, NODE, NODE_ACTION, NODES, GROUP, SERVICE, LISTENER, FILE, SOCKET, PARAMS }

@Target(METHOD) @Retention(RUNTIME)
public @interface ControlAction { String value(); String description() default ""; String label() default ""; }
// label (since 0.6): the words people see ("Generate key"); empty: the name, title-cased
```

- **Config is a Java record.** Its components and their `@Field` annotations are the config schema. A node type with no config uses `NoConfig`. The record is the type argument of `ProcessNode<C>` or `TriggerNode<C>`, given directly or through generic base classes and interfaces (`class Foo extends Base<Foo.Config>` with `Base<C extends Record> implements TriggerNode<C>`). If it cannot be determined (a raw type, or a type variable no subclass fixes), the node type does not load and the plugin problem names the class.
- **AUTO** maps `String` to TEXT, numbers to NUMBER, `boolean` to BOOLEAN, enums to SELECT, `Duration` to DURATION, `List<record>` to ROWS, a list of an enum to MULTISELECT, a record to GROUP, other lists (such as `List<String>`) to LIST (a list of plain values, saved as a JSON array; `"list"` in the catalogue), `Map<String,String>` to KEY_VALUE, `JsonNode` to JSON.
- **A MULTISELECT field holds several of a fixed set** (since Node API 0.5): a `List<String>` with `options`, or a `List` of an enum (AUTO picks it, the enum's names the options). It is saved as a JSON array of the chosen values (`[]` for none); `defaultValue` is a JSON array of options, such as `["sunrise","sunset"]`. The draft check refuses a value that is not an option, naming them; `required` means at least one. Another field's `showWhen` naming it shows when any chosen value is among the rule's (`events=dawn|dusk`), `!=` when none is. A MULTISELECT that is not a `List`, has no options, or whose default holds what is no option stops the node type loading.
- **A NODE field holds a node's id** (a `String`): a node in the same namespace, any flow, picked in the window rather than typed. `nodeTypes` narrows it to nodes of those types, `processingOnly` to processing nodes. The draft check reports a node that is missing or does not fit.
- **A NODE_ACTION field holds an action's name** (a `String`): one of the actions of the node chosen in the NODE field named by `actionsOf`, which are its engine actions (for a processing node pause, resume, release, disable, enable, reset, clear-inbox; for a trigger disable, enable, reset) and then its node type's control actions. The draft check reports an action that node does not offer. The Control core node uses both: `target` (NODE) and `action` (NODE_ACTION, `actionsOf = "target"`).
- **A NODES field holds several nodes and/or whole flows** (since 0.15) of the node's namespace, in the order chosen: a JSON array of `{"node": id}` and `{"flow": id}`, held as a `List<NodeRef>` (exactly one of `node` and `flow` set). Ids, never names, so a rename changes nothing. `nodeTypes` and `processingOnly` narrow which nodes may be chosen, a whole flow standing for those of its nodes that match. An id the draft no longer has is a warning of the draft check, never an error; the engine leaves it out until it comes back. The Node Activity core node uses it.
- **`showWhen`** shows a field only when another field of the same record has a value: `operator=equals` (that value), `operator=equals|contains|greater` (any of them), `operator!=exists` or `operator!=exists|has tag` (none of them). Values are compared as text: strings as they are, enums by name, numbers and booleans as written in JSON, an absent value as the empty text (so `mode=` means "mode is empty"). A field whose rule is not met is hidden in the window, and the draft check leaves it out: no required, path, node or node-action check, and the node type's own problems on that field are dropped, so a hidden field never blocks a deploy. **Checked when the node type loads:** a rule that is malformed, names a field the record does not have (or the field itself), or compares a select or boolean field with a value it cannot have (`mode=medium` when mode is fast or slow; `on=yes`) stops the node type loading, and the plugin problem names the class and field.
- **A GROUP field is a record inside the config,** shown as a group of its own fields (each with its own `@Field`) and saved as a nested JSON object. AUTO picks it for any record-typed component; `kind = JSON` keeps the record as a raw JSON box instead. An absent group binds as the record with its fields' defaults, never null. Groups may nest; a record that contains itself does not load. The engine's field checks (required, path, node, node-action) apply inside a group, and its problems name the field by its place: `server.host`. `showWhen` and `actionsOf` inside a group name fields of the same group.
- **A CODE field can bring an Insert menu and a short reference** (`snippets` and `reference`, since 0.13). `@Snippet(label, group, code)`: `label` is unique within its group, `group` is the heading it is listed under (empty: ungrouped), `code` is not empty and is inserted as written at the cursor, on its own line at the current indent (no placeholders, no parameters). There is no fixed number of snippets: as many as are useful, grouped. The server checks none of this and shows what the type gives; the kit's `CodeHelp.check(MyNode.class)` checks labels and code in the node's own test. `reference` is a short text (about 25 lines at most) in the help subset, shown in a collapsible panel by the editor: what the code can use and what it returns. A new node still gets its starting code from `newNodeValue`; both appear in the type's descriptor (`GET /node-types`, field `snippets: [{label, group, code}]` and `reference`).
- **A SECRET field holds the secret's name.** The node reads the value with `host.secret(name)`. Names starting with `modcron.` are reserved for the server's own secrets (such as its GitHub token): `host.secret` returns null for them, and the draft check refuses a SECRET field naming one.
- **A control action** is a public no-argument method on the node class annotated `@ControlAction`. It runs at once on the caller's thread, possibly while `onMessage` runs, so it must be thread-safe.
- **Its level** (`level`, since 0.11) is the key it needs: `OPERATE` by default; `CONFIGURE` for one whose answer is a secret (switched off while the server is locked down); `CREDENTIAL_UPKEEP` (since 0.13) for the upkeep of the node's or its service's own credentials and of the keys it trusts (generate, replace or forget its key; forget or replace a pinned host key), which needs what the server's secrets page needs: a Configure key, a whole-server one while locked down, none while strictly locked down.

### Writing the description (since 0.13)

A type's text does three jobs, and each has its own place:

- **`summary`**: one or two sentences, at most 160 characters. What the type does, for a person choosing it.
- **`description`**: the full reference for people and agents. Plain text with a small fixed subset: a blank line starts a new paragraph; a line starting `## ` is a heading; lines starting `- ` are a list; `code` in backticks. Nothing else (no links, tables or HTML); anything else shows as typed. The first paragraph, before any heading, is two to four sentences a person can stop after. Standard headings, in this order, only when there is something to say: `## What it does`, `## Input`, `## Output`, `## Settings` (only what the fields' help cannot say), `## Limits` (sizes, memory, time), `## Errors`, `## Good to know`. Leave out `## What it does` when it would only repeat the first paragraph; one heading of the type's own is allowed (after Output) where a feature would swamp Input, such as `## Stores`. Agents read the text as written, so it should read well as plain text.
- **`@Field(help)`**: one or two sentences; the same subset where more is needed. The editor shows the first paragraph and a "More" toggle for the rest.

`modcron-node-testing` (not available outside Modcron yet, see "Testing a node type") has `HelpTexts.check(MyNode.class, …)` for a plugin's own tests: it names a type with no `summary` or one over 160 characters, or a description over 600 characters with no blank line in it. The server itself never warns of or refuses a plugin for these.

## Processing nodes

```java
public interface ProcessNode<C extends Record> {
    default void start(NodeHost<C> host) throws Exception {}
    Outputs onMessage(Message in, NodeHost<C> host) throws Exception;
    default void stop(NodeHost<C> host) {}

    /** Output names for a given config. Default: the names in @NodeType. */
    default List<String> outputs(C config) { return null; }

    /** Problems with this config in this draft. Quick, no I/O. */
    default List<Problem> validate(C config, DraftView draft) { return List.of(); }

    /** Long-lived connections a node of this config holds while running (since 0.3; see below). */
    default List<ConnectionNeed> connections(C config, ServiceView services) { return List.of(); }
}
```

```java
public final class Outputs {
    public static Outputs none();
    public static Outputs to(String output, Message message);
    public static Outputs toAll(String output, List<? extends Message> messages);   // in that order
    public static Outputs toAllAsRoomAllows(String output, List<? extends Message> messages); // since 0.14: many messages, sent on as the nodes after it have room
    public static Outputs toAllAsRoomAllows(List<Outputs.Emission> emissions);           // since 0.14: the same, to several outputs in that order
    public static Outputs notYet(Message message, Duration recallAfter);   // hand back a message it is processing; see below
    public Outputs andNotYet(Message message, Duration recallAfter);
    public Outputs andError(Message message, String what);   // this message to the error output, the rest as returned
    public Outputs and(String output, Message message);
    public static Outputs error(Message message, String what);   // every message it is processing to the error output; same as throwing NodeError
    public Outputs allOrNothing();   // since 0.3, provisional (may change before 1.0): delivered whole or not at all; see below
}

public class NodeError extends Exception {        // an expected failure: goes to the error output
    public NodeError(String what);
    public NodeError(String what, Throwable cause);
}
```

- **Returning** is the only way a processing node emits.
- **Throwing `NodeError`** sends the input message to the error output with an error record.
- **Throwing anything else** is a crash.
- **`allOrNothing()`** (**provisional: may change before 1.0**; not yet a way to read large files in pages): the result's messages are delivered together or not at all. Room is reserved at every node they go to (this node's own inbox too, for a message it sends back to itself) before any is delivered; if any cannot take its copy now, for want of memory, none is delivered and the message it was processing leaves by the error output once: "Nothing of this result was delivered: the nodes after it have no room (…). Not delivered: N messages (… for out, 1 for more). Try again later, such as through a Delay wired back from the error output." For a result where a part without the rest is wrong: a page of rows and the request for the next page (CSV, File Read). Without it, each copy is delivered on its own and a refused one leaves by the error output alone.

### Waiting inside the handler

A handler may wait for more messages, or for a time, before it returns. This is how nodes that keep several messages are written (Delay, Batch, Join): the node's own thread simply waits.

```java
Message awaitNext(Duration limit);   // the next message from this node's inbox, or null once the limit has passed
Message awaitNext();                 // the same, without a limit
void sleep(Duration time);           // an engine-aware wait
```

A Batch node in ten lines:

```java
public Outputs onMessage(Message first, NodeHost<Config> host) {
    List<Message> batch = new ArrayList<>(List.of(first));
    Instant end = Instant.now().plus(host.config().interval());
    while (batch.size() < host.config().size()) {
        Message next = host.awaitNext(Duration.between(Instant.now(), end));
        if (next == null) break;                            // the interval is over
        batch.add(next);
    }
    ArrayNode items = host.json().arrayNode();
    for (Message m : batch) items.add(m.payload());
    return Outputs.to("out", first.withPayload(items));
}
```

- **Only inside `onMessage`,** on the node's own thread. Anywhere else (`start`, another thread) is an `IllegalStateException`.
- **Order.** `awaitNext` takes messages in the inbox's order: most urgent priority first, then oldest.
- **Messages being processed.** Each message taken stays with the handler until it returns. It returns one `Outputs` for all of them; any it does not send on are absorbed (for example into a batch). Inbox depth does not count them; the node status reports them as `processing` (the message being handled plus those taken).
- **Each message it was processing is handled.** It counts as handled, gets its own hop in the message log (left by the output its message id was sent to, else by none) and log lines written after it was taken are tied to it.
- **The time limit counts running time only.** Time spent in `awaitNext` or `sleep` does not count towards the time limit per message. Running past the limit is a crash, as always.
- **A time limit of the node's own** (since 0.28): a server may let only so many handlers compute at once, and one that comes back from a wait may then wait in line before it goes on. `Supplier<Duration> heldUp = host.timeHeldUp()`, called on the handler's thread as the timed work begins, tells from any thread how long that has been so far, a wait still going on included: add `heldUp.get()` to the limit before judging it. It does not count what the call itself waited for (a store, memory, `sleep`).
- **Paused, disabled or hard failed:** `awaitNext` gets nothing (it waits, or returns null at its limit). A release hands it exactly one message.
- **Failure.** If the handler throws `NodeError`, every message it is processing leaves by the error output with that error. If it crashes (including the time limit), every one of them leaves by the error output marked as a crash, and it counts as one crash. `Outputs.error(message, what)` sends that message in place of the message with its id, and every other message it is processing to the error output too. Retry of a crashed message applies only when the handler was processing one message.
- **The engine can end a wait.** Reset, a deploy that changes or removes the node, and a stop (shutdown) end `awaitNext` and `sleep` at once by throwing `WaitCancelled`, an `Error` that the handler must let propagate (whatever it returns afterwards is ignored). On reset the messages it is processing leave by the error output, as a message being handled does. On a deploy or a stop they go back into the inbox in their old places: a changed node takes them again; a removed node's inbox is resolved as the draft says (replaced, merged or deleted, which drops them with a warning); at a soft or drain shutdown they are saved with the rest of the inbox and taken again after the next start (a hard shutdown drops them, with an event). A handler that is running, not waiting, when a deploy lands is interrupted after the grace period and the messages it is processing leave by the error output. `WaitCancelled` also comes out of `payload()` and `reserve(bytes, wait)`; for these the message is not taken back.
- **A handler waiting without a limit is idle.** A drain at shutdown does not wait for it.
- **Simulate:** `awaitNext` returns null at once and `sleep` returns at once; each writes a "Simulated: ..." log line.

### Looking at the inbox, taking, and "not yet"

For nodes that must pick messages out of order (Join) or let some leave before others (Delay with per-message delays), a handler can see its inbox, take particular messages, and hand back a message it is not ready for. Nothing is kept between calls, so what is waiting stays in the inbox: counted, saved with it at a soft shutdown, and safe from a crash.

```java
List<WaitingMessage> inbox();                 // what is waiting, in the order it would be handled; read-only, nothing copied
Message take(String messageId);               // null if no longer waiting
List<Message> take(Collection<String> ids);   // those still waiting, in inbox order
// Outputs
Outputs.notYet(message, recallAfter)  /  .andNotYet(message, recallAfter)   // recallAfter null: offered again only to a new instance
.andError(message, what)                                             // one message to the error output
public record WaitingMessage(String id, String traceId, Instant arrivedAt, long arrivalSeq, int priority,
                             Set<String> tags, JsonNode payload, boolean notYet) {}
```

A Join in fifteen lines: a finished group leaves while an incomplete one is handed back.

```java
public Outputs onMessage(Message first, NodeHost<Config> host) {
    String group = first.valueAt("payload.group").asString();
    List<String> mates = new ArrayList<>();
    for (WaitingMessage w : host.inbox())
        if (group.equals(w.payload().path("group").asString()) && mates.size() < host.config().count() - 1)
            mates.add(w.id());
    if (mates.size() == host.config().count() - 1) {                 // complete: take the rest and join
        List<Message> all = new ArrayList<>(List.of(first));
        all.addAll(host.take(mates));
        return Outputs.to("out", first.withPayload(joined(all)).withSources(all));
    }
    if (waitedLongerThan(first, host.config().timeout()))             // e.g. first.previous(1).at()
        return Outputs.none().andError(first, "group " + group + " timed out");
    return Outputs.notYet(first, host.config().timeout());            // back to its place; recalled later
}
```

- **`WaitingMessage.payload` is only to be read:** the message still waits. A change is refused with an exception, and the waiting message stays as it came. Unless the node catches the exception, the message in hand leaves by the error output. To change it, take the message, or copy the payload (`deepCopy`).
- **Only inside `onMessage`,** like `awaitNext`. `take` works whether the message is offered or handed back, and even while the node is paused (the handler is already running). Messages taken are then processing, exactly as with `awaitNext`: each counts as handled, gets its own hop, and goes to the error output if the handler fails.
- **Not yet.** A message it is processing, named in `notYet`, goes back to its original place in the inbox (as it arrived: changes to it are dropped) and is *handed back*: the engine does not offer it again until `recallAfter` has passed. **Something new arriving does not recall it:** the new message is offered, and that handler call sees every handed-back message in `inbox()` and can `take` it. So a node that waits for company (Join) decides when the company arrives, and one that waits for a time (Delay) names that time as `recallAfter`. With `recallAfter` null a handed-back message is offered again only to a new instance (below); until then only a later handler call can take it: use null only when a later arrival's handler will find it through `inbox()` (as Join without a time limit does), and otherwise name a recall time. A handler that hands back the new message too leaves both waiting; there is no spinning. An arrival into an inbox with thousands handed back costs one handler call. While only handed-back messages are waiting and none is due, the node is idle. A handed-back message does not count as handled and gets no hop.
- **Which message is offered.** The worker and `awaitNext` take the first offerable message in inbox order (priority, then arrival): a new low-priority arrival behind handed-back urgent ones is what is offered, and its handler sees the urgent ones first in `inbox()`. Handed-back messages become offerable again, in their places, when their recall times pass (soonest first, whatever their places).
- **Otherwise it is an ordinary waiting message:** inbox depth counts it; a release on a paused node offers one message even if it was handed back; reset, a deploy that changes the node, a crash restart and a start with saved inboxes offer every handed-back message once to the new instance (it does not know why they were handed back); a message moved by a deploy into another inbox is offerable there; clear inbox drops it; merges and soft shutdown move or save it with the rest. The time limit per message does not run while it waits.
- **One result for every message it is processing.** Each is either sent on (matched by message id), failed one by one with `andError`, handed back with `andNotYet`, or absorbed. Handing back or failing a message the handler is not processing, or handing back a message it also sends on, is a crash. `Outputs.error(...)` (and throwing `NodeError`) still sends every message it is processing to the error output.
- **Arrival order: `arrivedAt` and `arrivalSeq` travel together**, on the offered `Message` and on each `WaitingMessage`. Within one inbox a lower `arrivalSeq` arrived earlier, also when two messages have the same `arrivedAt` (common under `NodeHarness`, whose clock stands still). A message keeps its number while it waits: handed back and offered again, taken and put back, at the end of a cancelled wait, moved to another inbox at a deploy, and over a restart with saved inboxes (where it still sorts before anything that arrives after the restart). That is all it promises: the numbers are not consecutive, mean nothing across inboxes, are not logged with the message nor kept past this inbox (the next inbox gives a new one), and say nothing about priority (the inbox order is priority first). Outside an inbox (a trigger's new message, simulate, `NodeTester`) it is 0, with no meaning. Order by `(arrivedAt, arrivalSeq)` to break ties, as Delay, Join and Batch do.
- **The message debug data** shows, per hop, how often the message was handed back there and for how long (`notYetCount`, `notYetMillis`).
- **Simulate:** `inbox()` is empty, `take` finds nothing, and handed-back messages are listed as a log line.

## Streams (since Node API 0.6)

A node type may have **stream inputs** and **stream outputs** beside its message outputs:
`@NodeType(streamInputs = {"in"}, streamOutputs = {"out"})`. A stream output connects only to a stream input. A node
type with any stream connector also has the message output **`ended`**, added by the engine. `ended` and `error` are
not stream connector names. A trigger has no stream connectors (for now).

**Opening a stream from a message:** `Outputs.to(...).andStream(output, origin, info, writer)`. The writer
(`StreamWriter`, `void write(OutputStream)`) runs on the stream's own virtual thread **after** the result has been
accepted, so the node's worker is free and nothing is sent before the handler returns. Its writes wait while the
readers are behind. Returning ends the stream cleanly; throwing fails it whole. The result is all or nothing: when
the server has no room for another stream, nothing of it is delivered and the message leaves by the error output in
words ("Nothing of this result was delivered … no room for another stream: 6 streams hold 1.50 MiB of the 1.75 MiB
streams may hold …"). An output connected to nothing opens no stream and runs no writer. *Provisional until 1.0*,
with `allOrNothing()`.

**Reading a stream:** implement `StreamNode<C>` beside `ProcessNode<C>`:
`void onStream(StreamIn in, StreamOuts outs, StreamHost<C> host)`. The engine calls it once per stream reaching one
of the node's stream inputs, on that stream's own virtual thread. `in.body()` is an `InputStream` (a read waits for
bytes; -1 at the clean end); `in.origin()` the message it started from; `in.info()` its name, content type and
length (-1 if not known); `in.input()` the input it reached. `outs.open(output, info)` opens one of its stream
outputs once (null info passes on what came in); the engine ends every opened output when the handler returns.

- **Each stream has an instance of its own**, made from the node's config with `start` and `stop` around the stream.
  It shares no instance state with the instance handling messages, nor with other streams' (on a node with several
  workers too); share through context (the atomic update) or a service. Many streams run through one node at once.
- **Returning** ends the node's part cleanly; what it did not read is dropped (counted in `ended` as
  `bytesDropped`), never waited on. **Throwing** (or `NodeError`) takes the whole stream down: every read and write on
  it then throws `StreamFailed` (an `IOException`), the origin leaves this node's error output with the error, and
  every node's `ended` says `failed`. Write files with `FileRef.write`: the file is put in place only when the writer
  returns, so a failed stream leaves no partial file.
- **`ended`:** when the last node on the stream has finished, each node the stream passed sends one message on its
  `ended` output, descending from the origin: `{status: "ended" | "failed" | "stopped", input, bytesIn, bytesOut,
  bytesDropped?, messagesSent?, durationMs, reason?}`.
- **`StreamHost`** offers what a message handler's host does: config, node, log, alarm, context, variables, secrets,
  services, files, HTTP client, network, working memory. Not: `awaitNext`, `inbox`, `take`, `reply`, `control()`,
  `webSockets()` (they throw in words).
- **`StreamHost.send(output, message)`** sends a message on a message output while the stream runs (a node making
  messages of a stream, such as one per line). It waits while the flow has no room for new work: the inboxes past
  half their budget, as for any new work, or a target's inbox closed for want of memory, until room
  is reserved at every target whole; it is never refused for memory. A message larger than all the inboxes may hold
  could never be let in: `send` fails the stream in words at once (`StreamFailed`). While it waits the node
  does not read, so the source waits too: a file of any size goes through the smallest server. Build the message from
  the origin (`in.origin().withPayload(piece)`): one hop from it, whatever the stream's length.
- **Idle:** a stream on which no byte moves for its idle time, while nobody waits for a reader or for room, is ended
  (`stopped`, "no byte moved for 120 s (the stream's idle time)"). The idle time is the shortest of its nodes':
  engine setting `streamIdleSeconds`, else the type's `@NodeType(streamIdleSeconds)`, else 120 s.
- **Simulating** never opens a stream: the writer does not run; the log says "Simulated: would open a stream on out
  (data.bin, 2147483648 bytes); not opened".

**With several workers** (a node's engine setting): a stream handler still runs on an instance of its own, one per
running stream; `oneWorker` bounds message workers only.

### Workers

An operator may run a processing node as several **workers**: the engine setting `workers` (1 by default, up to the server setting `modcron.engine.max-workers`, 64 unless raised). Each worker is its own instance of the node type, made with its public no-argument constructor and started with `start(host)` on a `NodeHost` of its own; each handles one message at a time; all take from the node's one inbox, the next message going to the first idle worker. So above 1, messages are handled at once and **in no set order**. Nothing in a node type needs to change for it, with these rules:

- **Instance state is per worker.** A field of the instance sees only the messages its worker handles. A type whose instance must see every message (a join, a batch, a delay), or that holds messages back (`Outputs.notYet`) or looks into its inbox (`inbox()`, `take`, `awaitNext`), declares **`@NodeType(oneWorker = true)`**: the draft check then refuses more than one worker in words. A type without it that still does any of these while running several workers has that message refused: it leaves by the error output with "This node type looks into its inbox or holds messages back, so it must run one worker: set Workers to 1", and the node raises that alarm.
- **Node context is one per node**, shared by its workers: a node that counts there uses the atomic update (`context().update`). **Services** are shared, as for clones.
- **Control actions** run on one worker's instance (the first): a type whose actions change its instance's state declares `oneWorker`.
- **Working memory** (`host.memory()`) is reserved per worker, each worker's host its own.
- A crash restarts that worker's instance alone and counts against the node; a reset, a stop, or a deploy that changes the node replaces all of them.
- Triggers have no workers.
- **Only some configs need one worker** (since 0.9): `oneWorker` is for the whole type. When only one setting
  needs it, read the node's Workers setting in `validate` with `draft.workers()` (1 when not set) and refuse that
  setting with more than one, in your own words: `Problem.error("mode", "Mode 'in order' runs one worker only:
  set Workers to 1")`.

`NodeHarness.Builder.workers(n)` runs a node under test as `n` workers; its `start()` refuses a config the draft
check refuses, your `validate` included.

## Triggers

```java
public interface TriggerNode<C extends Record> {
    void start(TriggerHost<C> host) throws Exception;   // set up listeners; must return promptly
    default void stop(TriggerHost<C> host) {}
    default List<String> outputs(C config) { return null; }
    default List<Problem> validate(C config, DraftView draft) { return List.of(); }
    default List<ConnectionNeed> connections(C config, ServiceView services) { return List.of(); }   // since 0.3
}

public interface TriggerHost<C extends Record> extends NodeHost<C> {
    Message newMessage(JsonNode payload);           // new own id and trace id
    void emit(String output, Message message);      // through the engine, into the next inboxes
    HttpSource http();                              // engine-provided HTTP listener
    WebSocketSource webSocket();                    // engine-provided WebSocket listener and client
    HttpSource http(String listener);               // on the HTTP listener for flows of that name ("default" = the standard one)
    WebSocketSource webSocket(String listener);
    ScheduleSource schedule();                      // engine-provided scheduler
    void fail(Throwable cause);                     // report that the listener died: counts as a crash
}

public interface HttpSource {
    Registration listen(String method, String path, HttpHandler handler);   // method "*" = any; path relative to the namespace
}
public interface HttpHandler { void handle(HttpRequest request, PendingReply reply); }
public record HttpRequest(String method, String path, Map<String, String> query,
                          Map<String, List<String>> headers,   // names in lower case
                          String contentType, byte[] body) {
    public String bodyText();                 // UTF-8
    public String header(String name);        // first value, any case, or null
}
public record HttpReply(int status, Map<String, String> headers, byte[] body) {
    public static HttpReply json(int status, JsonNode body);
    public static HttpReply text(int status, String body);
    public static HttpReply status(int status);
}
public interface PendingReply {
    boolean send(HttpReply reply);            // false if already answered or timed out (first answer wins)
    boolean isOpen();
}
public interface ScheduleSource {
    Registration every(Duration interval, Consumer<ScheduledRun> tick);                   // first tick one interval from now
    Registration every(Duration interval, Instant lastRun, Consumer<ScheduledRun> tick);  // first one interval after lastRun, at once if past, never later than one interval from now
    Registration cron(String expression, ZoneId zone, Consumer<ScheduledRun> tick);       // cron.md: 5 fields, or 6 with seconds first, or @daily etc.; zone null = the server's
    Registration cron(String expression, ZoneId zone, Instant lastRun, boolean runMissed,
                      Consumer<ScheduledRun> tick);   // never at or before lastRun; runMissed: the latest time missed since lastRun runs once, at once
}
public interface WebSocketSource {
    Registration listen(String path, WebSocketHandler handler);    // path relative to the namespace
    Registration connect(URI url, Map<String, String> headers, WebSocketHandler handler);   // ws: or wss:
}
public interface WebSocketHandler {                 // events of one connection arrive one at a time, in order
    int REFUSED_BY_SERVER = 4013;   // closed(): refused or dropped for want of memory (never sent on the wire)
    default void opened(WebSocketConnection connection) {}
    void text(WebSocketConnection connection, String text);         // a whole text message
    default void binary(WebSocketConnection connection, byte[] data) {}
    default void closed(WebSocketConnection connection, int code, String reason) {}   // 1006 if connect failed
}
// Connections made out take from the server's connections share (setting modcron.connections.memory):
// each open connection holds 100 KB (140 KB over wss), frames waiting to
// be sent count at their size, a message being received at three times its size. A connect past it, or a message
// being received past it, closes with REFUSED_BY_SERVER and a reason starting "too many outbound WebSocket
// connections for this server's memory" that names the setting; back off before connecting again. A send past it
// returns false. The largest message either way is a third of the budget, at most 16 MiB (past it: 1009).
// REFUSED_BY_SERVER only ever means this server: a remote that itself closes with 4013 arrives as 4000, with the reason
// "the remote closed with 4013: <its reason>" (a flow that relied on an application's own 4013 now sees 4000). When
// frames send() took were never sent (the connection ended, or was closed 1013 for falling behind), closed()'s reason
// ends "; N frames accepted but not sent (X KiB)", so a node can say so in its log.
public interface WebSocketConnection {
    String id();                              // unique in the server while it runs
    String path();                            // the listen path, or the URL connected to
    Map<String, String> query();              // of the opening request; empty when connected out
    Map<String, List<String>> headers();      // names in lower case; empty when connected out
    boolean isOpen();
    boolean send(String text);                // false if closed or the send failed
    boolean send(byte[] data);
    void close();
    default void close(int code, String reason) { ... }   // since 0.3: see below
}
public record ScheduledRun(Instant scheduledAt, Instant startedAt) {}   // when it was meant to run, and when it started
public interface Registration extends AutoCloseable { void close(); }
public class TriggerDisabled extends RuntimeException {}   // thrown by emit on a disabled trigger
public class Overloaded extends TriggerDisabled {}         // (0.17: fact(), advice()) thrown by emit when an inbox it goes to is closed for want of memory, or the inboxes together are full
public final class ConnectionsFull extends RuntimeException {}  // since 0.3: a long-lived connection refused for the server's memory (or its platform threads); wait and try again
```

- **A trigger's callbacks run on engine threads.** They must only build a message and call `emit`.
- **Cron expressions** are those of [cron.md](cron.md): fields, names, `*`, `?`, ranges, steps, lists, `L`, `W`, `#`, macros and limits. The rules are Spring's, except that a day-of-month rule (`nW`, `L-n`) never leaves its month.
- **The scheduler:** intervals count elapsed time; a change of the wall clock does not move them. Cron schedules are computed on the wall clock and checked against it at least once a minute: a run is identified by its scheduled time and runs never twice for the same scheduled time, unless the clock itself was corrected by more than three hours (then the schedule says so once, as an event `clock-corrected` with its node log line, naming the times that run again), a step or slew of the clock cannot fire it twice or make it more than a minute late, a forward jump of more than 3 hours skips the runs it jumps over, and daylight saving follows cron's rule (a local time skipped when the clocks go forward runs once, just after the jump; one repeated when they go back runs once, the first time; for fixed seconds, minute and hour, while `*` there goes by the wall clock). To keep this across restarts, keep the `scheduledAt` of the last tick (in node context) and pass it as `lastRun` at start; the Schedule node does. A trigger by hand is not a tick: do not count it as the last run. A tick due at once from inside `start` (a missed run, an overdue interval) is held until `start` has returned, so it cannot be emitted before the trigger is listening; if `start` fails, it is dropped. Only the latest held tick of each schedule is kept, so a slow `start` releases one per schedule. A trigger's `validate` checks a cron expression with `Cron.check(expression)`: the scheduler's own parser, which also refuses an expression that never runs, such as `0 0 30 2 *`.
- **`emit` on a disabled trigger is refused** (it throws `TriggerDisabled`); the HTTP source answers "unavailable" itself.
- **A disabled trigger does not run** (since 0.3): disabling it calls its `stop()` and closes everything it registered (paths, schedules, connections it made), as a redeploy does; enabling starts a new instance (`start()` again). Its node context and counters are kept: a stop and a start, not a reset. While it is disabled the engine keeps its HTTP and WebSocket paths, answering "unavailable" (503 with `Retry-After: 5`; a WebSocket connection is closed at once with 1013, "this trigger is not accepting connections: try again later", as are the connections it had when it was disabled), so senders retry later and nobody else takes the path; after an enable the new instance takes them back without a gap. A trigger disabled when it is deployed, or held disabled at a server start, is not started: if it ran before and its config is the same, its paths stay reserved; if not (deployed disabled, or redeployed with a new config while disabled), it has no path until it is enabled (404), and the deploy says so. After an enable its schedules start at their next time: an interval keeps its beat, a cron schedule runs no missed run (those are released only at a server start or a deploy). A reset of a disabled trigger clears its crashes and alarm and starts nothing. **While a trigger restarts** (a reset, a crash's restart, or a deploy that changes its config), its HTTP and WebSocket paths are held the same way: they answer 503 "unavailable" (WebSocket: 1013, the same words; its clients are closed so too) until the new instance takes them back, never 404, since a webhook sender may take a 404 for "this address is gone"; a path the new config no longer has answers 404 once the new instance is up. A hard failed trigger keeps its paths too, answering 503 until a person resets it: paths are let go only when the node leaves the running configuration or its config no longer has them.
- **`emit` is refused when an inbox it goes to is closed for want of memory, or when the inboxes together are full** (it throws `Overloaded`, a `TriggerDisabled`): the inboxes hold about as much as the server's memory allows, and those that hold the most are closed first; when all of that memory is in use, an open one takes nothing more either (the Server API's `GET /alarms`, `kind` `memory`). Nothing was emitted, to any of the nodes it is wired to: an emit is all or nothing (room is reserved at every target before any copy is delivered), so a caller told to try again cannot give one branch a second copy. Tell the caller to try again later (HTTP In answers 503), or let it propagate. It is not a crash. A trigger that says nothing when it catches a `TriggerDisabled` (as a disabled trigger does) must catch `Overloaded` first: else a message refused for want of room is lost without a word. So while the budget is full, a trigger's (a Schedule's, say) whole emit is refused at the trigger, and its refusals count there, not at the node after it. A processing node's output refused for want of memory (its inbox closed, the budget full) goes to its error output instead, and **an error message for a memory refusal does not carry the refused payloads**: its `payload` and each history entry's `payload` are `{"payloadNotKept": {"reason": "memory", "bytes": n}}` (`"size"` when the message alone fills the inboxes' budget, such as a loop whose history grew), its attachments are dropped, and `error.what` says what was refused and how big. An error handler for such errors gets the trail (node, output, time, tags of each hop), not the data. Errors for any other reason carry the full message.
- **Several HTTP listeners.** A server may offer extra HTTP listeners for flows (server settings, each on its own port). `http()` and `webSocket()` use the standard listener `"default"`, whose paths start with the namespace (`/hooks/<namespace>/<path>`); `http(name)` and `webSocket(name)` use another, whose paths are free (the whole URL path, unique across namespaces). A node type lets the user choose with a field of kind `LISTENER` (catalogue kind `listener`): its value is the listener's name, and empty or null means `"default"`, so pass it straight to `http(name)` / `webSocket(name)`. The draft check refuses a name the server does not have (`DraftView.listenerExists(name)` is there for other checks, and is true for null or blank, the standard listener); registering on an unknown listener fails the trigger's start. Paths are unique per listener, so a node type that checks for duplicate paths compares them within one listener. On an extra listener paths are shared by all namespaces, which a node type's `validate` cannot see (`otherConfigs` covers its own namespace): name the path and method fields on the LISTENER field, `@Field(kind = LISTENER, pathField = "path", methodField = "method", webSocket = false)`, and the draft check refuses the same path (and method; empty, `*` or `ANY` match any) that a node in an earlier namespace claims on that listener, naming the other namespace only.
- **WebSocket.** `webSocket().listen("/chat", handler)` accepts connections at `ws://<host>:8081/hooks/<namespace id>/chat`; WebSocket paths are unique per namespace and separate from HTTP paths, so HTTP In may use the same path. `connect(url, headers, handler)` connects out and returns at once; the engine does not reconnect (the trigger may, from `closed`). Closing a registration closes its connections: accepted ones with 1001 when the node leaves the running configuration (or its path), with 1013 ("this trigger is not accepting connections: try again later") when it is disabled, reset, restarted after a crash, or redeployed with a new config, since its path is held for the next instance (see "Triggers"). A disabled trigger ignores frames and closes connections it accepts at once. Messages are whole (up to 16 MB); fragments are joined by the engine. A trigger usually puts `connection.id()` in the message it emits, so a later node can answer on that connection with `host.webSockets()`.
- **`close(code, reason)`** (since 0.3): closes the connection with a WebSocket close code and a short reason the other end sees. `code` must be 1000 (normal), 1003 (cannot accept), 1007 (not consistent with its type), 1008 (policy), 1009 (message too big), 1011 (unexpected condition), 1013 (try again later) or 3000–4999 (application-defined), but not 4013 (`REFUSED_BY_SERVER`, this server's own); any other code throws `IllegalArgumentException` and closes nothing (1003, 1007, 1008, 1009 and 1011 since 0.22; a server before Node API 0.22 refuses them). `reason` is cut to 123 bytes in UTF-8 (the WebSocket limit), on whole characters; `null` means no reason. The reason goes to the other end as it is, so never put a secret, a node name or an internal message in it. A connection made with `connect` cannot send 1003, 1007, 1009 or 1013: there they go as 1000 with the reason (use a code of 3000–4999 if the other end must tell it apart). Closing an already closed connection does nothing. `close()` is `close(1000, null)`, and a close with a code releases the connection exactly as `close()` does. A plugin whose flow cannot take a message tells a sender to come back later with `close(1013, "…")`; WebSocket In does this when the flow has no room. A server older than 0.3 closes normally.
- **The engine counts refused emits:** the node's status counts **refused** messages: each time the engine refuses a trigger's emit because the flow is busy (`Overloaded`), it adds one (an emit to several nodes refused whole counts once). The count is visible in Monitor (`GET /status` and the monitor stream, `refused`), and the trigger needs to do nothing for it.
- **A reply to an HTTP request** is carried by the message: `http().listen` gives a `PendingReply`, and a trigger that waits for the flow attaches it with `message.withReplyHandle(reply)`. See `NodeHost.reply` below.
- **A trigger's crash** is any of: an exception from `start` (or from creating the node), `host.fail(cause)`, or an exception thrown from a callback the engine runs for it (an HTTP or WebSocket handler, a scheduled run; `TriggerDisabled` excepted). All three count the same way. The engine cannot see an exception on a thread the trigger made itself: catch it there and call `host.fail`, or handle it. A trigger by hand that throws is not a crash. After a crash the engine stops the listener (`stop` is called, also after a failed `start`; its registrations are closed) and **starts a new instance after 1 s, 30 s, then 5 minutes** for its first, second and third crash in a row; **the fourth makes it hard failed** (the engine's limit of crashes in a row, 3, is the number of restarts it gets). The count starts again from zero once the trigger emits a message, or once a restarted listener has run **10 minutes** without a crash. Each crash writes a `node-crashed` event saying what happened and when the next start is ("… (crash 2 in a row); it starts again in 30 s, at 2026-12-03T02:31:05Z"). The waits run on the engine's wait time: under `NodeHarness`, `h.advance` moves them. Processing nodes keep their own rule (three crashes in a row, restarted at once).
- **A trigger that must not be started again** (since 0.25) calls `host.hardFail(why)`: hard failed at once, with none of those restarts and no crash counted, for a fault that trying again makes worse (a refused sign-in that may lock the account). `why` says what happened and what to do; the alarm, the node's log and the event show it. A reset starts it again, or a deploy that changes it, or an update of its plugin, and so does a restart of the server, once: hard failed is not kept over a restart.

### Reply connector (since Node API 0.6)

A trigger that holds a caller owed one answer (HTTP In; later a TCP request) declares `@NodeType(replyConnector = true)`. The editor then draws a **reply connector** on the node, and any node of its flow may connect a message output to it. The engine adds the output `done`.

```java
// in the trigger's request handler:
Message m = host.newMessage(payload);
host.emitHeld("out", m, Duration.ofSeconds(30), new HeldCaller() {
    public Answered answer(Message reply) throws NodeError { /* write it; never wait on the caller */ }
    public Answered timedOut()  { /* answer the caller yourself: 504 in words */ }
    public Answered gone(String why) { /* the node removed, the server stopping: 503 in words */ }
});
```

- **The engine holds the caller**, by the request's trace, until a message reaching the reply connector descends from that request (through any nodes, a Join included: a message built from several keeps every trace below it), or until the deadline, or until the exchange cannot finish. It calls **exactly one** of the three methods, once. Each must return at once: hand the answer to the connection; a slow reader is the connection's matter, not the flow's. `answer` runs on the thread of the node that sent the reply.
- **No inbox:** a reply is written at once; nothing is queued, paused or refused for memory.
- **One caller per request** (a message from `newMessage`). A reply descending from none, or from two held requests (after a Join of two requests), leaves by the trigger's error output with the reply, naming the node that sent it. A reply the trigger cannot make into an answer (`answer` throws `NodeError`) ends the caller as `gone` and leaves the same way.
- **`HeldCaller.Answered(status, bytes)`** says what was written, for `done` and Monitor (`bytes` -1 if not counted); `Answered.earlier()` says the caller had been answered by other means (an HTTP Response node), so nothing was written.
- **A caller outlives a restart of its node** (a reset, a deploy that changes it): the engine keeps callers by node id. A deploy that removes the node, an unloaded plugin and a server stop end each caller with `gone`.
- **`TriggerHost.replyConnected()`** (0.17) says whether a node of the deployed flow connects to this node's reply connector now (read it per request; `false` for a node type with no reply connector; a server before 0.17 answers `true`, unknown). A call into a trigger whose reply goes nowhere can be refused at once, in words, instead of held until its deadline.
- **`Overloaded.fact()` and `.advice()`** (0.17): a working-memory refusal says what happened and what to do about it apart; `getMessage()` is the fact, then the advice. A node that passes the words on and does not want the advice (an error for a model, say) uses `fact()` and no longer cuts the message by its text. A server before 0.17 or a refusal with no advice: `fact()` is the whole message, `advice()` is empty.
- **`Overloaded.never()`** (0.21): `true` when the ask can never be given on this server (it is more than the server can ever give one node): do not retry or wait for room, treat it as too large. `false` is "not now": the node may wait or try again. A node that used to look for the words "more than this server can ever give" reads this instead. A server before 0.21, and every other refusal (an emit towards a closed inbox): `false`.
- **Namespace variables in every template and path** (0.18): the path root `vars` (`Path.VARIABLES`) reads the namespace variables of the namespace of the node handling a message, so `{{vars.baseUrl}}/api/{{payload.id}}` works in every field with `templates = true` and `vars.limit` in every PATH field, with no change to a node type (see `paths.md`). `Path` reads them through **`Message.namespaceVariables()`** (default `null`: a message the engine did not make has none) and tells **`Message.namespaceVariableMissing(name)`** (default nothing) when a named one is not set. Writing to `vars` throws `IllegalArgumentException` with `Path.READ_ONLY`. A plugin built on 0.17 gets this from the server's 0.18 without a rebuild; on a server before 0.18 `vars` is an unknown root, as before.
- **Secrets in every template and path** (0.19): the path root `secrets` (`Path.SECRETS`) reads the secret the node handling a message may use (its namespace's, else a server secret shared with it: the lookup of `NodeHost.secret`), so `x-api-key: {{secrets.anthropic}}` works in every field with `templates = true`, with no change to a node type (see `paths.md`). `Path` reads it through **`Message.secretValue(name)`** (default `null`); a missing secret throws **`SecretMissing`** (an `IllegalArgumentException`, the same words for every node type: let it become the message's error). Writing to it throws with `Path.SECRET_READ_ONLY`. To show what was rendered (words, log, the URL in an output or error), use **`Path.renderShown`**, **`renderUrlShown`** or **`renderUrlPathShown`**: each secret becomes `Path.shownSecret(name)` (`‹secret name›`) and its value is never read. **`@Field(intoMessage = true)`** marks a field whose result is written into the message (Template's text, Change's value), and **`@Field(intoContext = true)`** one whose result is kept in the node's context (Filter's value and key paths), so the draft check warns when it names a secret; a node type sets neither unless the field's value is really kept (in the message or the context), as a false warning teaches people to ignore it. Never render a template that came in a message. A plugin built on 0.18 or before gets the root from the server's 0.19 without a rebuild (its fields then get no into-the-message warning).
- **`DraftView.replyConnected()`** tells a node type's `validate` whether anything is connected to its reply connector (HTTP In warns when it waits and nothing is).
- **`@Field(newNodeValue = "…")`**: the value the editor gives a field on a new node, where it differs from `defaultValue`. The engine never uses it: a saved node without the field keeps `defaultValue`. So a new behaviour can be the default for new nodes only.

### Stream reply (since Node API 0.7)

A trigger whose callers can be answered by a stream (a proxy: the provider's answer, as it arrives) declares `@NodeType(streamReply = true)`, with or without `replyConnector`. The editor draws a **stream reply connector** on top of the node, the stream input `reply` (`HeldCaller.STREAM_REPLY`); a stream output of the flow may connect to it. The engine adds the output `done`.

- **Matched as a reply message is:** a stream reaching it is handed to the held caller its origin (the message it started from) descends from, and the engine calls **`HeldCaller.answer(Message origin, StreamIn body)`** on the stream's own thread. **Unlike `answer(Message)`, it blocks:** it writes the body to the caller as it reads it, at the caller's pace, which is the stream's pace back to its source, and returns what was written when the body has ended. Its default says the trigger does not answer with a stream.
- **One end per caller:** the caller is taken when the stream is matched, before any byte; from then on no reply message and no deadline answers it. The first to arrive, message or stream, answers; the other leaves by the trigger's error output in words.
- **Status and headers come from `origin`**, written with the first byte (or at the end, for an empty body), so that until then the caller can still be told otherwise: a read throwing **`StreamTimedOut`** means no byte came within the caller's wait time (HTTP In: 504); a read throwing `StreamFailed` before the first byte means the stream failed upstream (HTTP In: 502). After the first byte a failure can only cut the answer short. After the first byte the stream's idle time applies.
- **The caller going away** is an exception thrown from `answer(origin, body)`, in words: the stream is taken down and its source is told (an HTTP Request reading an upstream answer stops reading it).
- **No room for another stream:** the stream does not start, and the caller is told at once (`gone`, HTTP In: 503) with how many such answers the server holds.
- **Writing an HTTP answer as it comes:** a trigger listening for HTTP answers its `PendingReply` with **`open(status, headers, length)`**, which sends the status and headers and returns a **`ReplyBody`**: an `OutputStream` whose `flush()` pushes what was written onto the wire at once (server-sent events reach the client event by event), `close()` ends the answer cleanly and `abort()` cuts it short. `length` -1 sends the body in chunks. A write after the caller left throws an `IOException`.

### Streams started by a trigger (since Node API 0.7)

A trigger may declare `streamOutputs` (never stream inputs besides a stream reply) and open a stream with a message it emits: **`emit(output, message, Outputs.Opening stream)`**, or **`emitHeld(output, request, deadline, caller, stream)`** for a held caller. The stream starts from the message as emitted (its origin), so whatever it reaches descends from that request. **All or nothing:** the stream's room is taken before the message is admitted; with no room for it, `ConnectionsFull` is thrown and nothing is emitted (HTTP Stream In answers 503); with the message refused (`Overloaded`), the stream does not start and its room is given back. The stream's writer runs once the message is on its way.

**What a body will need, said before it is read (0.11):** `HttpSource.listen(method, path, handler, need)` takes a **`BodyNeed`**, `(contentType, length) -> bytes`: what the handler will reserve of working memory for a body of that type and declared length (HTTP In: `MemoryEstimate.jsonText(length)` for a JSON body of 64 KiB or more, else 0). The listener asks it before reading the body, so it must be cheap. A large body (256 KiB or more at present) whose memory could not be given yet is turned away unread with 503 and `Retry-After`, one such body at a time on the listener let through to wait its turn, so a large body that cannot be served does not take the listener's room for bodies in flight from the small ones. A body without a `Content-Length` (chunked) is read as before; the handler then asks for its memory without waiting.

**A request's body as a stream:** listen with **`HttpSource.listenStreamingBody(method, path, handler)`** and a **`StreamingHttpHandler`**: the listener does not read the body first, and the handler gets it as an `InputStream` beside the request (whose `body()` is then empty), to read as it arrives at the sender's pace, for instance as the writer of the stream it emits. It can be read until the request is answered, so answer after the stream has read it (or answer by a stream reply). A size limit is the node's to count as it reads.

### Trigger by hand

A trigger type that can be **triggered by hand** (from the UI's button or `POST /nodes/{nodeId}/trigger`) implements `Triggerable` next to `TriggerNode`; one that does not is refused ("This trigger cannot be triggered by hand"). The catalogue shows it as `triggerable`.

```java
public interface Triggerable<C extends Record> {
    // One run now. The default emits the payload (an empty object if null) on the first output, as Manual does.
    default void trigger(TriggerHost<C> host, JsonNode payload) throws Exception;
}
public class AlreadyBeingTriggered extends NodeError {}   // "It is already being triggered": the caller gets 409
```

- **Called on its own virtual thread; may take time; may emit nothing, one or many messages.** It is called on the node's current listener (the instance whose `start` has returned), with the same host, so it can share the listener's state and locks. The caller waits for it to return.
- **Every message emitted through `host.emit` from that call** (on that thread) gets the request's tags (added to its own) and priority, and is marked as triggered by hand (`triggeredByHand` on the message in the Server API, for its whole trace). The caller is told each one, in emit order. A message emitted on another thread, such as a scheduled run going on at the same time, is not marked.
- **Once at a time per node:** the engine refuses a second trigger by hand of the same node while one runs (409 "It is already being triggered"). A type that keeps the default `trigger` (Manual) is not held to this: it only emits, and several may overlap as before.
- **Bounded by the node's time limit per message** (engine setting, default 10 minutes): past it the call's thread is interrupted and the caller gets 504 `timed-out`. The node takes no other trigger by hand until that thread has really ended.
- **Ended with its listener:** a reset, a crash or a deploy that stops the listener interrupts the call and waits up to 2 s for it to end before the next listener starts, so a trigger by hand never runs alongside the next listener's polls. One that ignores the interrupt is abandoned (an `abandoned-thread` event) and no longer holds up the next trigger by hand. Either way, `emit` from a listener the engine has stopped throws `TriggerDisabled`: nothing it emits goes on. The caller gets 409. Let `InterruptedException` (and `WaitCancelled`) propagate: a poll interrupted part-way must leave its saved place as a failed poll would.
- **A trigger by hand does the same bookkeeping as a scheduled run:** a poller that fails leaves its saved place exactly as a failed scheduled poll would. Run the same code path, under the same lock, as a scheduled tick; if a poll is already running, throw `AlreadyBeingTriggered`.
- **Not counted as a crash when it throws:** the error is reported to the caller and logged in the node log. A `NodeError` is an expected refusal or failure: its words reach the caller (400 `invalid`), such as "This trigger takes no payload" from a type that takes none (Schedule and the pollers refuse any payload but null). `AlreadyBeingTriggered` is 409. Anything else is 500 `trigger-failed`. What it emitted before it threw has gone on.
- **A disabled or hard failed trigger** is refused before `trigger` is called.

## The host

```java
public interface NodeHost<C extends Record> {
    C config();
    NodeInfo node();                        // id, name, type, flow, namespace
    Instant now();                          // the engine's clock, the same one that stamps arrivedAt
    Logger log();                           // lines are labelled by the engine
    void alarm(String text);                // raise this node's alarm, or replace its text; see "Alarms"
    void clearAlarm();                      // end it; nothing if none is raised
    Context context(Context.Level level);   // NODE, FLOW, NAMESPACE, SERVER
    String variable(String name);           // namespace variable as text (others as JSON), or null; templates use {{vars.name}}
    String secret(String name);             // namespace secret, then a shared server secret, or null
    List<OutputInfo> outputs();             // read-only view, for Load Balancer style nodes
    void reply(Message message, HttpReply reply) throws NodeError;   // answer the HTTP request this message came from
    WebSocketSender webSockets();           // send to WebSocket connections of this namespace
    <S extends Record> S service(String name, Class<S> type) throws NodeError;   // see Services
    String accessToken(String serviceName) throws NodeError;
    String renewAccessToken(String serviceName) throws NodeError;   // since 0.9: after a 401; see Services
    NodeConnections connections();          // since 0.3: open(ConnectionNeed) -> ConnectionLease; see "Connections a node keeps"
    NodeControl control();                  // only if @NodeType(actsOnNodes = true)
    JsonNodeFactory json();
    Message awaitNext(Duration limit);      // inside onMessage only; see "Waiting inside the handler"
    List<WaitingMessage> inbox();           // inside onMessage only; see "Looking at the inbox"
    Message take(String messageId);
    List<Message> take(Collection<String> messageIds);
    Message awaitNext();
    void sleep(Duration time);
    boolean simulating();                   // since 0.5: being simulated; do less, never more (below)
    OwnSecrets ownSecrets();                // since 0.5: what this node made and keeps secret ("Own secrets")
    OwnSecrets ownSecrets(String service);  // since 0.5: what the nodes using a service made for it
}

public final class WaitCancelled extends Error {}   // the engine ended a wait; let it propagate

public record NodeInfo(String id, String name, String typeId, String flowId, String flowName,
                       String namespaceId, String namespaceName) {}
public record NoConfig() {}                 // the config of a node type with no settings

public interface Context {
    enum Level { NODE, FLOW, NAMESPACE, SERVER }
    JsonNode get(String key);
    void set(String key, JsonNode value);
    void delete(String key);
    JsonNode update(String key, UnaryOperator<JsonNode> change);   // atomic; the function may run more than once
    Set<String> keys();
}
// set and update throw ContextFull (unchecked, since 0.3) when the value would take context past its share of the
// server's memory: nothing changed, the value before stays; its words name the level, owner, key, size and what
// context holds. Usually a node does nothing with it: uncaught, the message goes to the node's error output like any
// failure. A delete, or a value no larger than the one it replaces, never throws it.
public final class ContextFull extends RuntimeException {}
```

**What the engine does with the Node API's refusals** (since 0.3). The server's own refusals for now (`ContextFull`, `Overloaded`) are never a crash anywhere. A `NodeError` (and its kinds) says the message or the configuration is wrong. In a processing node's handler either one sends the message to the error output in its words. In a trigger's run (a scheduled tick, an HTTP or WebSocket handler) either one is logged and raises the trigger's alarm, and the trigger goes on: a `NodeError` there is no longer a crash; a trigger whose listener must start again calls `host.fail(e)`, which is a crash whatever `e` is. At `start()` the server's refusals are tried again without counting towards hard failed, within 1 s, then 2, 4, 8 … up to 60 s (a little earlier at random, so nodes refused together spread out), and back to 1 s after a start that is not refused: a `start()` that does work before its refused write (connecting to a broker) is not repeated every second; a `NodeError` there counts as a crash, as before. **A trigger whose saved place is refused** (context full) should not move on: keep the place where it was, remember in memory what was sent since, skip that on the next read, and save again next run. Then nothing is sent twice while it runs; across a restart while context is still full it is at least once. A trigger that lets `ContextFull` reach the engine gets an alarm saying a later run may send again what this one sent.

```java

public record OutputInfo(String name, boolean wired, List<TargetInfo> targets) {}
public record TargetInfo(String nodeId, NodeStatus status, Integer inboxDepth,   // inboxDepth null = no inbox
                         boolean accepting) {}                               // false if disabled or hard failed
public enum NodeStatus { ENABLED, PAUSED, DISABLED, SOFT_FAILED, HARD_FAILED }

public interface WebSocketSender {           // any node; connections of its own namespace only
    boolean send(String connectionId, String text);   // false if the frame was not taken
    boolean send(String connectionId, byte[] data);
    SendResult trySend(String connectionId, String text);   // since 0.25: the same, saying why it was not taken
    SendResult trySend(String connectionId, byte[] data);
    int sendToAll(String path, String text);          // a listen path, or a URL connected to; returns how many took it
    int sendToAll(String path, byte[] data);
    Broadcast broadcast(String path, String text);    // the same, saying how many took it and how many were dropped
    Broadcast broadcast(String path, byte[] data);
    record Broadcast(int queued, int dropped) {}   // dropped: every one that did not take it; the node's log says why
}
public enum SendResult { QUEUED, NOT_OPEN, NO_ROOM }   // since 0.25; NO_ROOM: still open, but the server has no memory for the frame now
// WebSocketConnection has trySend(String) and trySend(byte[]) too. A text with half a character (a lone surrogate) is
// refused by every send, trySend, sendToAll and broadcast with an unchecked exception, before anything is queued: in a
// handler it is the message's error, not a crash.
// A send never waits for a client to read: on the server's own connections (listen) and on those made out (connect)
// alike, each frame is queued for the connection and goes out in order; a client or remote server that falls more
// than one largest message behind is closed (1013), counts as dropped, and the node's log says so.

public interface NodeControl {
    void perform(String targetNodeId, String action) throws NodeError;   // pause, resume, disable, enable, reset, or a declared control action
}

public interface Logger { void debug(String m); void info(String m); void warn(String m); void error(String m, Throwable t);
                          default void error(String m) { error(m, null); } }
```

**`now()`** is the engine's clock, the same one that stamps `arrivedAt` (on `Message` and `WaitingMessage`). Use it for every comparison with message times and for every deadline, never `Instant.now()` or `System.currentTimeMillis()`: the two clocks differ in a test harness, and a node that mixes them sees deadlines long past or far ahead. Triggers have it too (`TriggerHost` extends `NodeHost`).

**`timeZone()`** is the server's time zone: the setting `modcron.time-zone` (UTC unless the operator set it), the same one a Schedule's cron runs in when it names none and the Server API's `GET /server` shows as `timeZone`. A node that reads a local time with no zone of its own reads it in this zone, and says which zone it used; it never uses the JVM's default zone (`ZoneId.systemDefault()`), which nothing sets from the setting. A default method answering UTC, so a hand-written test host need not have it; the simulator and the engine's host answer from the engine's scheduler; `NodeHarness.Builder.timeZone(zone)` sets it in a test.

**`simulating()`** (since Node API 0.5) says whether the node is being simulated: run on one message to show what it would do, with nothing delivered onward (the UI's preview, `POST /simulate`, `NodeTester`). A node may use it to do **less** (one try, no waiting, a preview of what it would send); it must never use it to do something a real run wouldn't, or the preview stops being a preview. False on a running node; `NodeHarness.Builder.simulating(true)` sets it in a test, the node otherwise running as usual. A default method answering false, so a hand-written test host need not have it.

**A replaced instance.** Once the engine has moved on from an instance (a trigger's listener after a reset, a crash or a deploy; a trigger by hand it abandoned; a processing node's worker abandoned after it ignored a reset, a time limit or a stop), that instance's host still answers reads (context `get` and `keys`, config, variables, secrets, services), but refuses changes: context `set`, `update` and `delete` at every level, `alarm` and `clearAlarm`, `schedule().every`/`cron`, and `emit`. A trigger's host throws `TriggerDisabled`; a processing node's throws `WaitCancelled` (let it propagate). What an abandoned processing worker returns is dropped: its messages already went on when the engine moved on. The instance's own `stop` is exempt: what `stop` saves (its place in context, say) still counts. So a poll that races a reset is **at least once across the reset**: it may emit an item and then be refused saving its place, and the new listener sends that item again. The alternative, a stale poll overwriting the new listener's place, is worse.

### Alarms

An **alarm** is a node saying it is in trouble but still trying: a trigger that cannot reach its service, a node whose printer is offline. It is shown to the operator (`GET /alarms`, the monitor stream, the event log) until it ends.

```java
host.alarm("Has not reached Microsoft Graph since 01:02; still retrying.");   // when the trouble starts, or to update the words
host.clearAlarm();                                                            // when it is over
```

- **At most one per node.** `alarm` raises it, or replaces the text of the one raised (keeping since when it is raised). `clearAlarm` ends it; with none raised it does nothing. Both work anywhere in the node: `start`, handlers, `stop`, and a trigger's own threads.
- **The text** is plain words for the operator: what is wrong, since when, and that the node is still trying. Up to 200 characters (longer is cut short, ending in `…`); line breaks and other control characters become spaces. Null or blank throws `IllegalArgumentException`. Known secret values are blanked (`*****`), as in log lines (a safety net only). No secrets, tokens, payload contents or personal data: the text is shown to operators and written to the event log. Only Operate and Configure keys see it; a Monitor key sees that the node has an alarm and since when, not the text.
- **Not a failure.** The node's status, counts and worker are untouched; it keeps running. A node that cannot go on should throw (a crash) or send an error instead.
- **The engine ends it when the node stops**, for any reason: a deploy that removes or restarts it, a reset, disable (of the node or its flow), a crash (the instance is replaced), a trigger's listener dying, shutdown. A node does not need to clear it in `stop`. While the node is disabled, hard failed or stopping, `alarm` is ignored. From an instance the engine has stopped or replaced, `alarm` and `clearAlarm` are refused (see "A replaced instance" under "The host").
- **Events:** raising writes `node-alarm` (with the node, its flow and namespace, and the text) and ending writes `node-alarm-ended` (how long it lasted and what ended it); replacing the text writes none. Raise it when the state changes, not on every retry: a node that raises more than 10 alarms in a minute has the rest left out of the event log (never out of `GET /alarms`) until the minute is over, and a node log line says so.
- **Simulate** raises nothing: it writes a log line saying what it would have done ("Simulated: would raise the alarm: …").
- **Tests:** `NodeHarness` shows the alarm now (`h.alarm()`, `h.awaitAlarm()`) and its history (`h.alarmHistory()`); see "Testing a node type".

## Services

A **service** is a named, typed set of settings and credentials that nodes share: an MQTT broker, an LLM endpoint, a signed-in Microsoft 365 account. It belongs to the server or a namespace. Plugins define **service types** next to their node types.

```java
@ServiceType(id = "mqtt-broker", name = "MQTT broker", description = "...", icon = "router")
public record MqttBroker(@Field(required = true) String url,
                         @Field String username,
                         @Field(kind = FieldKind.SECRET) String password) {}

@ServiceType(id = "microsoft-365", name = "Microsoft 365", icon = "brand-windows")
@OAuth(authorizationUrl = "https://login.microsoftonline.com/{{tenant}}/oauth2/v2.0/authorize",
       tokenUrl = "https://login.microsoftonline.com/{{tenant}}/oauth2/v2.0/token",
       scopes = {"offline_access", "Mail.Read"},
       clientIdField = "clientId", clientSecretField = "clientSecret", pkce = true)
public record Microsoft365(@Field(defaultValue = "\"common\"") String tenant, @Field(required = true) String clientId,
                           @Field(kind = FieldKind.SECRET) String clientSecret) {}

// in a node's config: the service's name
@Field(label = "Broker", kind = FieldKind.SERVICE, serviceType = "mqtt-broker", required = true) String broker

// in the node
MqttBroker b = host.service(host.config().broker(), MqttBroker.class);   // secret fields filled in
String token = host.accessToken(host.config().account());                // OAuth types only
```

- **A service type is a public record** annotated `@ServiceType`; its components carry `@Field` like a node config. Fields of kind SECRET are the secret parts: they are kept in the secrets store, never in the configuration, never returned by the Server API and never exported. The annotation processor indexes service types in the same file as node types.
- **`@OAuth`** declares an OAuth 2 sign-in (authorisation code flow, PKCE by default). Both URLs may refer to the service's other fields as `{{field}}` (URL-encoded; the token URL is resolved for refreshes too). `scopesField` names a field (a list of text, or space-separated text, with the default scopes as its default) whose value replaces `scopes` when set, so the owner can trim or extend the consent per service. The catalogue's `OAuthInfo` offers `scopesFor(settings)` and `resolve(url, settings)` for the server. `clientIdField` and `clientSecretField` name the fields holding the owner's app registration (`clientSecretField = ""` for a public client). The server runs the sign-in, keeps the tokens and refreshes them.
- **A provider that is not known in advance** (since Node API 0.26): `@OAuth(discoverFromField = "url")` instead of the two URLs. The field holds the address of the service itself; when someone signs in, the server asks that address where to sign in (RFC 9728, RFC 8414). No code of the plugin runs for it. Leave `scopes` empty: the person signing in chooses from the scopes the service offers, and the field that `scopesField` names holds those chosen beforehand. The client id may be left empty: the server then registers itself at the provider, if the provider allows it. The server does not follow every address it is told: a private one only for a service that is itself at a private address (or if the server's settings allow it), a link-local one not at all. A type has either both URLs, or `discoverFromField` and no `scopes`: a server does not load any other.
- **Signing in per service** (since Node API 0.26): `@OAuth(..., signInField = "authentication", signInValue = "sign-in")` for a type whose services may also work without signing in, with a key for example. A service signs in only while that field has that value; any other is treated as one of a type without `@OAuth`. A service saved before the field existed has the field's default value, so make the default the way that worked before. Give both or neither; a server does not load a type that gives one, or that names a field it does not have.
- **Names.** A node's SERVICE field holds a service's name. The engine looks in the node's namespace first, then the server's services that are shared with namespaces: a namespace service wins over a server service of the same name, and a server service that is not shared is as if it did not exist.
- **`host.service(name, Type.class)`** returns the settings with secret fields filled in (null if not set). Equal settings give equal records, so a plugin can share one connection per distinct setting. It and `accessToken` work anywhere in the node: `start()`, handlers, and a trigger's own threads. `NodeError` if there is no such service or it is of another type.
- **`host.accessToken(name)`** returns a current access token; the server refreshes it when needed. A node never sees the refresh token. It throws:
  - **`NeedsSigningIn`** (a `NodeError`, with `service()`) when the service exists but has no valid sign-in: never signed in, signed out, its refresh refused by the provider, or expired with nothing to refresh it. It does not heal by itself: someone has to sign the service in. **Test for it with `instanceof`, never by its words.**
  - a plain `NodeError` for anything else: no such service, a type without `@OAuth`, or a refresh that could not reach the provider (it may heal by itself: the words say "Service 'x' could not give a token now: …", with since when the refresh has failed and when it is tried next).
- **`host.renewAccessToken(name)`** (since 0.9) is for when the provider refused the token it was given (an HTTP 401): the server refreshes once with the stored refresh token and returns the new token. Nodes asking at the same moment share that one renewal; within about a minute of the service's last renewal the current token is returned instead (the server's log says so once). Ask once per refused call, never in a loop, and not after a 403 (a permission a new token does not change). Given the same token, refused again, wait about a minute before asking again. It throws as `accessToken` does: `NeedsSigningIn` when the token cannot be renewed (no refresh token, or the provider refused it), a plain `NodeError` when the provider could not be reached. On a server before 0.9 it is `accessToken(name)`. Simulate gives the current token and never renews.
- **`host.service(name, Type.class)` of a type with `@OAuth`** throws `NeedsSigningIn` too when the service is not signed in (it has no tokens at all); a signed-in service whose refresh is failing still returns its settings.
- **Secret values and tokens are blanked in log lines**, as secrets are (a safety net only).
- **Configuration.** A service's ordinary settings are configuration: in the draft, deployed, versioned, in bundles. A deploy that changes a service (or which service a name finds) restarts the nodes that use it.
- **Draft check.** Errors: a service whose type is not installed, or whose required settings are missing or do not bind; a node's SERVICE field naming no service ("No service named 'X'. Choose another service of type <type name>, or add one in Settings › Services."), empty when required ("Choose a service of type <type name>, or add one in Settings › Services."), or naming one of another type. For a field the engine has flagged this way a node type's own `validate` error is left out (one line per field), so a node need not say it again. Warnings: a required secret field not set; an OAuth service a node uses that is not signed in (said once per service in each namespace, with how many of its nodes use it).
- **Simulate** reads services and tokens like a running node.

## Scripts

`host.scripts()` (since Node API 0.6) runs a script the server's operator put in a named folder (`modcron.scripts.folders.<name>.path`), never a command line:

```java
ScriptResult r = host.scripts().run(
    ScriptRun.of("backups", "nightly.sh")       // the folder's name, the script's name within it
        .args(List.of("--db", "orders"))        // an argument vector: never through a shell
        .stdin(bytes)                            // optional
        .env(Map.of("TOKEN", host.secret("t"))) // only what the node passes
        .timeLimit(Duration.ofSeconds(60))
        .outputMax(64 * 1024));
// r.exitCode() (-1 when stopped), r.text() / r.errorText(), r.stdout() / r.stderr(), r.truncated(), r.timedOut(), r.took()
host.scripts().list("backups")                   // the scripts' names, for a field's choices
```

- **As Modcron's own user:** a script can do whatever that user can. The operator makes each folder and its scripts read-only for that user (in Docker, mounted `:ro`), so no flow can change what flows run; a folder or script it can write is refused in words, at start and before each run, unless `modcron.scripts.allow-writable-folders` is on (a machine of the operator's own, scripts edited in place: a warning at start says what it costs). A folder is never the data directory, a file area, or inside or above either. Folders, how many run at once and the output cap are set where the server starts, never through the Server API.
- **A name** is resolved inside its folder: a link or `..` leading out is refused, and so is a file that is not executable for the server's user. A folder a node's namespace may not use answers as a missing one.
- **The run:** the script gets its arguments as they are (no shell), a clean environment (`PATH=/usr/local/bin:/usr/bin:/bin`, `LANG=C.UTF-8`, `HOME`, and what the node passes; nothing of the server's own) and its folder as working directory. At its time limit, or when the node stops or resets or the server shuts down, the script and its children are stopped (forcibly after 2 s). A node with several scripts running stops them together, in one grace. A process a script leaves running after it ends (`sleep 300 &`, a daemon) is not followed: it keeps running as Modcron's user; the run returns when the script ends, with what it wrote by then, and says `truncated` when such a process still held the output open.
- **Output** is read into the node's working memory up to the cap (`modcron.scripts.output`, 1 MiB a stream; a node may ask for less); the rest is read and dropped, `truncated` is set, and the script is not stopped for it.
- **A few at once** on the server (`modcron.scripts.at-once`, the processors up to 4): one more waits within its time limit, then is refused with `Overloaded` in words. The node log gets one line per run (the script, how it ended, how long, how much output), never its arguments, environment or output.
- **A configuration form** fills a Folder or Script field live through `FormView.scripts()` (`folders()`, `list(folder)`; names only, nothing runs) in the node type's `options()`, with `@Field(optionsFrom = …)`.
- **The draft check** sees the folder names the node's namespace may use through `DraftView.scriptFolders()` (empty when none), so a node can say "this server has no script folders" or "no folder 'x' here" before a deploy.
- **When simulated**, no script runs: `run` throws `NotWhenSimulating` naming the script; `list` works. On a server with no script folders, every call says so in words. In a node's own tests, `NodeHarness.Builder.scriptFolder(name, folder)` (and `scriptFoldersWritable(true)`, `scriptsAtOnce(n)`) gives one, with the same rules.

## Files

`host.files()` gives the server's **file areas** this node's namespace may use: folders an operator names with the server settings `modcron.files.areas.<name>.path` (and `.namespaces`, default all). Every namespace an area is open to can read and write everything in it. A server run from the jar has none (`files()` then refuses every file in words); the image has `files` = `/data/files`, and `run.sh` gives its server one in the data directory.

- **Any path (since 0.3).** Where the operator turns on the server setting `modcron.files.allow-any-path` (off by default), `files().file(value)` also takes a whole path from the root, such as `/mnt/x/a.csv`, anywhere the server's process can reach, for every namespace; the `FileRef` it gives has an empty `area()`, the whole path in `path()`, and `text()` is the path itself (`files().file("", path)` gives the same). The server's own data directory is refused ("this path is inside Modcron's own data"), apart from the file areas inside it, and so is the server's own process as files (on Linux `/proc/self` and `/proc/<its pid>`: its environment, memory and open files), with symbolic links resolved first; a path climbing above the root is refused as written. `area:path` keeps working; a relative path without an area is still refused in words. The draft check takes a whole path on such a server and refuses one inside the data directory; simulate still changes no files; a trigger may watch a folder named by its whole path. With the setting off, a whole path is refused exactly as below. A node that builds a file's name itself should use `text()`, not `area() + ":" + path()`.
- A file is named by its area and a path inside it, `area:path` (field kind `FILE`, read with `files().file(value)`), never an absolute path (unless the server allows any path, above). An absolute path, or a `..` leading out, is refused as written; at every use the path is checked again against the area's real folder with symbolic links resolved, and one pointing out of the area is refused. The draft check refuses a `FILE` field naming an area the server does not have, one not open to the node's namespace, or a path leading out. A value that is wholly one placeholder, such as `{{payload.file}}`, passes the draft check: the message chooses the file, and when it comes the filled-in text goes through `files().file(value)` like any other, so an area the namespace may not use, an unknown area, `..` and an absolute path are refused then, in words (a node may also limit the areas it takes).
- `FileRef`: `exists()`, `isDirectory()`, `size()`, `modified()`, `read()` (a stream), `write(WriteMode, body)` (the body writes to a stream; see below), `list(after, max)` (a page of names in order, at most 1,000; `next` says where the next page starts), `delete()`, `moveTo(other)`, and since 0.8 `copyTo(other)` (whole or not at all; the target must not exist; a folder is not copied), `moveTo(other, IfExists)` and `copyTo(other, IfExists)` (`FAIL` as the one-argument calls; `REPLACE` replaces the target in one step, the old one whole until the new one is in place, never a folder) and `sameFile(other)` (the same real file: links, hard links, overlapping areas, a disk that ignores case; for a file not there yet, the same name in the same real folder). One writer of a file at a time: while a stream writes a file, another stream's write, a message's write, a delete, a move, or a copy to it is refused in words naming the writer, and so is a copy from a file being appended to; messages appending to one file take turns, each whole. A move or copy onto the same file under another name is refused with a `NodeError` in words, and nothing changes. Content is streams only: a node that needs it in memory reads with a bound of its own and says the bound.
- `write(mode, out -> …)`: the engine gives the body a stream and puts the file in place **only if the body returns normally** (closing a stream is not saying a write is complete; try-with-resources closes on an exception too). `WriteMode.REPLACE` writes a new file beside the name and moves it into place once the body has returned: a reader never sees half of it, a failed write (the body throws, the disk fills, the free-space floor is reached part-way) leaves the old file as it was and nothing beside it, and a symbolic link at the name is replaced, never written through. `CREATE_NEW` is the same for a new name, refused if the file exists; a failed one leaves no file. `APPEND` writes in place and cannot be undone: a failed append may leave a partial last part (say so in a node's help). A write is refused in words when the area's disk is below the free-space floor the server keeps (the larger of 512 MiB and 5% of that disk).
- `delete()` removes a symbolic link, not what it points to. Between the check and the use, a symbolic link could be swapped by someone who can already write into the area; that is not closed.
- An area may not be the data directory, a folder holding it, or a folder inside it other than its `files` folder: the start refuses it in one line. A whole-file write a node never closed leaves a hidden file beside the name; it is swept when the folder is next listed, once a day old. A node the engine has replaced (reset, crash, stop) can no longer write, delete or move files.
- A name such as `a:b.csv` is a plain name; `C:/…` is refused as an absolute path.
- The free-space floor is checked at each write; the `disk` alarm still watches only the data directory's disk (a watch of other areas' disks is not built yet).
- Every failure is a `NodeError` in words.
- **Simulate** reads files in the areas open to its namespace and changes none: `write`, `delete`, `moveTo` and `copyTo` throw **`NotWhenSimulating`** (a `NodeError`), so a node can say what it would have done instead (File Write shows the file it would write). Test for it with `instanceof`, never by its words; uncaught, the simulated message goes to the error output in its words.

### Watching a folder

A trigger watches a folder in its areas with `host.fileWatch().watch(folder, options, change -> …)`; plugins never run watchers of their own. Each change is a `FileChange(file, kind, at)`: `CREATED` and `CHANGED` once the file's size and time have not moved for `options.settle()` (default 2 s, so a big copy or an upload is not reported half-written), `DELETED` at once. What is in the folder when the watch starts is not reported. `WatchOptions(recursive, settle, pollEvery)`; `WatchOptions.DEFAULTS` is not recursive, 2 s, 10 s.

- The engine keeps one system watch per disk for all nodes. Where the system cannot tell of changes (its limit of watches reached, a network file system such as NFS or SMB, where changes made on another machine are not told) the folder is looked at every `pollEvery` instead, and the node's log says so once.
- A folder holds at most 100,000 files the watch sees; symbolic links are not followed, and a whole-file write under way is not reported until it is in place.
- Each change is delivered through the trigger like a schedule's tick, one after the other, never merged; a watch ends when the trigger stops or its registration is closed.
- Files that arrive or change while the trigger is stopped (disabled, redeployed) or the server is down are not reported: a watch reports what happens while it runs.
- While a file settles, only the files settling are looked at again each settle time, not the whole folder; a folder past 100,000 files is said once in the node's log.

## A plugin's own data

`host.pluginData()` (on `NodeHost` and `TriggerHost`) gives a plugin a folder of its own for data it keeps between messages and restarts: a SQLite database, a cache, an index. It is a `java.nio.file.Path`, since such libraries open files by path; what goes inside is the plugin's choice.

- One folder per plugin and namespace, made on the first call: every node of the plugin in a namespace shares it, and no other plugin or namespace sees it. A plugin is known by the `Modcron-Plugin-Id` in its jar's manifest, so a newer version of it finds the same folder; a jar without one is known by its file name.
- It stays when a node or a flow is removed, and when the plugin is removed (installing it again finds it; the server can delete it on purpose). It is deleted with its namespace, at the deploy that removes the namespace, and moves with it when the namespace's id changes. It is never part of an export, and an import brings none.
- The server does not meter what a plugin writes there: keep it bounded. The server reports each folder's size and names plugin data when its disk is nearly full.
- In a test run (simulate) it throws `NotWhenSimulating`: a test run changes nothing, and a folder cannot be handed out read-only. A node that can tell what it would have done catches it.
- On a server that keeps no plugin data it throws a `NodeError` in words. In a node's own tests, `NodeHarness.Builder.pluginData(folder)` gives one.

`host.serverPluginData()` (since 0.24, on `NodeHost`, so also on `TriggerHost` and `StreamHost`) gives the plugin's one folder for the whole server, for data that belongs to something outside any one namespace, such as a connection to a broker that nodes of several namespaces share. Anything else belongs in `pluginData()`.

`host.pluginDataMark()` (since 0.25) is for files that must match something outside the server, such as a broker's session: a text that stays the same as long as every run on this data directory, of the server and of this plugin, was one that keeps it. Keep the mark you last saw beside the files and compare it once each time your plugin is loaded. **Changed, or none kept, means "cannot be told", never proof** that something else ran: it changes after a server or a version of your plugin from before 0.25 ran, and can change after a start that was cut short. It misses a whole data directory put back from a backup; at an update without a restart, what a node of the older plugin version writes that did not end within the stop wait; and Modcron 0.1.0 and 0.2.0. Null in a test run. Only for a plugin built for 0.25 or later: with one built for an older Node API that looks the call up at run time, the mark is never kept.

- One folder per plugin, made on the first call, shared by the plugin's nodes in every namespace. A server's service of the plugin gets the same folder from its own `pluginData()`.
- Nodes of every namespace reach it, and only the plugin can keep their data apart: never let a node's config choose which file it reads or writes there, and keep no data there that belongs to one namespace.
- It stays when a namespace is deleted or its id changes, and when the plugin is removed. It is never part of an export, and the server does not limit its size: keep it bounded.
- The API gives it to a plugin's nodes only; a core node, such as a Native Function, is refused with a `NodeError`. It is no protection against other code that runs with the server's rights.
- In a test run it throws `NotWhenSimulating`. In a node's own tests, `NodeHarness.Builder.serverPluginData(folder)` gives the node one; without it the call throws a `NodeError`.

## Own secrets

A node sometimes makes a secret itself: a private key it generates, a token a device hands it once. `host.ownSecrets()` keeps such a value for the node, and `host.ownSecrets(serviceName)` for a service (since Node API 0.5), in the server's encrypted secrets store beside the operator's secrets, rather than in a file:

```java
public interface OwnSecrets {
    Optional<String> get(String name);
    void put(String name, String value) throws NodeError;   // returns once it is on disk
    boolean delete(String name) throws NodeError;
    List<String> names();
}
```

- **Whose.** `ownSecrets()` is the node's alone (a clone has its own, as it has its own context). `ownSecrets(service)` is the service's, shared by the nodes that use it: the service is found as `host.service()` finds it, and must be of a type from the node's own plugin, so one plugin never reads another's. Something every node of a service needs (the SSH service's generated key) belongs there.
- **A server service's** (one shared with the namespaces) is read by every node that may use the service, and written only inside a control action that an operator called with a whole-server key; anywhere else `put` and `delete` throw a `NodeError` saying so ("call the action with one, or set the service's secret by hand instead"). So one namespace's flow cannot replace what the others rely on.
- **Values are text**: a PEM key is; encode bytes yourself (Base64). Names are 1 to 64 lowercase letters, digits, `.`, `_` and `-`, starting with a letter or digit. A space keeps at most 16 names, each value at most 16 KiB and all of them at most 64 KiB, and takes at most 30 writes a minute; the server keeps at most 4 MiB of them. Past a limit `put` throws a `NodeError` in words. Writing the value that is there already writes nothing.
- **Never shown.** Values are never returned by the Server API, never exported, and blanked in log lines like any secret. The secrets page lists them by name and owner ("kept by SSH service 'build-box'"), and the operator may delete one: always be ready to find a name missing and say what to do, such as an alarm "No key yet: generate one".
- **They go with their owner**: at the deploy (or rollback, or discard) after which the node or service is neither running nor in the draft, or is of another type. The check and the deploy's answer say so beforehand. A rollback brings back the node or service, not these. A moved service, a flow moved to another namespace and a namespace whose id changes take theirs along. A bundle never carries them, nor does duplicating a namespace or service.
- **A test run** (simulate) reads them (the running node's, when simulating a deployed node; none for a node type not deployed) and changes none: `put` and `delete` throw `NotWhenSimulating`.
- On a server that keeps none they throw a `NodeError` in words. In a node's own tests, `NodeHarness.Builder.ownSecret(name, value)` and `ownSecret(service, name, value)` set them beforehand, `harness.ownSecrets()` and `ownSecrets(service)` show what the node kept, and `harness.action(name)` runs a control action as a whole-server key would; the harness keeps the same rules and limits.

## HTTP for nodes

A node that calls HTTP services builds its client from `host.httpClient()` (since Node API 0.4; on `NodeHost` and `TriggerHost`): a fresh JDK `HttpClient.Builder` on every call, already set with the server's outbound proxy, its Basic sign-in, the certificate authorities the server trusts, and a 10 s connect timeout.

```java
HttpClient http = host.httpClient().followRedirects(HttpClient.Redirect.NORMAL).build();
HttpResponse<String> r = http.send(HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(30)).GET().build(),
    HttpResponse.BodyHandlers.ofString());
```

- **Set the rest yourself** (redirects, executor, a time limit per request), build it, and shut it down when the node stops, as with any client.
- **The proxy's sign-in goes to the proxy only** (a `Proxy-Authorization` header the JDK sends to proxies alone, for https in the tunnel's CONNECT), never to a site, and a site's own 401 reaches the node as a 401. Basic only: a proxy that asks for Digest, NTLM or Kerberos is not signed in to. WebSockets built with the client's `newWebSocketBuilder()` sign in too.
- **A failure at the proxy is an `IOException` in words**, its own cause kept: "Could not reach the server's outbound proxy to call … (it refused the connection)", "… refused to connect to host:port (403) …", "… wants a sign-in (407) to call …". A proxy's 407 is never handed on as an answer. The words do not name the proxy's address and hold no credentials.
- **Calling `proxy(…)`, `authenticator(…)` or `sslContext(…)` on it replaces** the server's proxy, its sign-in or the authorities it trusts.
- A client built with `HttpClient.newBuilder()` instead still goes through the server's proxy and trusts its authorities (the server sets the JVM's defaults), but cannot sign in to a proxy that asks.
- In a test run (simulate) it is a builder all the same: building a client sends nothing.
- In a node's own tests, `NodeHarness.Builder.proxy(url)` or `proxy(url, user, password)` points the builders at a test's stand-in proxy (every host, this machine too), so a test can prove the node's calls go through it.

## The server's location

`host.location()` (since Node API 0.5) is the server's place, the setting `modcron.location` (`latitude,longitude` in decimal degrees), as a `GeoPoint(latitude, longitude)`; empty when the operator has not set it. It is for a node that needs a place and has none of its own, such as a Schedule following sunrise and sunset; a change applies at once, from the next call. The draft check sees the same through `DraftView.location()`, so a node can warn "no place given here, and the server has none" before it runs. In a node's own tests, `NodeHarness.Builder.location(latitude, longitude)` sets it.

## Not checking a server's certificate

By default every TLS connection a node makes checks the server's certificate: its chain against the authorities the server trusts (Java's own, and `modcron.tls.extra-certificates`) and its name. For a device whose certificate cannot be put there (a PLC with a self-signed one, say), a node type may offer an option not to check it (since Node API 0.5; the standard nodes' field is "Don't check the server's certificate", `skipTlsChecks`):

```java
@Override
public boolean skipsTlsChecks(Config c, ServiceView services) {
  return Boolean.TRUE.equals(c.skipTlsChecks());
}
// then, where it connects:
HttpClient http = host.httpClient(TlsTrust.UNVERIFIED).build();
host.network().connect(host, port, TcpOptions.DEFAULTS.withTls(true), TlsTrust.UNVERIFIED);
host.webSocket().connect(url, headers, handler, TlsTrust.UNVERIFIED);
SSLSocketFactory f = host.tlsSocketFactory(TlsTrust.UNVERIFIED); // a library's own sockets (MQTT)
X509TrustManager t = host.trustManager(TlsTrust.UNVERIFIED); // TLS inside a library's protocol (since 0.8)
X509ExtendedTrustManager n = host.trustManager(TlsTrust.VERIFIED, "db.example.com"); // and the name (since 0.9)
```

- **Only a node whose type says so for its config** gets `TlsTrust.UNVERIFIED`; any other is refused with a `NodeError` in words. It is for that client or connection alone: never the JVM's default, the server's other connections, or the server's own calls (plugin catalogue, downloads, update checks, sign-in).
- **A library that does TLS inside its own protocol** (a database driver that takes a trust manager, such as SQL Server's) gets `host.trustManager(trust)` (since 0.8): the same trust as `tlsSocketFactory`, **for the chain only**. Many libraries turn their own host name check off when given a trust manager (SQL Server's does), so use `host.trustManager(trust, hostName)` (since 0.9): with `VERIFIED` it also checks that the certificate is for the name or address the node connects to, by Java's own trust manager as its HTTPS connections do (an address against the certificate's IP addresses only; a name against its DNS names, or its common name when it has none), also when the library calls it with a socket of its own, and refuses another in words naming both; with `UNVERIFIED` it checks nothing, the name neither.
- **What it switches off:** the chain (any issuer, self-signed, expired) and the host name, nothing else; protocol versions and ciphers are as for any connection, and a client certificate is still offered. A library that checks the host name itself (Paho's `setHttpsHostnameVerificationEnabled`) is told so by the node.
- **It is made visible:** the draft check warns in one line ("'Name' does not check the server's certificate: anything it sends can be read or changed on the way."), the node log says the same when the node starts, and `GET /running` carries `skipsTlsChecks: true` on the node.
- **A node that checks and meets a certificate no authority vouches for** is refused in words naming both ways out: put that authority's certificate in `modcron.tls.extra-certificates` and restart, or turn on the node's option, if it has one.

## Network (TCP and UDP)

Nodes never open sockets of their own: `host.network()` (on `NodeHost` and `TriggerHost`) gives TCP connections and UDP sends that the engine opens, counts, bounds and closes. Listening on a port comes later, on ports the operator names.

```java
TcpConnection t = host.network().connect("plc.local", 502,
    TcpOptions.DEFAULTS.withFraming(Framing.lengthPrefix(2, true, false)));
byte[] answer = t.request(question);    // write, then one frame, within the read time limit
host.network().sendUdp("logs.local", 514, line.getBytes(UTF_8));
```

- **Declare it.** A node type that connects returns `ConnectionNeed.tcp(host, port, tls)` from `connections(config)`; the deploy counts it in the server's memory for connections (24 KiB a connection, 72 KiB with TLS, measured), and connecting past that memory throws `ConnectionsFull`. Each open connection is its own socket and is charged on its own, however many reach one device; the declaration is one per device, for the deploy's estimate. A connection not declared is refused in tests (`NodeHarness`).
- **Every wait has a limit** (`TcpOptions`): connecting (10 s by default), reading a whole frame (30 s), writing to a slow peer (30 s). A limit passed throws a `NodeError` in words, as do a refused or lost connection and a name that does not resolve.
- **Framing** cuts the stream into frames: `Framing.lines()` (the default; `\r\n` accepted), `delimiter(bytes)`, `fixed(n)`, `lengthPrefix(1, 2 or 4 bytes, big-endian?, includesHeader?)` (the frame is the body), `whateverArrives(idle)` (one frame per burst). No frame is larger than `maxFrameBytes` (1 MiB by default, at most 16 MiB): a peer sending more is cut off and the connection closed, in words.
- **TLS** (`withTls(true)`) checks the server's certificate against the JVM's trusted authorities and its name against the host.
- **A connection kept between messages** (since 0.7): `peerClosed()` looks, in about a millisecond, whether the peer closed or reset it; when true, connect again before writing. Bytes the peer sent are kept for the next `read()`. It narrows the gap, it does not close it: a peer that closes after the look still loses that write (TCP tells a sender only later), so a node's help says so.
- **The engine closes what a node opened** when the node stops, is reset or replaced, whatever the node did: a call blocked on the connection throws `WaitCancelled` at once; let it propagate. A connection is not for two threads at once.
- **UDP**: one datagram per call, at most 65,507 bytes, sent from one engine socket; delivery is not known.
- **A test run (simulate) connects to nothing and sends nothing**: both throw `NotWhenSimulating`, so a node can say what it would have done.
- A server may refuse some addresses (none by default); the refusal is a `NodeError` in its words.
- **TCP connects directly by default, also behind the server's outbound proxy**: the operator can tunnel nodes' TCP connections through it (`modcron.proxy.tcp`), by the host's name. Many proxies allow only port 443; a refusal is a `NodeError` that says so. UDP always goes directly.

## Listening on a socket

Nodes never open ports either. The server's operator names the sockets flows may listen on (`modcron.sockets.<name>.port`, `.protocol` `tcp` or `udp`, `.namespaces`, `.bind`, `.max-connections`); the server binds them when it starts and keeps them until it stops. A trigger names one in a field of kind `SOCKET` and listens with `host.sockets()`:

```java
host.sockets().listen(host.config().socket(), Framing.lines(), (from, frame) ->
    host.emit("out", host.newMessage(host.json().textNode(new String(frame, UTF_8)))));
```

- **One node at a time listens on a socket.** The draft check refuses a socket the server does not have, one not open to the node's namespace, and a second node naming one another node names (the error names the first).
- **A port of its own** (since 0.6), when the operator allows it (`modcron.sockets.allow-any-port`, off by default): the same field holds `"5140/tcp"` or `"5140/udp"`, optionally with an address in front (`"127.0.0.1:5140/udp"`; otherwise the server's `modcron.bind-address`). Pass the value to `listen` as it is. The port is bound when the node listens and let go when it stops (a disable, a reset, a deploy that changes it). The draft check refuses, in words: a port when the switch is off ("…or ask whoever runs the server to set modcron.sockets.allow-any-port"), below 1024, a TCP port the server itself listens on (the Server API, the HTTP listeners for flows), a named socket's port, and two nodes on one port and protocol in any namespace. A port another program holds is a refused start, tried again with the usual waits, not a crash. Simulate opens nothing.
- **`@Field(kind = SOCKET, protocol = "tcp")`** (or `"udp"`; since 0.6): the draft check refuses a socket or port of the other protocol, and the configuration window offers only those.
- **`SocketOptions`** (since 0.6), `listen(socket, framing, options, handler)`: `maxFrameBytes`, `idleClose` (a silent TCP connection is closed), `maxConnections`; 0 or null keep the socket's own. A node may only tighten: asking for more than the socket allows fails its start in words.
- **`SocketPeer.close()`** (since 0.6) closes a TCP connection now; for UDP nothing happens.
- **Connections whole, for a node with its own protocol server** (an SSH server; since 0.6): `host.sockets().accept(socket, options, connection -> …)`. The same rules as `listen` (a named TCP socket or a port of its own; a UDP one is refused in words), and the engine still accepts: it counts each connection against `maxConnections` and charges it (32 KiB and `options.maxFrameBytes()`, here what one connection holds in the node's own buffers: 64 KiB unless set, up to 1 MiB whatever the socket's frame cap) before the node sees it; past either it is closed at once and counted. The node gets a blocking, already accepted `SocketChannel` (`connection.channel()`) on a virtual thread of its own, reads and writes it itself, and may block for the whole connection. The engine closes it when the handler returns or throws, and when the node stops, is disabled or reset, or the server stops (a blocked read then ends). `connection.peer()` gives its id, address and port, and `close()`; `send` is refused, as the node writes the channel.
- **TCP:** each connection is read with the framing given and each frame handed to the handler, with `opened` and `closed` around them; `from.send(bytes)` answers on the connection. A frame is at most the socket's `max-frame-bytes` (64 KiB unless the operator raised it, at most 1 MiB; 64 KiB on a port of the node's own); a sender going past it is closed, counted (`GET /server` `cutOff`) and said in the node's log with the setting to raise. Each open connection is charged in the server's memory for connections at 32 KiB (measured) and that frame cap; past it, or past the socket's `max-connections`, a new connection is closed at once and counted.
- **When the flow cannot keep up** (the trigger's `emit` throws `Overloaded`), a TCP frame is offered again after a pause and nothing more is read from that connection meanwhile: the sender is slowed and nothing is lost. A UDP datagram is dropped instead, counted, and the node's alarm says so ("Dropping UDP datagrams: …"), ending a minute after the last drop.
- **A stop, a disable or a replacement** closes the trigger's connections. The socket itself stays: while no node listens on it, a TCP connection is accepted and closed at once and a UDP datagram dropped, each counted (`GET /server` `sockets`). The port never disappears and reappears.
- **Answering later in the flow** (TCP In → … → TCP Response, as WebSocket connections are answered): the trigger puts `from.id()` in its message (plain data, so it survives splitting, joining and the log); the node answering finds the peer with `host.network().peer(id)`, within its namespace, and calls `send`. A connection that is closed, gone, or from before a restart (a TCP id is random and never reused, also across restarts), and a UDP sender not heard from in the last ten minutes (a listener remembers its last 1,000), give "That connection is no longer open.": an answer goes only to whoever sent, never to an address a message merely names. `send` may be called from any node's thread, also while the next frame is read, one write at a time; once the connection is closed (by the peer, or the listening node stopping) it throws a `NodeError`, "The connection to 10.0.0.5:51234 is closed.", never `WaitCancelled`. A test run answers no connection (`NotWhenSimulating`).
- A trigger listening on a socket takes input from outside: mark its type `takesOutsideInput`.
- In a node's tests, `NodeHarness.Builder.socket(name, "tcp" or "udp")` binds a socket on this machine and `socketPort(name)` tells its port.

## Working memory

Every message, inbox and log is counted by the server, but what a node builds while it handles a message (an unpacked archive, a parsed document, the rows of a file) is counted by nobody until the node returns it, and a large one can take a small server down before then. So a node that builds something large **asks first**:

```java
try (MemoryLease m = host.memory().reserve(MemoryEstimate.jsonText(text.length()))) {
  JsonNode doc = parse(text);                          // within what was reserved
  ...
}                                                      // given back here, or when the handler returns
```

- **Reserve an estimate before building** (`MemoryEstimate`: `bytes(n)`, `text(chars)`, `jsonText(chars)` for parsed JSON, 12 times its text since 0.8 (records take about 10, tiny objects up to 24), `jsonTree(text)` or `jsonTree(bytes, charset)` (since 0.22) for JSON text you hold: counted from the text as a stream, the tree once plus the copies the engine makes when the message is emitted, so the shape decides it (about 20 times the text for a list of texts, 37 for small records, up to 100 for lists of empty lists or objects); reserve what it returns and never its factor, which follows the engine; empty when the text is not JSON as it reads it (a caller whose parser accepts more reserves `jsonTreeTypical(length)`); `jsonTreeTypical(chars)` (since 0.22) for small-record JSON not seen yet (not an upper bound: lists of empty lists or objects take up to about 3 times more), `rows(n, avgRowChars)`; a little over rather than under), and `grow(more)` if it turns out larger; `grow(more, wait)` (since 0.7) waits for room by the rules of `reserve(bytes, wait)`.
- **The server gives working memory from a share of its own** (half the collector's headroom: 16 MiB at a 128 MiB heap; `modcron.work.memory`). When nothing else is held, one reservation larger than the share is given alone if the heap has room for it; a lease that `grow`s counts as alone while it is the only one holding (what it holds itself does not stand in its way). A refusal names the others holding, never the asker, and says which case it is: within the share but others hold it ("try again when they finish"); larger than the whole share (given only alone: "raise modcron.work.memory, or give the server more memory"); or more than one node could ever be given on this heap ("lower the node's limit, or give the server more memory"; no waiting helps). Memory given alone past the share is said as such, never as more held than the share.
- **A reservation that cannot be had now throws `Overloaded`** in words naming who holds the memory and what would free it; uncaught, the message goes to the node's error output in those words. `reserve(bytes, wait)` waits for room instead, never past the node's time limit for a message; the limit's clock is stopped while it waits (as for `sleep` and `awaitNext`), so a wait ends in an `Overloaded` refusal in words, never a time-limit crash. A reset ends the wait at once with `WaitCancelled`. Since Modcron 0.3.284, a stop, or a deploy that changes the node, lets a wait inside `onMessage` go on for what is left of the stop wait (`modcron.stop-wait`, 30 seconds by default); then it ends with `WaitCancelled` too, and the message leaves by the error output. A hard stop, and a wait outside `onMessage`, end at once, as they did before. A request more than this server could ever give one node is refused at once, even in the waiting form.
- **`reserveToEmitJson(text)`** or `(bytes, charset)` (since 0.23), each also with a `Duration` to wait: for a node that parses JSON text and emits the whole value. It reserves what `jsonTree` counts, and refuses at once with `never()` true when the inboxes after the node could never take the message, however empty. So ask before parsing: nothing is built for a message that cannot travel. A reservation is no promise that the emit succeeds (the inboxes may be full by then); do not use it for a value of which the node emits only a part; a text that is not JSON is never refused as too large for the inboxes. **A trigger** that emits the value in a message made with `newMessage(payload)` calls `host.reserveToEmitNewMessageJson(…)` instead (since 0.23, the same four forms): a new message's lists and objects are counted twice, in its first history entry and in the room kept for a node's copy, so more messages that could never be taken are refused before parsing. Not for a message brought in with its history (`newMessage(incoming)`).
- **`host.memory().share()`** (since 0.6): the working memory in bytes (the share above), for words that name the limit ("at most 16 MiB on this server"); 0 where nothing is counted.
- **`DraftView.workingMemory()`** (since 0.7): the same figure in the draft check, for a **warning** when a config asks for more than the server can hold at once ("the largest file, 64 MiB, is more than this server can hold at once (16 MiB of working memory)"); never an error, as the server's memory can change. 0 when not known.
- **In a node's tests** (since 0.6): `NodeHarness.Builder.workMemory(bytes)` sizes the working memory (unset: nothing is counted, every reservation given); `smallestServer()` sets every share as a 128 MB server has it (working memory 16 MiB, inboxes about 34 MiB, context 4 MiB), so a test meets that server's refusals in the same words. A closed harness keeps nothing of the plugin it tested, so an unload test can use it.
- **Given back** when the lease is closed or, whatever the node forgot, once the handler's results are sent (a trigger's, when it stops). So a node whose result is the large thing leaves the lease open and returns: the engine's own copy of the result, made as it is sent, is covered by the node's reservation. Close a lease yourself for working memory that is not part of the result.
- **A large block that outlives its lease** (since 0.20): `lease.closeKeepingCounted(block, bytes)` gives the lease back and keeps `bytes` counted against every later reservation, the node's own included, until `block` is collected or the handler returns, whichever comes first. For something the node keeps beyond its lease while it handles the message, such as a large array a script holds; not for a block kept for later messages, which would be uncounted from the handler's return. Pass the object whose collection frees the bytes (matched by identity: the same object, never an equal one), and its own size; a lease that also held a passing copy gives that back here. `closeKeepingCounted(block, bytes, replaced)` also stops counting `replaced`, a block it replaces (the old backing array an array leaves when it grows, no longer counted from then). A reservation refused only because of such blocks is judged again after a collection; so since 0.20 `reserve(bytes)`, any node's, may wait up to a few seconds while such blocks stand in the way, never past the node's time limit, as a reservation that waits for room. On a server that does not count such blocks both are `close()`.
- **A large result leaves without a copy:** `lease.attachment(name, contentType, bytes)` makes an `Attachment` of an array the node gives up (it must not touch it again), the lease shrinking by its length, and `msg.withAttachment(attachment)` puts it on the message, which is counted from then on. The older `withAttachment(name, contentType, bytes)` copies the bytes: for small attachments only.
- A test run counts reservations as a run does. Without a server (`NodeHarness` gives one) nothing is counted.

### The largest payload an output can send (since 0.11)

A node that turns a small input into a large value (a JSON answer, a file of lines, a CSV or XML document, a result set) asks first whether the value could travel at all:

```java
long need = MemoryEstimate.jsonText(body.length());
long most = host.limits().largestPayload("out");
if (need > most)
  throw new NodeError(String.format(
      "The answer would take about %d MB once parsed; this server takes messages up to %d MB on this output."
          + " Ask for less (a page, a filter), or give the server more memory.",
      need >> 20, most >> 20));
```

- **`host.limits().largestPayload(output)`** (`NodeLimits`): the largest payload, by `MemoryEstimate`'s measure, that a send on that output can make and still be taken whole by every node it goes to: the server's whole-message ceiling for inboxes, divided by the copies the send makes (each node wired to the output that counts its inbox in memory gets its own copy). An output that is not wired gives the figure for one copy. `Long.MAX_VALUE` without a server.
- **Refuse early, in words, by the error output, before building the value.** Say both sizes in MB and what to change. **Never silently change the shape of what you send:** a flow that gets JSON on a large server and text on a small one works on the desk and breaks on the device. The other shape may be an explicit option of the node's own ("If the answer is too large to parse: send it as text / fail"), fail by default.
- **The figure moves:** it follows the server's memory, the number of deployed nodes, whether stores exist and how the output is wired, and is worked out again after every deploy. Ask for it when it is needed; never keep or hard-code it.
- **A limit, not room:** a send within it can still meet full inboxes and is then refused or waits as any send does; working memory for building the value is still reserved with `host.memory()`. It is about the payload: the message also carries its history and tags, so leave a little room below it. A message near it can make the busiest inboxes stop taking messages for a moment while it is handled.
- **In a node's tests:** the harness runs a real engine, so the figure is the engine's: `NodeHarness.Builder.inboxBytes(bytes)` sets the inboxes' budget, and with it the figure for an output the harness collects (one copy); `smallestServer()` gives a 128 MB server's.

## Messages

```java
public interface Message {
    String id(); String parentId(); String traceId();
    JsonNode payload();
    Set<String> tags();
    int priority();                       // 0 to 9, 0 is the most urgent, default 5
    Map<String, Attachment> attachments();
    ErrorRecord error();                  // null unless it left by an error output
    List<Hop> history();                  // oldest first; the origin and the latest 100 (0.9)
    Instant arrivedAt();                  // when it entered this node's inbox; null for a trigger's new message
    long arrivalSeq();                    // its place in that inbox's arrival order; 0 outside an inbox (see "Arrival order")
    List<MessageRef> sources();           // the messages it was built from; empty for an ordinary message

    Message withPayload(JsonNode payload);
    Message withValueAt(String path, JsonNode value);   // see paths.md
    JsonNode valueAt(String path);                       // null if absent
    Message withTags(Set<String> tags);
    Message withPriority(int priority);
    Message withAttachment(String name, String contentType, byte[] bytes);   // bytes are copied; the same name replaces
    Message withoutAttachment(String name);
    Message withAttachmentRenamed(String name, String newName, String newContentType); // since 0.25: the data is not copied
    Message withReplyHandle(PendingReply reply);         // descendants carry it
    Message withSources(List<? extends Message> sources); // a message built from several: see below

    Hop previous(int hopsBack);           // 1 = the node before this one; null if none or not carried
    Hop previousByType(String nodeTypeId); // most recent of that type
    Hop previousByName(String nodeName);
}

public record Hop(String nodeId, String nodeName, String nodeTypeId, String output, Instant at,
                  JsonNode payload, Set<String> tags, int priority, Map<String, Attachment> attachments,
                  NotKept payloadNotKept,          // the 9-argument constructor stays: null
                  String serverId, String serverName) { // 0.10: the server (or app) it was made on;
                                                   // the 9- and 10-argument constructors stay: null
    record NotKept(String reason, long bytes) {}   // reason "history-limit"
    JsonNode payload();                            // throws PayloadNotKept when payloadNotKept is set
    JsonNode payloadIfKept();                      // the payload, or null when it is not kept
}
// PayloadNotKept: unchecked (not a NodeError), naming the hop and the setting
public record MessageRef(String id, String traceId) {}
public record ErrorRecord(String nodeId, String nodeName, String what, boolean crash, Instant at) {}

public interface Attachment {
    String name(); String contentType(); long size(); String checksum();
    InputStream openStream();
    ByteBuffer asReadOnlyBuffer();
    byte[] copyBytes();
    byte[] bytesDoNotModify();            // the real array; the engine checks it afterwards
    default boolean kept() { return true; }      // 0.8: false in history once a later node removed it
    default String removedBy() { return null; }  // 0.8: the node that removed (or replaced) it
    default boolean replaced() { return false; } // 0.8: replaced with new content, same name
}
// AttachmentNotKept (0.8): unchecked, naming the attachment and the node that removed it
```

**A refused result.** `ErrorRecord` also has `details`, a small JSON object or null. A result the engine refused whole (nothing of it delivered) has `details` `{"kind": "result-refused", "why": ...}`: branch on `kind`; `why` says which: `never` (the result can never fit, even with all the inboxes empty), `stopped` (a stop or reset of the node ended its wait), `memory` (no room for its size came in time), `count` (no room for one more message came in time, by the inboxes' limits), `stream` (no room for one of its streams: the server's connections share was full). A stream writer's result refused whole has the same `details`. A plugin that switches on `why` keeps a default: new values may come.

**Attachment names (0.25).** A name is not empty, has no control characters and is at most 255 bytes of UTF-8; every
other character is a plain one, `/` too. The engine does not refuse a name: a node that takes one from the flow's author
or a message refuses a bad one in words (`AttachmentNames.problem(name)`: null, or why). A message holds its attachments
by name, so **adding one under a name it has replaces that one**, in its place in the order (the node's log says so once). A node that adds several from
the other end cleans each name (`AttachmentNames.clean(name)`), gives equal names a free one (`AttachmentNames.freeName(name, taken)`:
`image (2).png`) and says so in its log. A
node that means to replace says it by taking the old one off first,
`m.withoutAttachment(name).withAttachment(...)`; the new one is then the last in the order.

**An attachment a node removes is released from the history (0.8).** When a node emits a message without an
attachment its input carried (`withoutAttachment`, a new message without it, or new content under the same name: a
transform, a re-encode, an encryption), the message's history no longer keeps that attachment's data, so removing it frees its memory: the history entries that carried it list it with its name,
content type, size and checksum, `kept()` false, `removedBy()` the node's name and `replaced()` true if it put new content in its place. Reading its data (`openStream`,
`asReadOnlyBuffer`, `copyBytes`, `bytesDoNotModify`) throws `AttachmentNotKept` in words ("The data of attachment
'call.mp3' (audio/mpeg, 24 MiB) is no longer kept: 'Speech to Text' removed it from the message, …"); a path reading
`history[...].attachments` lists it with `"kept": false` and `"removedBy"`. Another branch that still carries the
attachment keeps it. Test `kept()` first where an attachment from history is optional, without catching anything.

**A history that keeps only its newest payloads (0.3).** With the server setting
`modcron.message.history-payload-bytes` (off by default), a message's history keeps its newest payloads up to that
many bytes by the heap model, the newest entry always (even alone over the limit: the message then holds that one and no other); an older entry keeps its line (node, name, type, output,
time, tags) and says its payload is not kept (`payloadNotKept`: reason `history-limit`, how large it was). Reading such a
payload is an error in words, never a silent null: `Hop.payload()` throws `PayloadNotKept` (unchecked, so a node
that does not expect it lets the message go to its error output with those words), and so do a path or template
that reads `history[...].payload…` and a JS Function's `previous(n).payload`. `previous(n).at`, `.nodeName` and
`.output` read as before (Join, Delay). Code that reads an earlier payload only if it is there uses
`payloadIfKept()` or checks `payloadNotKept()` first, without catching anything. With the setting off, nothing changes.

- **A message is immutable.** Every `with...` returns a new message with the same ids; the engine assigns a new own id and sets the parent id when it delivers.
- **A message built from several messages** (Join, Batch): `m.withSources(list)` returns a message with exactly one parent and one trace: its own id, parent id, trace id, history, arrival time, error record and reply handle are the first source's (the reply handle only if `m` has none); its payload, tags, priority and attachments are `m`'s. `sources()` lists every source as `MessageRef(id, traceId)`, first source first. Descendants carry the list until a node builds a message from several again. The Server API shows it as `sources` on the message, so the message debug data shows where a joined message came from; the debug path itself follows the first source. Usually: `first.withPayload(joined).withSources(taken)`.
- **`payload()` is the node's own copy and may be changed,** so may what `history()` and `previous(...)` return; what `host.inbox()` shows is only to be read.

## Live choices and parameters

Since Node API 0.6 a field's choices, or a form of parameters, may come from the service the node uses, asked while someone fills in the configuration form:

```java
public record Config(
    @Field(kind = SERVICE, serviceType = "soar") String soar,
    @Field(kind = SELECT, optionsFrom = "bots", optionsDependOn = {"soar"}) String bot,
    @Field(kind = PARAMS, paramsFrom = "action", optionsDependOn = {"bot"}) JsonNode params) {}

@Override
public List<Choice> options(String source, Config c, FormView form) throws NodeError { … }   // Choice(value, label, description)
@Override
public List<Param> params(String source, Config c, FormView form) throws NodeError { … }     // Param(name, type, required, description, defaultValue, enumValues)
```

- **When:** only for a configuration form that is open (Configure keys, `POST /draft/nodes/{id}/options/{field}` and `/params/{field}`), with the form's current config, which may be incomplete. Never by a deploy, simulate or the draft check. The form asks again when a field named in `optionsDependOn` changes.
- **`FormView`** gives `scripts()` too (the script folders' and scripts' names, see "Scripts"), the services the config names (`service(name, type)`), `httpClient()` and `httpClient(TlsTrust)` as a running node has them (the server's proxy and extra certificates; unverified only for a type that skips TLS checks), `accessToken(service)`, `now()` and `timeZone()`. Nothing else: no context, secrets by name, files or plugin data.
- **Bounded:** each call runs on a thread of its own and is interrupted after 5 seconds; a few run at once on the server (more answer "busy"). A list less than a minute old for the same inputs is given again without asking. At most 1,000 choices or 200 parameters are kept (the first; the answer says `truncated`).
- **Never saved.** The value chosen is saved as for any SELECT, MULTISELECT (a JSON array) or PARAMS field (a plain JSON object `{name: value}`), so it deploys, exports and compares without the service. The lists live only in the server's memory (a few MiB in all, the oldest dropped). The draft check uses a list only while the server holds one, and only for warnings: a choice not in it, a required parameter missing or of another type. A PARAMS value that is not a JSON object is always an error; an empty or blank one means no parameters. A value holding a `{{path}}` template is resolved per message, so it is never checked against a list or a type.
- **When it cannot:** throw a `NodeError` in words ("Could not reach SOAR: …"). The form then takes free text (for PARAMS, the stored object) and shows the words; static `options`, if given, are the list shown meanwhile.
- `optionsFrom` is for a String SELECT or a `List<String>` MULTISELECT; `paramsFrom` is required on PARAMS, held as a `JsonNode` or `Map<String, Object>`. Anything else stops the node type loading, in words.
- **Tests:** `NodeHarness.options(field)` and `.params(field)` ask as a form would, with the harness's services and config; they throw with the node's words when it cannot.

## Validation

```java
public record Problem(Severity severity, String field, String message,
                      Integer line, Integer column) {          // line and column: null unless given
    public Problem(Severity severity, String field, String message);
    public static Problem error(String field, String message);
    public static Problem error(String field, int line, int column, String message);   // in a code or text field, 1-based
    public static Problem warning(String field, String message);
}
public enum Severity { ERROR, WARNING }

public interface DraftView {
    @Deprecated boolean reachableDownstream(String nodeTypeId);   // since 0.9: ask by fact, downstreamHas
    @Deprecated boolean reachableUpstream(String nodeTypeId);
    default Reach downstreamHas(Fact fact);   // 0.9: a node reached from this one declares it? YES, NO or CANT_TELL
    default Reach upstreamHas(Fact fact);
    default List<String> outsideInputTriggersUpstream();   // names of the upstream triggers that declare takesOutsideInput
    boolean secretExists(String name);
    boolean variableExists(String name);
    boolean outputWired(String output);
    default boolean listenerExists(String name);      // an HTTP listener for flows of that name
    default List<JsonNode> otherConfigs(String nodeTypeId);   // configs of the other nodes of that type in this namespace
}

public final class Cron {
    static List<String> check(String expression);   // what is wrong with a cron expression, in plain words; empty if fine
}
```

**`takesOutsideInput` and `outsideInputTriggersUpstream()`** (0.3). A trigger type declares `takesOutsideInput = true` when **the message carries content that someone outside the server wrote**: a request body, a socket frame, a broker message, a chat message, a mail's subject or text (HTTP In, WebSocket In, MQTT In, mail and chat triggers). It is false for Schedule, Manual, File Watch and pollers of the operator's own data (a calendar, files, tables). A node that is unsafe when a stranger chooses its input asks `DraftView.outsideInputTriggersUpstream()`: the names of the triggers upstream of it, following connections within its own flow (not into other flows), that declare it (each once; empty if none), and warns with `Problem.warning`. File Read does, when its *File* is wholly from the message and *Only in area* is empty.

**`Cron.check(expression)`** is the scheduler's own parser ([cron.md](cron.md)), so an expression that passes it starts when a trigger registers it, and one that fails it would fail the trigger's start. It refuses an expression that can never run (`0 0 30 2 *`). A pure function: call it from `validate`, `Problem.error("cron", problem)` for each. The parser itself (`com.modcron.node.internal.CronSchedule`) is not part of the Node API.

## Waking a processing node (since Node API 0.9)

A processing node emits only from `onMessage`, unless it asks to be woken: a Watchdog that sends a message when
nothing arrived for a while.

```java
host.wakeAfter(Duration.ofSeconds(30));   // one wake per node; asking again replaces it; at least 100 ms
host.cancelWake();
default Outputs onWake(NodeHost<C> host) { return Outputs.none(); }   // ProcessNode
host.newMessage(payload, lastSeen);       // own trace, no history; lastSeen named in sources()
```

The engine calls `onWake` once, on one of the node's workers between messages: never while a handler of it runs,
and ahead of the messages waiting then, so a backlog does not hold it up. Its result is sent as a handler's
(time limit, crash; a `NodeError` is logged and counted, there being no message for the error output). Ask from
`start` to count from the deploy. The time stops while the node is paused or disabled; a stop, a redeploy, a reset
or a restart ends the wake. A simulation never wakes. **At least 100 ms:** a node that asks again from `onWake`
is a loop with no hop limit, so it runs at most 10 times a second, the same bound as a Control node's Trigger now.
The node's status counts `wakes` and says when it wakes itself. In tests, `NodeHarness.advance(d)` fires a due
wake, `wake()` fires the one pending now and `pendingWake()` says how long until it.

## Kept for old flows (since Node API 0.9)

A type id is permanent: flows store it, and a type keeps its id when it moves to another plugin. When a type is
replaced by a new one (a new id, new fields), keep the old class so that flows holding it go on running, and mark it
`@NodeType(palette = false, replacedBy = "new-type")`: it is no longer offered for new nodes, its nodes run and deploy
as before, and each gets a quiet hint (see Facts and hints) "'Ask' is of type 'LLM (before 0.5)', kept for old flows
and replaced by 'LLM Completion'. It runs as before; new nodes use the replacement." `replacedBy` names a type of the
same plugin by its id, or one in another plugin as `pluginId:typeId`; when that plugin is not installed, the hint says
which plugin to install. `@ServiceType` takes the same two elements: such a service type is not offered for new
services, and its services work as before.

A server whose flows name a type no installed plugin has says "Node type 'x' is not installed", and when its plugin
catalogue lists a plugin carrying `x`, adds ": install plugin 'LLM' (modcron-nodes-llm), which carries it".

## Where a message has been, and bringing one in (since Node API 0.10)

Each history entry names the server its node ran on: `Hop.serverId()`, the server's id, made once in its data folder
and kept with it (an app's library has one of its own), and `Hop.serverName()`, its name when the entry was made.
Compare ids; never read meaning into them. The engine stamps every entry its nodes make.

A trigger that receives a message from another server or an app (a bridge) brings it in as it came:

```java
Message m = host.newMessage(new Incoming(traceId, payload, tags, priority, history)); // history: oldest first
m = m.withAttachment("photo", "image/jpeg", bytes);   // its attachments, as for any message
host.emit("out", m);                                  // or emitHeld(...) to answer a caller
```

The message gets a new id here and keeps the trace, tags and priority; this server's entries follow the ones it came
with. Its history is bounded as any message's (the origin and the latest 100, the payloads by the server's setting),
an entry's attachments are not brought in, and its hop limit counts from its arrival (it rested on its way). Refused
in words (`IllegalArgumentException`): no history, an entry naming no server or with no time, a trace or server id
that is not 1 to 64 letters, digits, `-`, `_` or `.`, a priority outside 0 to 9, a name, id or tag past 200
characters, more than 100 tags. An entry with this server's own id is fine: a message may go
there and back.

## Stores (since Node API 0.11)

A store holds records of a text key and a JSON value, kept on disk by the server and shared by every flow that names
it. A node names its stores in `STORE` fields, and uses only those:

```java
record Config(@Field(label = "Store", kind = FieldKind.STORE) String store) {}   // or List<String>: several

Store s = host.store(host.config().store());          // "orders", or "server/orders" for the server's
s.put(key, value);                                    // put(key, value, forgetAfter, ifVersion)
Optional<JsonNode> v = s.get(key);                    // record(key): value, updatedAt, expiresAt, version
boolean first = s.putIfAbsent(key, value, null);      // only if absent, in one write
s.increment("hits", null, 1, IntNode.valueOf(0), null);   // never loses a count
s.update(key, old -> ..., null);                      // runs on this worker; may run more than once
Found f = s.find(StoreQuery.prefix("page:"));         // f.records(); f.cut(): more matched than the limit
```

The field's value is the store's name: `orders` for a store of the node's namespace, `server/orders` for one of the
server's (the form shows "Server › orders"); on a `List<String>` it holds several, saved as a JSON array. The form
offers the namespace's stores, then the server's, and a new name typed in makes a namespace store at deploy. The deploy
makes every store a node's STORE fields name; the server knows from them which stores a flow needs (a bundle lists
them). The draft check refuses a text that is not a store's name, and a server store that does not exist when the
deploy cannot make it (a namespace-scoped key).

Every refusal is a `StoreRefused` (a `NodeError`) in words a person can act on; left uncaught it sends the message to
the node's error output. `reason()` tells them apart for a node that handles one itself: `FULL` (the store or the
server's share for stores has no room: a delete always goes), `VALUE_REFUSED` (an empty or too long key, a value past
`Store.MAX_VALUE_BYTES`), `VERSION_CONFLICT` (an `ifVersion` that no longer holds, or an update whose record kept
changing), `UNAVAILABLE` (the store is gone or cannot be opened: worth trying later) and `NOT_NAMED` (no STORE field
of the node names it: "Store 'other' isn't in this node's Store: add it there."). A simulated run reads the real store
and writes to a scratch copy thrown away afterwards, as for context.

## Logs (since Node API 0.27)

A log holds what flows did, entry after entry ("Order 1042 received"), kept by the server and shared by every flow
that names it. It is not the node log (`host.log()`), which is what a node says of its own work. A node names its logs
in `FLOW_LOG` fields, writes to those only, and cannot read them:

```java
record Config(@Field(label = "Log", kind = FieldKind.FLOW_LOG) String log) {}    // or List<String>: several

FlowLog l = host.flowLog(host.config().log());        // "signups", or "server/signups" for the server's
l.write(StringNode.valueOf("Order 1042 received"));   // the server gives the entry its time and number
```

The field's value, the form's list, a new name typed in, the bundle's list and the draft check are as for a `STORE`
field. A Text log takes a text as it is and any other value as its JSON on one line; a JSON log takes an object and
refuses anything else. A text with line breaks is one entry and is read back with them; in the log's file it is one
line, each break written as `\n`. Any of the node's threads may write, a trigger's own ones too. Of two entries in a
log the later one has the higher number, so what one thread writes stays in that order; entries of other nodes may come
between.

Every refusal is a `FlowLogRefused` (a `NodeError`) in words, and nothing of the entry is written. `reason()` tells
them apart: `NOT_WRITTEN` (the server's disk or memory has no room now, or the disk refused it), `ENTRY_REFUSED` (past
256 KB (262,144 bytes) as JSON in UTF-8, null, or not an object for a JSON log), `UNAVAILABLE` (the log is gone or
cannot be opened, or the server is from before Node API 0.27) and `NOT_NAMED` (no FLOW_LOG field of the node names it).
A simulated run writes nothing, but still refuses with `ENTRY_REFUSED` and `NOT_NAMED`.

`DraftView.service(name, type)` (0.25) gives a draft check the settings of a service in the draft, as `host.service` would
give them to a running node but without its secrets (always null): "this service does not keep messages while the
connection is away". Null when there is none of that name and type for the node (a server service counts only when it is
shared with its namespace), when it cannot be read, or on a server with a Node API before 0.25: keep quiet
then.

`DraftView.storeHolds(name)` (0.19) tells a draft check what a store holds: `MISSING` (none now; a namespace store is
made at deploy), `EMPTY`, `RECORDS` or `CANT_TELL` (a server before 0.19, or one that cannot tell: keep quiet).

## Checking a request before its body is read (since Node API 0.19)

A trigger that lets in only some callers (those with a key, say) gives the listener a `HeadCheck`. It is asked about
each request from its head alone, before its body is read and before the listener's own limits:

```java
host.http().listen("POST", "/orders", handler, bodyNeed, head -> {
  Optional<JsonNode> caller = keys.get(head.header("x-api-key"));     // a lookup, no waiting
  return caller.isPresent()
      ? HeadVerdict.letIn(caller.get())                                // carried to the handler
      : HeadVerdict.refuse(HttpReply.text(401, "A key is needed."));
});
// in the handler: request.carried() is the value the check carried (null when none)
```

`listenStreamingBody(method, path, handler, head)` does the same for a path whose bodies are handed on unread.

- A refused request gets the verdict's answer, and its body is never taken in: it is read off and dropped (bounded,
  nothing kept), so the sender gets the answer rather than a reset. A sender using `Expect: 100-continue` never sends
  it at all.
- A request let in reaches the handler with `carried()` set: one lookup, so nothing changes between the check and
  the handler.
- `carried` is a ninth component of the `HttpRequest` record. Every constructor of 0.18 is kept with the same
  signature, so a plugin, the kit or a test harness built against an older Node API that makes requests runs
  unchanged; only a record pattern of the old eight components (`case HttpRequest(var m, …)`) no longer matches
  (`HttpRequestOlderCallersTest`).
- A check that throws or returns null lets nothing in: the sender gets 503 with `Retry-After`. So does a request to a
  node that is not accepting (disabled, restarting).
- The check is the node's as it is now: one turned on at a redeploy applies from the first request after it.
- It runs on the request's thread, once per request: keep it quick (a store lookup is fine; nothing that waits on
  the outside world).
- A server before 0.19 asks the check after reading the body, just before the handler: the same answers, only the
  body has been read.

## Facts and hints (since Node API 0.8)

A node type may say what is true of a node of a given config, so the draft check can give **hints**: quiet notes that a
flow's wiring may not do what its author wants (a Stream that collects until a tag no node before it adds, say). The rules
name facts, never node types, so a plugin's node takes part by declaring what holds of it.

```java
default Facts facts(C config) { return null; }   // ProcessNode and TriggerNode; quick, no I/O; null = not declared

Facts.of(Fact.addsTag("end-of-stream"))   // these hold
Facts.none()                              // none of them holds: plain, rules pass over it
Facts.script()                            // depends on code (JS Function, scripts): rules keep quiet around it

Fact.mayDrop()  Fact.holdsBack()  Fact.addsTag(tag)  Fact.needsTag(tag)  Fact.needsOrder()
Fact.callsOut()  Fact.streamPerMessage()  Fact.keepsLastStreamOnly()
Fact.holdsCaller()  Fact.answersCaller()   // since 0.9
```

**Declare a fact only when it's true for this config; when it depends on the message, don't declare it.** Stream
Buffer adds `end-of-stream` only when *Mark the end* is not `no`; File Write declares `keepsLastStreamOnly()` only in
mode `replace` with a fixed path (a path taken from the message may write a file per message). A rule that cannot be
sure then keeps quiet instead of nagging a flow that is right. A type that does not declare (null, the default, and every
type built before 0.8) counts as `Facts.script()`: the rules keep quiet around it, so it never causes a hint. The set of
facts is closed; a new one is an addition to the Node API. Hints never block a deploy, and a person can dismiss one on a
node for good; some rules give a warning instead, as for anything `validate` finds.

**Callers (since 0.9).** A trigger whose messages come with someone outside waiting on the connection (HTTP In, HTTP
Stream In, an MCP tool) declares `holdsCaller()`, whatever it does about answering; a node that answers that caller
(HTTP Response) declares `answersCaller()`. The draft check gives one rule over them: a node declaring `answersCaller()`
with no node before it that declares `holdsCaller()` is an **error** ("No node before 'x' brings a caller, so there is
no request to answer"), quiet when a node on the way declares nothing or depends on code. What depends on a node's own
config and reply connector (Reply is *wait* and nothing answers; answered twice) stays in its own `validate`, asked by
fact: `draft.downstreamHas(Fact.answersCaller())` answers `YES`, `NO` or `CANT_TELL` (a node on the way declares
nothing or depends on code: keep quiet then), following message connections through uses of components as the flow
runs. A server before 0.9 answers `CANT_TELL`. Every fact knows the Node API version it came in (`fact.since()`): a type
built for an older Node API could not declare it, so the check takes that type as "can't tell" for it, never a
definite no, and a new fact never turns an older plugin's flow into a problem. `reachableDownstream(typeId)`/`reachableUpstream(typeId)` are deprecated:
a check that names another node type misses a plugin's node that does the same.

## Native Function (core node)

The core node type `native-function` (short name `Native f()`) runs user Java held in its node config, written against this API:

- **Fields** (all CODE, `language = "java"`): `code`, the body of `Object handle(Message message, NodeHost<?> host) throws Exception`; `imports`, import statements; `helpers`, fields, methods and nested classes of the class the body is in. Plus `outputNames` (LIST, default `out`). `com.modcron.node.*`, `tools.jackson.databind.*`, `tools.jackson.databind.node.*`, `java.util.*` and `java.time.*` are imported already.
- **Returns** a `Message` or a list of messages (to the first output), an `Outputs`, or null (nothing). `NodeError` goes to the error output; anything else thrown is a crash; any other return value is an error.
- **Compiled by the server** with the JDK compiler (`javax.tools`) against the Node API, its Jackson and the JDK only, when the draft is checked and at deploy. Compile errors are problems on the field they are in (`code`, `imports` or `helpers`), with `line` and `column` in that field's own text.
- **Stored with the configuration.** The compiled form is kept through the engine's `CompiledCodeRepository`, keyed by a hash of the source and the Java version, so the same source compiles once and a server whose Java runtime has no compiler can still start it.
- **Own class loader per node,** dropped when the node stops (a reset or a deploy that changes it); a static field is per node and starts afresh.
- **Trusted code,** with no sandbox; not simulate-safe. The engine setting `nativeFunctions(false)` switches it off: the draft check reports each Native Function node as an error and none starts.
- **Pruning stored forms.** `Configure.compiledCodeKeys(configuration)` gives the keys a configuration's Native Functions need, worked out without compiling (a core node type that keeps compiled code implements `NativeCode.User`), and `Plugins.sourcePluginKeys()` those of the loaded source plugins; the server deletes stored forms that neither the running configuration, the draft, any kept version nor a source plugin needs.
- The node reaches the compiler through `com.modcron.engine.NativeCode`, which the engine's `NodeHost` and `DraftView` implement for core node types. It is not part of this API.

## Rules the engine guarantees

1. `onMessage` is called once at a time per node, on a thread the engine provides: a virtual thread on the server's shared threads, or a thread of its own (the engine setting Own thread). It handles its input message and any it takes with `awaitNext`. A processing node's calls (`start`, each message, a wake, `stop`) run one at a time but not always on the same thread: the engine may move a node to a thread of its own between messages. So keep no thread-bound state (a `ThreadLocal`, an entered script context, a thread kept from `start`) from one call to the next. (A control action runs on its caller's thread, as below; a trigger's callbacks run on the engine's threads.)
2. `start` is called before the first message and `stop` after the last. After a reset, a new instance of the node class is created.
3. A node never sees another node's objects: every delivery is a copy.
4. Log lines written through `host.log()` during `onMessage` are tied to that message.
5. A node class is public and has a public no-argument constructor. One instance serves one node.
6. History is a copy: changing a hop's payload read from `history()` or `previous...` changes nothing elsewhere.
7. `HttpRequest` and `HttpReply` copy their body in and out.

## Packaging

A plugin is a jar with its node classes and a generated index file `META-INF/modcron/node-types` (one class name per line). The Node API artifact provides an annotation processor that writes it. On Java 23 and newer, processors on the class path no longer run by default: set `<proc>full</proc>` on maven-compiler-plugin (or list `modcron-node-api` under `annotationProcessorPaths`). Dependencies other than the Node API and Jackson are shaded into the jar.

**The contract is `com.modcron.node` and its subpackages, except `com.modcron.node.internal`.** A plugin is trusted Java (it runs with the server's full rights) and can reach the engine's classes (`com.modcron.engine`) and `com.modcron.node.internal` (public in the jar only for the engine's sake), but either may change in any release, and a plugin that uses them may then stop loading. The server reads a plugin's own classes when it loads it (every class under the same root as its node and service types, the first two parts of their packages such as `com/acme/`; every class of a source plugin), finding classes it uses, types in its signatures and class names in its strings, and lists each such use as a warning: in its `GET /plugins` entry (`warnings`) and as a `plugin-problem` event, at install and at every start. It still loads.

### Palette categories

`@NodeType(category = "...")` puts a node type in a palette category. A plugin labels its own categories with `@NodeCategory(id = "whatsapp", label = "WhatsApp (GOWA)")`, declared once per plugin on any class in it (`package-info.java` or its service type are the natural places); repeat it for several. Label only: no icon, no order. The id is `[a-z0-9][a-z0-9_-]*` (up to 60), the label plain text of 1 to 60 characters with no control characters; a jar breaking that is refused at install. The built-in categories (`triggers`, `logic`, `code`, `flow-control`, `stores`, `output`, `general`) are labelled by the server and a plugin cannot relabel them. A category nobody labels gets a label made from its id (`microsoft-365` → Microsoft 365). When two plugins label one id, the one loaded first keeps it and the other gets a warning, not a refusal. The annotation processor indexes the classes and packages that carry it, so the engine and the server's install checks find it without loading anything else (on a package: `@NodeCategory(...) package com.example.nodes;` in `package-info.java`). `GET /node-categories` lists them.

### The plugin descriptor and the Node API version

A jar describes itself with manifest entries, written by its build from the pom (how: see the example in `example/` and the pom of any published Modcron plugin): `Modcron-Plugin-Id`, `Modcron-Plugin-Name`, `Modcron-Plugin-Version`, `Modcron-Plugin-Repository` (`owner/repo` on GitHub, optional) and, for jars built before the Node API's processor recorded it, `Modcron-Node-API-Version`. Servers read them without loading a class; a jar without them still loads, with no plugin version and no updates. A server that has a plugin from a GitHub repository finds a newer GitHub release of it by itself within about a day (each plugin is checked at most once a day, to stay inside GitHub's rate limit), or at once when its owner asks it to look (server-api.md, "Updates").

**The Node API version a plugin was built for is recorded by the Node API itself.** The annotation processor (above) writes `META-INF/modcron/node-api-version` into the jar: one line, the version of the Node API jar it compiled against. A server takes that, not a number typed in the plugin's build; the manifest's `Modcron-Node-API-Version` counts only for a jar that has no such file (one built before 0.4), and a jar with the file needs no manifest entry.

**The Node API has its own version**, apart from Modcron's (since 0.4): this project's version (`pom.xml`), in `META-INF/modcron/node-api.properties` of the Node API jar (`version`) and in a server's `GET /server` `nodeApiVersion`. **An addition to the Node API's public surface raises its minor version; a removal or change raises its major version**, measured from the last release (the version `main` carries): one bump per release, not one per addition. The first addition on `next` after a release raises the minor above `main`'s; later additions before the next release need no second bump, only the surface recorded again; a member added on `next` since the release may be taken out again freely (it was never published). Before 1.0 a removal may ride a minor bump only when no released plugin of ours used it, it is listed in `modcron-node-api/src/test/resources/node-api-removed-before-1.0.txt` for that version and the release notes name it; from 1.0 a removal or change is always a major version. The public surface is every public class of `com.modcron.node` and its subpackages but `internal`, with its public and protected members; `NodeApiSurfaceTest` (in modcron-node-api) keeps it, recorded with its version in `node-api-surface.txt`; it reads the published one from `origin/main` with git and, when the surface changed, says which to do: raise the version (naming it), or only record the surface again (`-Dnode-api.record=true`).

**The promise to plugin authors:** a server runs a plugin built for the same major Node API version as its own and a minor version that is not newer; the patch version does not matter. A server with Node API 0.4.x runs plugins built for 0.0 to 0.4; it refuses one built for 0.5 or 1.0. So within a major version, a minor release of the Node API only adds: what compiled against 1.2 keeps working on 1.3 and later 1.x servers. (0.4.0 removed one 0.3 method under the rule above, `NodeHost.connections(String, long, int)`, replaced by `NodeHost.connections()` and declared needs: it was in one pre-release image for a day and no plugin used it.)

### A plugin from one source file

A plugin can also be one Java source file (`Greeter.java`), compiled by the server exactly as a Native Function is: against this API, its Jackson and the JDK only, with no annotation processor needed. Every `@NodeType` and `@ServiceType` class in it, top-level or nested, is registered; the plugin is named after the file. Compile and load problems come back with line and column in the file. The engine side is `Plugins.installSource(by, fileName, source)` (returns `SourcePluginResult{plugin, problems}`) and, at start, `EngineBuilder.sourcePlugin(fileName, source)`; the compiled form is kept through the `CompiledCodeRepository`, so a runtime without a compiler can start it. Uploading the same name again replaces it, as a jar does; it is removed like a jar. A plugin (jar or source) cannot take over a node type or service type id that comes from elsewhere (a core node, a directly registered type or another plugin): installing it is refused with a conflict naming them. At start, when two jars in the plugins folder claim one id, the first by file name keeps it and the other's type is not loaded (a `plugin-problem` event says so); an id taken by a core or directly registered type is never taken over. Refused when Native Functions are switched off.

## Paths

`com.modcron.node.Path` implements [paths.md](paths.md) for node types: `Path.parse(text)`, `read(message)`, `write(message, value)`, `Path.render(template, message)` for `{{path}}` in text, `Path.renderUrl(template, message)` for URL fields (values percent-encoded in the path, query and fragment, `{{{path}}}` inserted as it is, `{{path}}` refused before the path; see [paths.md](paths.md#templates-in-urls)) with `Path.checkUrlTemplate(text)` for validation, `Path.renderUrlPath` / `Path.checkUrlPathTemplate` for a path-only URL field whose node type adds the base address, and `Path.templatePaths(text)` (both forms) for validation.

## Building configs in code

`com.modcron.node.Configs` builds a config record the way the engine binds a node's config, so tests and nodes that make inner nodes never write config as a JSON string and never repeat a default in code:

```java
C Configs.defaults(Class<C> type);                       // every field at its @Field default
C Configs.build(Class<C> type, Map<String, ?> values);   // given values, the rest at their defaults
C Configs.fromJson(Class<C> type, JsonNode config);      // exactly as the engine binds node config
public static final class ConfigError extends IllegalArgumentException { String field(); }
static void Configs.forgetTypes();                       // for the engine only: see below
```

Values may be JSON nodes, strings, numbers, booleans, enums, `Duration`s, lists, maps or records. Groups (nested records) are filled with their own defaults; rows get each row's defaults; durations may be `"30s"`, `"5m"`, a number of seconds or ISO-8601. A value that does not fit throws `ConfigError`, naming the field where it can (`server.timeout`).

`Configs` remembers how to bind each record type it has seen, which holds those classes and their plugin's class loader. The engine calls `forgetTypes()` whenever it replaces or removes a plugin, so the old plugin version's classes can be freed. It is public only because the engine is another module: it is not part of the contract with plugins, a plugin has no reason to call it, and calling it only costs a re-read of the types on their next use. It may move out of the Node API.

## Testing a node type

> **Not available outside Modcron yet.** The harness below (`modcron-node-testing`) runs your node in a real Modcron
> engine, and that engine is not published for plugin authors yet. Until it is, test your node's own logic with plain
> unit tests, and the whole node on a running server. This section describes the harness as Modcron's own plugins use it.

**`com.modcron.testing.NodeHarness`** (artifact `com.modcron:modcron-node-testing`, test scope) runs one node type in a real engine: scripted input messages, every output and the error output collected, a clock that moves only when the test says so, and fake HTTP, schedule and WebSocket sources. It works for processing nodes, including ones that wait, and for triggers.

```java
try (NodeHarness h = NodeHarness.of(Batch.class)
        .config(Map.of("size", 2))            // or config(json), config(record); defaults fill the rest
        .secret("token", "s3cret").variable("region", "eu")
        .startingAt(Instant.parse("2026-03-01T08:00:00Z"))
        .timeZone("Europe/London")            // the server's default time zone; default UTC
        .start()) {                           // fails with the draft problems if the config does not pass
    h.send("1"); h.send(payload, Set.of("tag"), 0);      // into the node's inbox
    h.send(h.message("{}").withAttachment("photo", "image/jpeg", bytes));  // a whole message, built with the Node API
    Message out = h.next("out");              // waits up to 10 s; h.nextError(), h.poll(output, timeout)
    h.expectNothing(Duration.ofMillis(100));  // nothing leaves any output meanwhile
    h.received("out");                        // everything so far
    h.advance(Duration.ofMinutes(2));         // moves the clock; interval and cron schedules run as they fall due
    h.stepClock(Duration.ofMinutes(-5));      // steps the wall clock alone, as NTP does; no time passes
    h.runCronSchedules();                     // runs every cron schedule once, now, as if it fell due
    h.restart();                              // a trigger stops and starts again, keeping node context, as at a server restart
    List<CreatedMessage> made = h.trigger();  // trigger by hand (a Triggerable trigger); h.trigger("{...}"), h.trigger(payload, tags, priority)
    HttpReply r = h.http("POST", "/orders", "{}");       // to the node's listener; unknown path: 404
    TestWebSocket ws = h.webSocket("/chat");  // ws.sendFromClient("hi"), ws.receivedTexts()
    h.awaitHandled(3);                        // 3 handled and everything they sent collected in received()
    h.disable(); h.enable();                  // a disabled trigger's HTTP paths answer 503; enable() waits until it listens
    h.context(Context.Level.NODE); h.log(); h.logLines(); h.report(); h.perform("pause");
    h.store("hits").put("home", IntNode.valueOf(41));   // a store as the node sees it, to fill or read (Node API 0.11)
    h.refuseStore("hits", StoreRefused.Reason.FULL); // FULL, VALUE_REFUSED, VERSION_CONFLICT or UNAVAILABLE, until h.stopRefusingStore("hits")
    Alarm a = h.alarm();                      // the node's alarm now (text, since), or null; h.awaitAlarm() waits up to 10 s for one
    h.alarmHistory();                         // its node-alarm and node-alarm-ended events, oldest first
}
```

**Simulated.** `NodeHarness.of(...).simulating(true)` makes `host.simulating()` true, as in simulate, so a test checks what the node does less then (one try, a preview); only the answer changes, and the node runs in the engine as usual (its calls are made, its files written). `NodeTester` simulates, so it is true there too.

**File areas.** `NodeHarness.of(...).fileArea("files", tempFolder)` gives the node a file area, as the server setting `modcron.files.areas.<name>.path` does: `host.files()` reaches it and the draft check accepts a `FILE` field naming it (no free-space floor is kept). Give an existing folder, such as a temporary folder of the test. Without one the node has no areas, as a server run from the jar. `NodeHarness.Builder.filesAnyPath(ownData)` allows any path, as `modcron.files.allow-any-path` does: `files().file(value)` then also takes a whole path from the root, and `ownData` (a temporary folder) stands for the server's own data directory, refused as on a server.

**Services.** A node that uses services gets them as on a server: `.service("mail", new Microsoft365(...))` gives the service by name as its record (a class with `@ServiceType`; its secret fields reach the node as they would from the secrets store, and are blanked in log lines). `.accessToken("mail", "token")`, `.accessToken("mail", () -> next())` (asked each time), `.accessTokenFails("mail", "provider down")` and `.accessTokenNeedsSigningIn("mail")` decide what `host.accessToken` does: `accessTokenFails` is the engine's plain `NodeError` ("Service 'mail' is not signed in: provider down"), as for a refresh that could not reach the provider; `accessTokenNeedsSigningIn` is the engine's `NeedsSigningIn`, and `host.service` of that service throws it too if its type has `@OAuth`. The same methods on the harness (`h.accessToken(...)`, `h.accessTokenFails(...)`, `h.accessTokenNeedsSigningIn(...)`) change it while the test runs; `TestServices` has them as well. Asking for a service of another type, or one not given, is the engine's own `NodeError`. `start()` returns once a trigger listens (its `start` has returned), so what it registers is there at once; a trigger that fails to start makes `start()` throw with its log.

The schedules run on the engine's own scheduler, on the harness's clock and a fake monotonic timer, so they behave as on a server, daylight saving and clock steps included. The clock drives timestamps, `arrivedAt`, `host.now()`, `ScheduledRun` times and all schedules: a node that keeps its deadlines with `host.now()` sees them pass as the test calls `h.advance`, and `h.now()` reads the same clock. **`h.advance(d)` also releases the timed waits that fall due:** a message handed back with `Outputs.notYet(message, recallAfter)` is offered again once `recallAfter` has passed, a handler in `sleep(time)` goes on, and `awaitNext(limit)` returns null, with no other message needed to wake them. A timed wait ends once the real time since it began plus the time advanced since then reaches it, so it can also end on real time alone; advancing counts only for waits already begun (send, then let the handler reach its wait, for example with `h.expectNothing`, before advancing). The release happens on the node's own thread, shortly after `advance` returns: look for it with `h.next`. The time limit per message stays on real time. On a server none of this applies: the waits run on real, monotonic time, whatever the engine's clock says. Outbound WebSocket connections (`webSocket().connect`) are not faked.

**`NodeTester`** (artifact `modcron-engine`) is the quick one-message check: it runs one node type once on one message, without a server:

```java
SimulationResult r = NodeTester.run(Change.class, "{\"set\": [...]}", "{\"x\": 1}");
r.outputs();   // [{output, message}]; r.error(), r.crashed(), r.logLines()
```

It builds a throwaway engine, simulates (unsafe node types are confirmed), and shuts it down. `host.now()` there reads the engine's clock (real time, unless a `SetUp` gives the `EngineBuilder` another `clock`), the same one that stamps the message's `arrivedAt`. With services: `NodeTester.of(SendMail.class).setUp(new TestServices().service("mail", account).accessToken("mail", "t")).run(config, payload)`. `TestServices` is in `modcron-node-testing` (`com.modcron.testing`); the engine has only the `NodeTester.SetUp` hook it plugs into.

## Changes in 0.3.0

- **Workers** (Node API 0.6): a processing node may run as several workers, each its own instance; `@NodeType(oneWorker = true)` for a type that must not (see Workers). `NodeHarness.Builder.workers(n)`.
- **Sockets** (Node API 0.6): a port of a node's own (`"5140/tcp"`) where the operator allows it; `SocketOptions` and `listen(socket, framing, options, handler)`; `accept(socket, options, handler)` for a node with its own protocol server (`ConnectionHandler`, `AcceptedConnection`); `SocketPeer.close()`; `@Field(protocol)` for SOCKET fields; a frame cap per socket (`max-frame-bytes`, default 64 KiB, was 1 MiB) charged with each connection.
- **Working memory, `share()`** (Node API 0.6): the working memory's bytes, for words naming the limit.

- **File areas:** `host.files()`, `Files`, `FileRef`, `WriteMode`, `FilePage` and the field kind `FILE` (see Files). Simulate changes no files and says so with `NotWhenSimulating`; `NodeHarness.Builder.fileArea(name, folder)` gives a test a file area. Working memory with `host.memory()` (`NodeMemory`, `MemoryLease`, `MemoryEstimate`; `Message.withAttachment(Attachment)` without a copy; see Working memory). Listening on the operator's named sockets with `host.sockets()` (`SocketSource`, `SocketHandler`, `SocketPeer`, the field kind `SOCKET`; see Listening on a socket). TCP and UDP through `host.network()` (`Network`, `TcpConnection`, `TcpOptions`, `Framing`, `ConnectionNeed.tcp`; see Network). A plugin keeps its own data with `host.pluginData()` (see A plugin's own data; `NodeHarness.Builder.pluginData(folder)` in tests). A trigger watches a folder with `host.fileWatch()` (`FileWatchSource`, `WatchOptions`, `FileChange`).

- **Connections a node keeps**: a node type says which long-lived connections a node of a config holds, `connections(C config, ServiceView services)` returning `List<ConnectionNeed>` (`services.service(name, type)` reads a service the config names as `host.service` would at start, from the configuration being deployed; null for one that is missing or of another type, never an exception) (`record ConnectionNeed(String key, String what, long bytes, int platformThreads)`: `key` opaque, never shown and never a secret, a hash of what identifies the connection, such as an MQTT broker's settings, not a name the config gives it; `what` a word, `"mqtt"` or the plugin's own; `bytes` what it holds open, measured; `platformThreads` what its client runs). **What it declares is what it opens**: before connecting, `host.connections().open(need)` with one of those needs gives a `ConnectionLease` (`take(bytes)` / `give(bytes)` for what it holds beyond the opening cost, `close()` whenever the connection is not open: a drop, a failed connect, `stop()`). `capacity()` (since 0.23) is the most bytes `take` could ever give this connection, with nothing else open; -1 when not known: more than this never fits, up to this `false` from `take` means not now; it can change with a deploy, so ask when it is needed. `give` and `close` do not block and run no node code on the calling thread, so a node may call them while it holds its own locks. Nodes that open needs of the same `what` and `key` share one place, server-wide (one MQTT client for several nodes). The server's `connections` share holds them with its WebSockets and live streams; when it has no room `open` throws **`ConnectionsFull`** (in words, naming `modcron.connections.memory` or `modcron.connections.threads`), which a node treats as a refusal by the server: it raises its alarm, waits and tries again, never a crash; the server's `connections` alarm counts such nodes. A deploy adds up the enabled nodes' needs, each key once, and warns in one line (counts and sizes, no names) when they will not fit; it never refuses. An outbound WebSocket a node connects (`ConnectionNeed.outboundWebSocket(tls)`, 100 KB, 140 over wss, one per node) is declared but not opened: the engine charges it when it connects. In `NodeHarness` an `open` of a need the type does not declare for its config throws, so the plugin's own test fails in words.

- **`@Field(notCopiedOnDuplicate = true)`** in a service type's settings: a value two services must not share, such as an MQTT client id (two connections with one id push each other off the broker). Duplicating a service (`POST /draft/services/{scope}/{name}/duplicate`) leaves it empty and its answer lists it in `cleared`. The catalogue shows it as `notCopiedOnDuplicate`.

- **WebSocket sends never wait on a slow client**: a frame to a server connection, or to a connection made out with `connect`, is queued and goes out in order; a client that does not read what is sent to it is closed (1013) once more than one largest message waits for it, without holding up the others. `WebSocketSender.broadcast(path, …)` returns `Broadcast(queued, dropped)`; a dropped connection is a line in the node's log. `sendToAll` returns the number queued.

- **A disabled trigger is stopped**: `stop()` is called on disable and `start()` again on enable; its paths answer "unavailable" meanwhile, its context is kept, and its schedules start at their next time. See "Triggers".
- **`WebSocketConnection.close(code, reason)`**: closes with a close code (1000, 1013, 3000–4999) and a reason the other end sees, cut to 123 UTF-8 bytes; a default, so plugins built before still compile. See "WebSocket". And the engine counts a trigger's refused emits in the node's status (`refused`).
- **`NodeHost.now()`** (so `TriggerHost` too): the engine's clock, the same one that stamps `arrivedAt`. Use it for every deadline and every comparison with message times. It is abstract: a hand-written test host must implement it (one line, for example from a `Clock` field).
- **`NodeHost.alarm(text)` and `NodeHost.clearAlarm()`** (so `TriggerHost` too): a node raises, replaces and ends its alarm, saying it is in trouble but still trying; see "Alarms". Both are abstract: a hand-written test host must implement them (they may do nothing, or record the text). `NodeHarness` has `alarm()`, `awaitAlarm()` and `alarmHistory()`; simulate only logs what it would do. The Server API lists node alarms in `GET /alarms` with `kind` `node`.
- **`NeedsSigningIn`** (a `NodeError` with `service()`): `host.accessToken` throws it when the service exists but has no valid sign-in, and `host.service` throws it for a type with `@OAuth` that is not signed in. Other failures stay plain `NodeError`s, with the words they had. Plugins test it with `instanceof`, never by the words. Testing: `accessTokenNeedsSigningIn(name)` on `NodeHarness` (builder and running) and `TestServices`. The engine's SPI has `ServiceCredentials.NeedsSigningIn` for a server to say so.
- **A crashed trigger waits longer before it starts again:** 1 s, 30 s, then 5 minutes, and its fourth crash in a row makes it hard failed (it was 1 s, 2 s and hard failed at the third). The count starts again after a successful emit or 10 minutes without a crash. Each crash writes a `node-crashed` event saying when the next start is; a failed `start` says "its start failed". Processing nodes are unchanged. See "Triggers".
- **A trigger by hand is bounded and ends with its listener:** past the node's time limit per message it is interrupted (504 `timed-out`); a reset, crash or deploy interrupts it, and `emit` from a stopped listener throws `TriggerDisabled`. See "Trigger by hand".
- **A replaced instance's changes are refused:** context changes, `alarm`/`clearAlarm`, schedule registration and `emit` from an instance the engine has stopped or replaced throw `TriggerDisabled` (triggers) or `WaitCancelled` (processing nodes); reads still answer, and the instance's own `stop` is exempt. See "The host".
- **`arrivedAt` is stamped by the engine's clock**, not by the system clock, so it agrees with `host.now()`, also under `NodeHarness`.
- **`Message.arrivalSeq()` and `WaitingMessage.arrivalSeq`**: the place in the inbox's arrival order, to break a tie of equal `arrivedAt`; see "Arrival order". `WaitingMessage` has one constructor, with `arrivalSeq` after `arrivedAt`: a hand-written test host passes it (0 if it has no meaning there).
- **"Not yet": an arrival no longer recalls handed-back messages**. The new message is offered and its handler call sees every handed-back message in `inbox()` and can `take` it; a handed-back message is offered again only at its recall time, or to a new instance. A node type that handed back with `recallAfter` null and relied on being offered again when anything arrived must now look through `inbox()` when it is offered the arrival (as Join does), or name a recall time (as Delay does). One arrival costs one handler call however many are handed back.
- **`NodeHarness.advance`** releases the timed waits that fall due ("not yet" recall times, `sleep`, `awaitNext` limits); see "Testing a node type".
- **Templates in URL fields:** `Path.renderUrl` (a whole address) and `Path.renderUrlPath` (a path, query and fragment for a node that adds its own base address), with `Path.checkUrlTemplate` and `Path.checkUrlPathTemplate` for a node type's validation. A value put in with `{{path}}` is percent-encoded; a field that is one whole placeholder, and `{{{path}}}`, are put in as they are; a `{{path}}` in the scheme or host is refused. `Path.render` and `Path.templatePaths` understand `{{{path}}}` too (there it means the same as `{{path}}`). A node type that sends credentials must still check that the final address is on its own base's scheme, host and port. See `paths.md`, "Templates in URLs".
- **`@NodeCategory(id, label)`**: a plugin labels its own palette categories, once per plugin, on a type or a package. The built-in categories cannot be relabelled.
- **`@NodeType(summary)` and `@ServiceType(summary)`** (since 0.13): one or two sentences, at most 160 characters, for a person choosing a type: what it does, nothing else. The palette, the top of a node's help and the plugin catalogue show it; empty, they show the first sentence of the description. See "Writing the description".
- **`@NodeType(outputsNote)`**: one sentence on how the outputs of a node type with dynamic outputs come about, shown in the catalogue. The catalogue's `outputs` for such a type are those of its default config.
- **Testing:** `NodeHarness` and `NodeTester` supply services and access tokens (`service`, `accessToken`, `accessTokenFails`, `TestServices`); `message(...)` builds a message with attachments, tags and a priority for `send(Message)`; `disable()` and `enable()` for triggers; `start()` returns once every trigger is listening; `awaitHandled` returns once everything those messages sent has been collected.
- **The version rule:** a plugin's descriptor names the Node API version it was built for, and a server loads it only if the major version is its own and the minor is no newer. 0.3 plugins do not load on a 0.2 server.
- **A node's `handled` count** now rises after its results are sent, not before.
- **Trigger by hand: `Triggerable`.** A trigger type opts in to being triggered by hand (the UI's button, `POST /nodes/{nodeId}/trigger`) with `Triggerable.trigger(host, payload)`; the default emits the payload, as Manual does. See "Trigger by hand". It replaces the engine's marker interface `com.modcron.engine.Fireable`, which is gone: a trigger type that implemented it implements `Triggerable` instead and overrides nothing. The Server API call was `fire` and is now `trigger`, with no alias; "fire" is no longer a Modcron word.
- **`AlreadyBeingTriggered`** (a `NodeError`): thrown by a `trigger` whose run would overlap one under way, such as a poll; the caller gets 409 "It is already being triggered".
- **The `triggerable` catalogue flag:** every node type in `GET /node-types` (full and summary) says whether it can be triggered by hand.
- **`triggeredByHand` on messages:** a message whose trace began with a trigger by hand is marked so in the Server API (inbox, recent messages, message debug data), as `replay` marks a replay; absent, so false, in messages logged before 0.3.0. Not on the Node API's `Message`.
- **`ScheduledRun.firedAt` is now `ScheduledRun.startedAt`** (when the run started, next to `scheduledAt`). A trigger that reads it must be rebuilt. The Schedule node's payload field is renamed the same way: `startedAt` instead of `firedAt`; a flow that reads `payload.firedAt` must read `payload.startedAt`.
- **Testing:** `NodeHarness.trigger()` (and `trigger(payloadJson)`, `trigger(payload, tags, priority)`) triggers the node under test by hand and returns the messages it emitted, as `List<CreatedMessage>`; `NodeHarness.fireCronSchedules()` is now `runCronSchedules()`.

- **Using what is not the contract is shown:** a plugin whose classes use `com.modcron.engine` or `com.modcron.node.internal` loads with a warning (see "Packaging").
- **`Configs.forgetTypes()`**: for the engine only, which calls it when a plugin is replaced or removed; not part of the contract with plugins (a plugin has no reason to call it; calling it only costs a re-read of types), and it may move out of the Node API. Before, every replaced plugin version's class loader stayed reachable from the config binding caches until the server stopped.
- **Schedules:** `ScheduleSource.every(interval, lastRun, tick)` counts from a trigger's last run, and `ScheduleSource.cron(expression, zone, lastRun, runMissed, tick)` never runs at or before the last run and can run a missed one at start; both are default methods. **On a hand-written test host that does not override them, they throw** `UnsupportedOperationException` ("This host cannot count from a last run") when `lastRun` is not null, and with a null `lastRun` call the old two-argument and three-argument methods (`runMissed` then has nothing to run). The Schedule node passes the last run it kept, so from its second start on such a host needs them; `NodeHarness` has them. A null `zone` is now the server's default time zone (`modcron.time-zone`, default UTC), no longer the JVM's (see the upgrade note below). Cron schedules check the wall clock at least once a minute and follow cron's rule for daylight saving (see "The scheduler"). The engine parses cron expressions itself (no Spring), with the same expressions as before; [cron.md](cron.md) lists exactly what it accepts, and the one deliberate difference from Spring: `nW` (and `L-n`) never leave their month, where Spring skips the month. The SPI's `Scheduler` takes `lastRun` (and `runMissed`) and has `timeZone()`; `com.modcron.engine.schedule.ClockScheduler` is the one implementation, used by the server and the harness.
- **`Cron.check(expression)`**: what is wrong with a cron expression, in plain words (empty if fine), for a node type's `validate`. It is the scheduler's own parser, which moved into the Node API (`com.modcron.node.internal.CronSchedule`, not part of the API) so both run the same code. It refuses an expression that can never run (`0 0 30 2 *`, `0 0 1 * 1#2`), and so does the scheduler when a trigger registers one; before, it was accepted and silently never ran. Ticks due at once from inside a trigger's `start` wait until it has returned. The engine SPI's `Scheduler.checkCron` is gone.
- **A clock corrected by more than three hours** (the clock is that far behind a cron schedule's last run): the schedule goes on from the corrected time, so the scheduled times in between run again; the engine writes the event `clock-corrected` once, naming them. The SPI's `Scheduler.cron` has a form with a `clockCorrected` callback for this (default: none).
- **`NodeHost.timeZone()`** (also on `TriggerHost`): the server's time zone, from `modcron.time-zone`; `NodeHarness.Builder.timeZone(ZoneId)` is the same as the String form.
- **Testing:** `NodeHarness.advance` runs cron schedules at their times too (it ran only intervals); `Builder.timeZone(zone)` sets the server's default time zone; `stepClock(d)` steps the wall clock alone; `restart()` stops and starts the trigger under test, keeping node context.

**Upgrade note: a cron schedule with no time zone now runs in UTC.** Before 0.3.0 a null zone (a Schedule node whose
"Time zone" is empty) meant the JVM's zone, which is usually the machine's local time; now it means the server's default
time zone, `modcron.time-zone`, which is UTC unless set. On a machine whose local time is not UTC such a schedule runs at
a different hour after the upgrade (`0 9 * * *` at 09:00 UTC, not 09:00 local), and no longer follows local daylight
saving. **To keep the old behaviour, set `modcron.time-zone` to your local zone** (`--modcron.time-zone=Europe/London`,
which `./run.sh` passes on too), or give each such node its time zone. `GET /server` shows the zone in use as `timeZone`. Interval schedules and nodes with a time zone of their own are not affected.

Unchanged since 0.2.0 but easy to take for new: `@Field(pathField, methodField, webSocket)` on a listener field (the catalogue now also shows `webSocket`).
