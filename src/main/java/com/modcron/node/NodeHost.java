// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import tools.jackson.databind.node.JsonNodeFactory;

/**
 * The handle a node receives from the engine.
 *
 * <p>A node's calls may run on different threads (the engine's, and for a processing node a thread
 * of its own it may move to between messages): keep no thread-bound state (a {@code ThreadLocal},
 * an entered script context, a thread kept from {@code start}) from one call to the next.
 */
public interface NodeHost<C extends Record> {
  /** The node config. */
  C config();

  /** Who this node is. */
  NodeInfo node();

  /**
   * The engine's clock, the same one that stamps {@code arrivedAt}. Use it for every comparison
   * with message times and for every deadline.
   */
  Instant now();

  /**
   * The server's time zone: the setting {@code modcron.time-zone} (UTC unless the operator set it),
   * the zone a Schedule's cron runs in when it names none, shown by the Server API and the UI. A
   * node that reads a local time with no zone of its own should read it here, and say so. It does
   * not follow the JVM's default zone, which nothing sets. Default UTC, for a hand-written test
   * host.
   */
  default java.time.ZoneId timeZone() {
    return java.time.ZoneId.of("UTC");
  }

  /**
   * Whether this node is being simulated (since Node API 0.5): run on one message to show what it
   * would do, with nothing delivered onward. A node may use it to do <b>less</b> (one try, no
   * waiting, a preview of what it would send); it must never use it to do something a real run
   * wouldn't, or the preview stops being a preview. False on a running node, true in simulate (and
   * {@code NodeTester}); {@code NodeHarness.Builder.simulating(true)} sets it in a test. Default
   * false, for a hand-written test host.
   */
  default boolean simulating() {
    return false;
  }

  /**
   * The server's location: the setting {@code modcron.location} (since Node API 0.5), for a node
   * that needs a place and has none of its own, such as a Schedule following sunrise and sunset.
   * Empty when the operator has not set one (and on hosts from before 0.5).
   */
  default java.util.Optional<GeoPoint> location() {
    return java.util.Optional.empty();
  }

  /**
   * This server's id, as each hop its nodes make carries it ({@link Hop#serverId()}): made once in
   * its data folder and kept with it, for a peer to know it by (since Node API 0.10). Null on a
   * host from before.
   */
  default String serverId() {
    return null;
  }

  /**
   * This server's name as set now ({@code modcron.server-name}), as each hop made now carries it
   * (since Node API 0.10). Null on a host from before.
   */
  default String serverName() {
    return null;
  }

  /** The node log. Lines are labelled by the engine. */
  Logger log();

  /**
   * Raises this node's alarm: the node is in trouble but still trying, such as a trigger that
   * cannot reach its service. A node has at most one alarm; while it is raised, this replaces its
   * text. The text is plain words for the operator, up to 200 characters (longer is cut short), for
   * example "Has not reached Microsoft Graph since 01:02; still retrying." No secrets, tokens,
   * payload contents or personal data: the text is shown to operators and written to the event log;
   * Monitor keys see only that there is an alarm and since when. Not a failure: the node's status
   * and counts are untouched. The engine ends it when the node stops for any reason (deploy, reset,
   * disable, crash, shutdown). Ignored while the node is disabled, hard failed or stopping.
   *
   * @throws IllegalArgumentException if the text is null or blank
   */
  void alarm(String text);

  /** Ends this node's alarm. Does nothing if none is raised. */
  void clearAlarm();

  /**
   * One short line this node says about itself now ("ignored 12 while a stream was open"), shown
   * beside its counts in Operate and Monitor and in the node's status; null or blank clears it. Not
   * an alarm: nothing is wrong, and no event is written. At most 120 characters (a longer one is cut
   * with "…"), known secret values blanked; the latest wins, and it is shown at the status's own
   * pace (about once a second), so a node may call it as often as it likes. The engine's own words
   * about the node ("waiting for room in 'orders'") are shown in its place while they apply. Kept
   * in memory only: cleared when the node is stopped, reset, restarted after a crash or deployed
   * anew. A Monitor key sees the engine's words, not the node's. An engine without status lines
   * ignores it. Since Node API 0.10.
   */
  default void statusText(String text) {}

  /**
   * Says how a service this node uses is doing as a whole (since Node API 0.13): {@link
   * ServiceHealth#ERROR} when it does not work at all, {@link ServiceHealth#WARNING} when it works
   * worse than it should, {@link ServiceHealth#OK} once it works again. Shown with the service
   * (Settings › Services, {@code GET /services/status}), on each node that names it, and while any
   * service is in ERROR as one alarm; an event is written only when the level changes, so call it
   * as often as you learn something.
   *
   * <p>Only for the <b>service's</b> failures, never one call's: the sign-in or the API key is
   * refused, the host cannot be reached, its certificate is not trusted. A 404 for one item, one
   * mailbox you may not read or one bad request is the message's error, not the service's.
   *
   * <p>What nodes say and what the engine says about the service's sign-in are kept apart, and the
   * worse is shown: a node's OK does not clear what the engine said (such as "not signed in"), nor
   * does the engine's (a token) clear what a node said; any node naming the service may clear what
   * nodes said. A completed sign-in (since 0.14) clears both: a node whose cause remains says so
   * again at its next call.
   *
   * <p>{@code words}: one line, at most 300 characters (longer is cut with "…"), never a secret
   * (known secret values are blanked). The same level with new words keeps the time it began.
   * Ignored in a test run (simulate) and by an engine without service status.
   *
   * @param service the service's name, as one of this node's {@link FieldKind#SERVICE} fields names
   *     it
   * @throws IllegalArgumentException when no SERVICE field of this node names {@code service}
   */
  default void serviceStatus(String service, ServiceHealth health, String words) {}

  /** The context at one level. */
  Context context(Context.Level level);

  /** A namespace variable, or null. */
  String variable(String name);

  /** A secret's value (namespace secret, then server secret), or null. */
  String secret(String name);

  /** A read-only view of this node's outputs and their targets, for Load Balancer style nodes. */
  List<OutputInfo> outputs();

  /**
   * The node's stream outputs, as {@link #outputs()} gives its message outputs: each with whether
   * it is wired and to whom, current across deploys. A node that pays for what it streams can skip
   * the call when nothing is connected. In Simulate every stream output counts as wired. An engine
   * that does not list stream outputs gives an empty list: treat an output missing from the list as
   * wired. For a stream target, {@link TargetInfo#inboxDepth()} is null (a stream input has no
   * inbox) and {@link TargetInfo#accepting()} is false while the node there is disabled or failed.
   * Since Node API 0.8.
   */
  default List<OutputInfo> streamOutputs() {
    return List.of();
  }

  /**
   * Answers the HTTP request this message came from.
   *
   * @throws NodeError if the message carries no request, or it was already answered or timed out
   */
  void reply(Message message, HttpReply reply) throws NodeError;

  /**
   * A service's settings, with its secret fields filled in: the namespace's service of that name,
   * else the server's.
   *
   * @throws NodeError if there is no such service, or it is not of that type
   */
  default <S extends Record> S service(String name, Class<S> type) throws NodeError {
    throw new UnsupportedOperationException("This host offers no services");
  }

  /**
   * The triggers of a type this node may hand a whole message to with {@link Member#call} (since
   * Node API 0.10): the deployed nodes of that type, which must be {@link Served}, in this node's
   * namespace, and those of other namespaces whose config field {@code fromOtherNamespaces} is true
   * (as a Link In is opened). A snapshot, as an endpoint's {@link Members}; disabled ones flagged.
   * Empty for a type that is not {@code Served} or has none.
   */
  default Members callables(String typeId) {
    throw new UnsupportedOperationException("This host offers no callables");
  }

  /**
   * Answers the caller this message carries, mid-flow, as HTTP Response answers its request (since
   * Node API 0.10): the newest caller the message descends from (an Agent's tool call, an MCP
   * Tool's caller, a Bridge In's), held by a trigger with {@link TriggerHost#emitHeld} or {@link
   * Member#call}; inside a tool's flow, the tool's call, never an older one further out. The first
   * answer wins: a later one, and one for a caller that timed out or went away, returns false and
   * is not sent. A reply connector of the holding trigger answers the same way.
   *
   * @param error true when the answer is an error: the caller gets the message with its error
   *     record (one in this node's name, if it has none)
   * @return true if a caller waited and was answered
   */
  default boolean answerCall(Message reply, boolean error) throws NodeError {
    throw new UnsupportedOperationException("This host answers no callers");
  }

  /**
   * The running instance of a service this node names: its {@link ServiceLink} or its {@link
   * ServiceEndpoint}, whichever the service runs (since Node API 0.10). Same plugin, same classes:
   * call it directly, from any thread; it is the instance's own business to be safe for that. Ask
   * again for each message rather than keeping it: a change of the service's settings starts a new
   * instance. Never call its lifecycle methods ({@code start}, {@code stop}, {@code handle}, {@code
   * webSocket}, {@code state}): the engine does; call only what the plugin gives it for its nodes.
   *
   * @param name the service's name, as the node's service field gives it
   * @param type the instance's class or an interface it implements
   * @throws MemberGone in words when the service runs no instance now (starting, failed, stopped):
   *     hand the message back ({@code notYet}) or fail it, never wait here
   * @throws NodeError if there is no such service, this node does not name it, or its instance is
   *     not a {@code type}
   */
  default <T> T serviceInstance(String name, Class<T> type) throws NodeError {
    throw new UnsupportedOperationException("This host offers no service instances");
  }

  /**
   * A current access token for a service whose type signs in with {@link OAuth}. The server
   * refreshes it when needed.
   *
   * @throws NodeError if there is no such service, it does not sign in, or it is not signed in
   */
  default String accessToken(String serviceName) throws NodeError {
    throw new UnsupportedOperationException("This host offers no services");
  }

  /**
   * Asks the server to renew the access token of a service that signs in with {@link OAuth}, for
   * when the provider refused the current one (an HTTP 401) (since Node API 0.9). The server
   * refreshes once with the stored refresh token; nodes asking at the same moment share that one
   * renewal; within about a minute of the service's last renewal the current token is given
   * instead, and the server's log says so once. Ask once per refused call, never in a loop, and not
   * for a refusal that is about permissions (an HTTP 403): a new token does not change those. Given
   * the same token, refused again, wait about a minute before asking again. On a server before Node
   * API 0.9 this is {@link #accessToken(String)}.
   *
   * @return the access token to use now
   * @throws NeedsSigningIn if the token cannot be renewed (no refresh token, or the provider
   *     refused it): someone must sign the service in again
   * @throws NodeError if there is no such service, it does not sign in, or the provider could not
   *     be reached (that may heal by itself)
   */
  default String renewAccessToken(String serviceName) throws NodeError {
    return accessToken(serviceName);
  }

  /**
   * Long-lived connections' places in the server's memory (since 0.3): before a node opens a
   * connection it keeps, such as an MQTT client, it opens the {@link ConnectionNeed} its type
   * declares in {@code connections(config)}, and closes the lease when the connection ends. The
   * server's connections share every such place with its WebSockets and live streams.
   */
  default NodeConnections connections() {
    throw new UnsupportedOperationException("This host offers no connection leases");
  }

  /** Sends to WebSocket connections in this node's namespace. */
  default WebSocketSender webSockets() {
    throw new UnsupportedOperationException("This host offers no WebSockets");
  }

  /**
   * Acts on other nodes.
   *
   * @throws IllegalStateException unless the node type declares {@code actsOnNodes = true}
   */
  NodeControl control();

  JsonNodeFactory json();

  /**
   * Inside {@code onMessage}: waits for this node's next message and takes it from the inbox (most
   * urgent priority first, then oldest), or returns null once the limit has passed. The handler is
   * then processing it as well as its input, and returns one {@link Outputs} for every message it
   * has taken. Time spent waiting does not count towards the time limit per message. A paused node
   * gets nothing until a release hands it exactly one message.
   *
   * @param limit how long to wait at most; zero or less only takes a message already waiting
   * @throws WaitCancelled if the engine ends the wait (reset, deploy, stop): let it propagate
   * @throws IllegalStateException outside {@code onMessage} of a processing node
   */
  default Message awaitNext(Duration limit) {
    throw new UnsupportedOperationException("This host cannot wait for messages");
  }

  /**
   * Inside {@code onMessage}: the messages waiting in this node's inbox, in the order they would be
   * handled, including those handed back as "not yet". A cheap read-only view: nothing is copied.
   *
   * @throws IllegalStateException outside {@code onMessage} of a processing node
   */
  default List<WaitingMessage> inbox() {
    throw new UnsupportedOperationException("This host has no inbox");
  }

  /**
   * Inside {@code onMessage}: takes one particular message from the inbox, whether it is offered or
   * handed back, even while the node is paused. The handler is then processing it, as with {@link
   * #awaitNext}.
   *
   * @return the message, or null if it is no longer waiting
   * @throws IllegalStateException outside {@code onMessage} of a processing node
   */
  default Message take(String messageId) {
    throw new UnsupportedOperationException("This host has no inbox");
  }

  /** As {@link #take(String)} for several: those still waiting, in inbox order. */
  default List<Message> take(java.util.Collection<String> messageIds) {
    throw new UnsupportedOperationException("This host has no inbox");
  }

  /** The least time {@link #wakeAfter} takes: 100 ms. */
  Duration MIN_WAKE = Duration.ofMillis(100);

  /**
   * A processing node asks to be woken (since Node API 0.9): after {@code after}, the engine calls
   * {@link ProcessNode#onWake} once, on one of the node's workers between messages (never while one
   * of its handlers runs, and ahead of messages waiting then), and sends its result as a handler's.
   * One wake per node: asking again replaces the one pending. May be asked from {@code start}
   * (count from the deploy), {@code onMessage} or {@code onWake}. The time stops while the node is
   * paused or disabled and goes on when it resumes; a stop, a redeploy, a reset or a restart ends
   * it ({@code start} asks again if it wants). Never in a simulation.
   *
   * <p>At least {@link #MIN_WAKE}: a node that asks again from {@code onWake} is a loop with no hop
   * limit (its messages are new), so it runs at most 10 times a second, the same bound as a Control
   * node's Trigger now.
   *
   * @throws IllegalArgumentException for less than {@link #MIN_WAKE}, in words
   */
  default void wakeAfter(Duration after) {
    throw new UnsupportedOperationException("This host cannot wake a node");
  }

  /** Ends the wake pending, if any (since Node API 0.9). */
  default void cancelWake() {
    throw new UnsupportedOperationException("This host cannot wake a node");
  }

  /**
   * A new message (since Node API 0.9): its own id and trace, no history, this payload; {@code
   * sources} named in {@link Message#sources()} without taking their trace (as a message a Control
   * node's Trigger now starts). For a node's result that is not the next step of a message, such as
   * what {@link ProcessNode#onWake} sends.
   */
  default Message newMessage(tools.jackson.databind.JsonNode payload, Message... sources) {
    throw new UnsupportedOperationException("This host cannot make a new message");
  }

  /** {@link #awaitNext(Duration)} without a limit. */
  default Message awaitNext() {
    throw new UnsupportedOperationException("This host cannot wait for messages");
  }

  /**
   * Inside {@code onMessage}: waits for an answer from outside the flow (since Node API 0.10): an
   * Agent's tool calls, held callers answered later. As {@link #sleep}, the wait does not count
   * towards the time limit per message, and the engine can end it. Unlike {@code sleep} it is not
   * rest: the hop count goes on, as for a slow HTTP call inside a handler. The future is the node's
   * own: the engine never cancels it. A failed future is always this node's {@code NodeError} in
   * words, whatever kind its cause was. A large answer arrives outside any reservation: reserve
   * working memory ({@link #memory()}) before asking for it.
   *
   * @param limit how long to wait at most, longer than zero
   * @return the future's value
   * @throws NoAnswer when the limit passes first, in words ("No answer within 30 s")
   * @throws NodeError when the future failed or was cancelled, in words
   * @throws WaitCancelled if the engine ends the wait (reset, deploy, stop): let it propagate
   * @throws IllegalStateException outside {@code onMessage} of a processing node, or off its own
   *     worker thread
   */
  default <T> T await(java.util.concurrent.CompletableFuture<T> f, Duration limit)
      throws NodeError {
    throw new UnsupportedOperationException("This host cannot wait for an answer");
  }

  /**
   * Inside {@code onMessage}: waits for a time. Like {@link #awaitNext}, the time does not count
   * towards the time limit per message and the engine can end it.
   *
   * @throws WaitCancelled if the engine ends the wait (reset, deploy, stop): let it propagate
   * @throws IllegalStateException outside {@code onMessage} of a processing node
   */
  default void sleep(Duration time) {
    throw new UnsupportedOperationException("This host cannot wait");
  }

  /** The server's file areas this node's namespace may use; none if the server names none. */
  /**
   * The scripts the server's operator put in named folders (since Node API 0.6): see {@link
   * Scripts}. {@link Scripts#NONE} on a server with no script folders.
   */
  default Scripts scripts() {
    return Scripts.NONE;
  }

  default Files files() {
    return Files.NONE;
  }

  /**
   * This plugin's own folder for this node's namespace, for data the plugin keeps between messages
   * and restarts: a SQLite database, a cache, an index. It is made on the first call and the plugin
   * chooses what goes inside. All nodes of the plugin in the namespace share it; another plugin or
   * namespace never sees it.
   *
   * <p>It stays when a node or flow is removed and when the plugin is uninstalled; it goes when its
   * namespace is deleted, and moves with it when the namespace's id changes. It is not part of an
   * export. A plugin keeps its folder across versions when its jar names a {@code
   * Modcron-Plugin-Id} in its manifest; without one, the jar's file name stands in for the id.
   *
   * <p>The server does not meter writes here: keep what you write bounded, and expect the disk to
   * fill like any other. While the node is being simulated (a test run) this throws {@link
   * NotWhenSimulating}: a test run changes nothing, and a folder cannot be handed out read-only.
   *
   * @return the folder, existing
   * @throws NotWhenSimulating in a test run
   * @throws NodeError if this server keeps no plugin data, or the folder cannot be made (the words
   *     say why)
   */
  default java.nio.file.Path pluginData() throws NodeError {
    throw new NodeError("This server keeps no plugin data.");
  }

  /**
   * This plugin's own folder for the whole server (since Node API 0.24): one per plugin, shared by
   * its nodes in every namespace, and the same folder a server's service of the plugin gets
   * from {@link EndpointHost#pluginData()}. For data that belongs to something outside any one
   * namespace, such as a connection to a broker that nodes of several namespaces share; anything
   * else belongs in {@link #pluginData()}. It is made on the first call.
   *
   * <p>Nodes of every namespace reach it, and only the plugin can keep their data apart: never let
   * a node's config choose which file it reads or writes here, and keep no data here that belongs
   * to one namespace.
   *
   * <p>It stays when a namespace is deleted and when the plugin is removed. It is not part of an
   * export, and the server does not limit its size: keep what you write bounded. The API gives this
   * folder to a plugin's nodes only, but it is no protection against other code that runs with the
   * server's rights.
   *
   * @return the folder, existing
   * @throws NotWhenSimulating in a test run
   * @throws NodeError if this server keeps no plugin data, if the node type is a core node, or if
   *     the folder cannot be made (the words say why)
   */
  default java.nio.file.Path serverPluginData() throws NodeError {
    throw new NodeError("This server keeps no plugin data for the whole server.");
  }

  /**
   * A text that stays the same as long as every run on this data directory, of the server and of
   * this plugin, was one that keeps it. For a plugin whose files must match something outside the
   * server that goes on without them (a broker's session): it keeps the mark it last saw beside its
   * files, and compares.
   *
   * <p><b>Changed means "cannot be told", never proof.</b> It changes after a server from before Node
   * API 0.25 ran on the data directory, and after a version of this plugin built for a Node API
   * before 0.25 was loaded, also when that was without a restart of the server. It can change without
   * need too: after a start that was cut short or failed later. So treat a changed mark, or none
   * kept, as files nobody vouches for.
   *
   * <p><b>What it misses:</b> a whole data directory put back from a backup (the mark is put back with
   * it); at an update without a restart, what a node of the older plugin version writes that did not
   * end within the stop wait; and Modcron 0.1.0 and 0.2.0.
   *
   * <p>One per plugin, the same for its nodes in every namespace, and the same for as long as this
   * version of the plugin stays loaded: compare once per load, not once per start of the server. Only
   * for a plugin built for Node API 0.25 or later.
   *
   * @return the mark, or null when there is none to compare: in a test run, for a node type of the
   *     server's own, on a host that keeps none. Outside a test run, treat null as a changed mark.
   * @since 0.25
   */
  default String pluginDataMark() {
    return null;
  }

  /**
   * This node's own secrets (since Node API 0.5): what it made itself and must keep secret, in the
   * server's encrypted store. Only this node reads them (a clone has its own); they go when the
   * node is removed or becomes another type. For what every node using a service shares, such as
   * the service's generated key, use {@link #ownSecrets(String)}.
   *
   * @throws NodeError if this server keeps no own secrets
   */
  default OwnSecrets ownSecrets() throws NodeError {
    throw new NodeError("This server keeps no secrets for nodes.");
  }

  /**
   * A service's own secrets (since Node API 0.5): what the nodes using it made for it, such as a
   * generated private key. The service is found as {@link #service} finds it, and must be of a type
   * from this node's own plugin. A server service's (one shared with the namespaces) can be read by
   * every node that may use it, and written only inside a control action called with a whole-server
   * key, so one namespace's flow cannot replace what others rely on. They go when the service is
   * removed or becomes another type.
   *
   * @throws NodeError if there is no such service, it is of another plugin's type, or this server
   *     keeps no own secrets
   */
  default OwnSecrets ownSecrets(String serviceName) throws NodeError {
    throw new NodeError("This server keeps no secrets for services.");
  }

  /**
   * A builder for this node's HTTP client (since Node API 0.4): a fresh JDK {@link
   * java.net.http.HttpClient.Builder} on every call, already set with the server's outbound proxy
   * (and its Basic sign-in, sent to the proxy only, never to a site; a proxy asking for Digest,
   * NTLM or Kerberos is not signed in to), the certificate authorities the server trusts, and a 10
   * s connect timeout. Set the rest yourself (redirects, executor, a time limit per request), build
   * it, and shut the client down when the node stops, as with any client.
   *
   * <p>A failure at the proxy (it cannot be reached, refuses the host with a 403, or wants a
   * sign-in this server does not give: 407) is an {@code IOException} in words, never a 407 answer.
   *
   * <p>Calling {@code proxy(…)}, {@code authenticator(…)} or {@code sslContext(…)} on it replaces
   * the server's proxy, its proxy sign-in or the authorities it trusts. A client built with {@code
   * HttpClient.newBuilder()} instead still goes through the server's proxy and trusts its
   * authorities, but cannot sign in to a proxy that asks. In a test run (simulate) it is a builder
   * all the same: building a client sends nothing.
   *
   * @throws UnsupportedOperationException on a host from before Node API 0.4
   */
  default java.net.http.HttpClient.Builder httpClient() {
    throw new UnsupportedOperationException("This host gives no HTTP client builder");
  }

  /**
   * As {@link #httpClient()}, with or without checking the servers' certificates (since Node API
   * 0.5). {@link TlsTrust#UNVERIFIED} only for a node whose type says {@code skipsTlsChecks} for
   * its config; for that client alone, never the server's other calls.
   *
   * @throws NodeError in words when this node's type does not say it skips TLS checks
   */
  default java.net.http.HttpClient.Builder httpClient(TlsTrust trust) throws NodeError {
    if (trust == TlsTrust.VERIFIED) return httpClient();
    throw new UnsupportedOperationException("This host gives no unverified TLS");
  }

  /**
   * A socket factory for a library that opens its own TLS sockets (an MQTT client, say), with or
   * without checking the servers' certificates (since Node API 0.5); {@link TlsTrust#UNVERIFIED}
   * only for a node whose type says {@code skipsTlsChecks}. With it, also switch off the library's
   * own host name check, if it has one.
   *
   * @throws NodeError in words when this node's type does not say it skips TLS checks
   */
  default javax.net.ssl.SSLSocketFactory tlsSocketFactory(TlsTrust trust) throws NodeError {
    if (trust == TlsTrust.VERIFIED)
      return (javax.net.ssl.SSLSocketFactory) javax.net.ssl.SSLSocketFactory.getDefault();
    throw new UnsupportedOperationException("This host gives no unverified TLS");
  }

  /**
   * <b>It checks the chain only; many libraries turn their own host name check off when given a
   * trust manager: use {@link #trustManager(TlsTrust, String)}, or check the name yourself.</b>
   *
   * <p>The trust manager behind {@link #tlsSocketFactory(TlsTrust)} (since Node API 0.8), for a
   * library that does TLS inside its own protocol and takes a trust manager rather than a socket
   * factory (a database driver, say). {@link TlsTrust#VERIFIED}: the authorities this server trusts
   * (Java's own and {@code modcron.tls.extra-certificates}), checking each chain as every
   * connection of the server does; {@link TlsTrust#UNVERIFIED}: any chain, only for a node whose
   * type says {@code skipsTlsChecks}. It checks the chain only: turn on the library's own host name
   * check where it has one (and off with {@link TlsTrust#UNVERIFIED}).
   *
   * @throws NodeError in words when this node's type does not say it skips TLS checks
   * @throws UnsupportedOperationException on a server before Node API 0.8 (a plugin built for 0.8
   *     is not loaded there)
   */
  default javax.net.ssl.X509TrustManager trustManager(TlsTrust trust) throws NodeError {
    throw new UnsupportedOperationException("This host gives no trust manager");
  }

  /**
   * As {@link #trustManager(TlsTrust)}, and with {@link TlsTrust#VERIFIED} also checking that the
   * server's certificate is for {@code hostName}, the name or address the node connects to (since
   * Node API 0.9). For a library that takes a trust manager and then skips its own host name check
   * (SQL Server's driver does). The name is checked by Java's own trust manager, as its HTTPS
   * connections check it (an address against the certificate's IP addresses only; a name against
   * its DNS names, or its common name when it has none; wildcards as Java allows them), also when
   * the library hands over a socket or engine of its own; a certificate for another name is refused
   * in words naming both. A trust manager that cannot check names refuses every server. {@link
   * TlsTrust#UNVERIFIED} (only for a node whose type says {@code skipsTlsChecks}) checks nothing,
   * the name neither, as {@link #tlsSocketFactory(TlsTrust)}.
   *
   * @param hostName the host name or address the node connects to, as it was given (an IPv6 address
   *     with or without brackets)
   * @throws NodeError in words when this node's type does not say it skips TLS checks
   * @throws IllegalArgumentException if {@code hostName} is null or blank
   * @throws UnsupportedOperationException on a server before Node API 0.8
   */
  default javax.net.ssl.X509ExtendedTrustManager trustManager(TlsTrust trust, String hostName)
      throws NodeError {
    if (hostName == null || hostName.isBlank())
      throw new IllegalArgumentException(
          "trustManager(trust, hostName) needs the host name or address the node connects to.");
    javax.net.ssl.X509TrustManager chain = trustManager(trust);
    return TlsNames.checking(chain, trust == TlsTrust.VERIFIED ? hostName : null);
  }

  /**
   * A store this node names in one of its {@link FieldKind#STORE} fields (since Node API 0.11):
   * {@code orders} for its namespace's, {@code server/orders} for the server's. A namespace store
   * the running configuration names exists: the deploy made it.
   *
   * @throws com.modcron.node.store.StoreRefused in words: {@code NOT_NAMED} when no STORE field of
   *     this node names it (the words name the field to add it to); {@code UNAVAILABLE} when it is
   *     gone (deleted since the deploy) or cannot be opened
   */
  default com.modcron.node.store.Store store(String name)
      throws com.modcron.node.store.StoreRefused {
    throw new com.modcron.node.store.StoreRefused(
        com.modcron.node.store.StoreRefused.Reason.UNAVAILABLE, "This server has no stores");
  }

  /**
   * A log this node names in one of its {@link FieldKind#FLOW_LOG} fields, to write entries to
   * (since Node API 0.27): {@code signups} for its namespace's, {@code server/signups} for the
   * server's. Not the node log, which is {@link #log}. A namespace log the running configuration
   * names exists: the deploy made it.
   *
   * @throws com.modcron.node.flowlog.FlowLogRefused in words: {@code NOT_NAMED} when no FLOW_LOG
   *     field of this node names it (the words name the field to add it to); {@code UNAVAILABLE}
   *     when it is gone (deleted since the deploy) or cannot be opened, and on a server from before
   *     Node API 0.27. A simulated run throws {@code NOT_NAMED} too
   */
  default com.modcron.node.flowlog.FlowLog flowLog(String name)
      throws com.modcron.node.flowlog.FlowLogRefused {
    throw new com.modcron.node.flowlog.FlowLogRefused(
        com.modcron.node.flowlog.FlowLogRefused.Reason.UNAVAILABLE,
        "This server has no logs for flows");
  }

  /**
   * TCP and UDP for this node: connections the engine opens, counts and closes (see {@link
   * Network}). In a test run every call throws {@link NotWhenSimulating}.
   */
  /**
   * Working memory for something large this node builds while it handles a message: reserve before
   * building (see {@link NodeMemory}). Without a server, nothing is counted.
   */
  default NodeMemory memory() {
    return NodeMemory.UNCOUNTED;
  }

  /**
   * The server's limits as they apply to this node, such as the largest payload an output can send
   * (see {@link NodeLimits}): for refusing early, in words, before building a value the server
   * would refuse. Without a server, there are none. Since Node API 0.11.
   */
  default NodeLimits limits() {
    return NodeLimits.NONE;
  }

  /**
   * How long the server has held this call up since this method was called, by making it wait until
   * it may compute; ask again as often as needed, from any thread. For a node with a time limit of
   * its own, to leave that time out of it: call this once, on the handler's own thread, as the
   * timed work begins, and ask what it returns whenever the limit is to be judged.
   *
   * <p>A server may let only so many handlers compute at once; one that comes back from a wait may
   * then have to wait in line before it goes on. Counted: that time in line alone, up to the moment
   * the server lets the call go on, and while it still waits, up to the moment of asking. Not
   * counted: what the call itself waited for (a store, a log, memory, {@link #sleep}, {@link
   * #await}), nor time in which it could have gone on but no processor was free. The server's own
   * time limit per message is not changed by this.
   *
   * <p>What is returned does not throw, does not wait and does not give less than before. Each call
   * of this method counts from zero; once the handler call has ended the figure stays as it was.
   * Called where no handler call is under way, or on another thread than the handler's, it gives
   * zero, and stays zero; so it does for a node that does not wait in line, and without a server.
   * Since Node API 0.28.
   */
  default Supplier<Duration> timeHeldUp() {
    return () -> Duration.ZERO;
  }

  default Network network() {
    return new Network() {
      @Override
      public TcpConnection connect(String host, int port, TcpOptions options) throws NodeError {
        throw new NodeError("This host cannot use the network.");
      }

      @Override
      public void sendUdp(String host, int port, byte[] datagram) throws NodeError {
        throw new NodeError("This host cannot use the network.");
      }
    };
  }
}
