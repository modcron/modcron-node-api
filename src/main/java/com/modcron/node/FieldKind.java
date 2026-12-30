// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * The fixed set of field kinds the configuration window knows. AUTO maps {@code String} to TEXT,
 * numbers to NUMBER, {@code boolean} to BOOLEAN, enums to SELECT, {@code Duration} to DURATION,
 * {@code List<record>} to ROWS, a list of an enum to MULTISELECT, a record to GROUP, other lists
 * (such as {@code List<String>}) to LIST, {@code Map<String,String>} to KEY_VALUE and {@code
 * JsonNode} to JSON.
 */
public enum FieldKind {
  AUTO,
  TEXT,
  MULTILINE,
  NUMBER,
  BOOLEAN,
  SELECT,
  /**
   * Several of a fixed set of values (since Node API 0.5): the {@code options} as for SELECT, or an
   * enum's names for a {@code List} of an enum. Saved as a JSON array of the chosen values; none
   * chosen is {@code []}. The draft check refuses a value that is not an option, naming the
   * options; {@code required} means at least one. A {@code defaultValue} is a JSON array of
   * options, such as {@code ["sunrise","sunset"]}. Another field's {@code showWhen} naming it
   * ({@code events=sunrise|sunset}) shows when any chosen value is among those; {@code !=}, when
   * none is.
   */
  MULTISELECT,
  SECRET,
  VARIABLE,
  DURATION,
  SCHEDULE,
  KEY_VALUE,
  ROWS,
  /** A list of plain values, one per line in the window; saved as a JSON array. */
  LIST,
  CODE,
  PATH,
  JSON,
  /**
   * A node in the same namespace, saved as its id. Narrowed with {@link Field#nodeTypes} and {@link
   * Field#processingOnly}.
   */
  NODE,
  /**
   * An action of the node chosen in another field (named by {@link Field#actionsOf}): its engine
   * actions and its node type's control actions. Saved as the action's name.
   */
  NODE_ACTION,
  /**
   * Several nodes and/or whole flows in the same namespace (since Node API 0.15), saved as a JSON
   * array in the order chosen, each item {@code {"node": id}} or {@code {"flow": id}}: ids, never
   * names. Hold it as a {@code List<NodeRef>}. {@link Field#nodeTypes} and {@link
   * Field#processingOnly} narrow the nodes that may be chosen (a whole flow stands for those of its
   * nodes that match). An id the draft no longer has is a warning of the draft check, never an error
   * (the node or flow may come back); the engine leaves it out until it does.
   */
  NODES,
  /**
   * A record inside the config, shown as a group of its own fields and saved as a JSON object. AUTO
   * picks it for a record-typed component; choose JSON to edit the record as raw JSON instead.
   */
  GROUP,
  /**
   * A service of the type named by {@link Field#serviceType}, saved as the service's name. The node
   * reads it with {@link NodeHost#service}.
   */
  SERVICE,
  /**
   * An HTTP listener for flows, saved as its name; empty means the standard listener ({@code
   * "default"}). Pass the value to {@link TriggerHost#http(String)} or {@link
   * TriggerHost#webSocket(String)}. The draft check refuses a name the server does not have.
   */
  LISTENER,
  /**
   * A file or directory in one of the server's file areas, saved as {@code area:path}. Read it with
   * {@link Files#file(String)}. The draft check refuses an area the server does not have or that is
   * not open to the node's namespace, and a path leading out of the area.
   */
  FILE,
  /**
   * One of the network sockets the server's operator named for flows to listen on, by its name.
   * Listen with {@link SocketSource#listen}. The draft check refuses a name the server does not
   * have, one not open to the node's namespace, and a socket another node already listens on.
   */
  SOCKET,
  /**
   * Parameters whose names and types come live from the node type's {@code params(source, config,
   * form)} (since Node API 0.6; {@link Field#paramsFrom()} names the source): the form draws one
   * input per {@link Param}. Saved as a plain JSON object {@code {name: value}}, so it deploys,
   * exports and compares without the service. The field's Java type is a {@code JsonNode} or a
   * {@code Map<String, Object>}.
   */
  PARAMS,
  /**
   * A store (since Node API 0.11), saved as its name: {@code orders} for a store of the node's
   * namespace, {@code server/orders} for one of the server (shown as "Server › orders"). The form
   * offers the namespace's stores, then the server's; typing a new name makes a namespace store at
   * deploy. On a {@code List<String>} it holds several, saved as a JSON array. The node reaches a
   * store with {@link NodeHost#store}, and only the stores its STORE fields name. The draft check
   * refuses a name that is not a store's, and a server store that does not exist when the deploy
   * cannot make it.
   */
  STORE,
  /**
   * A log flows write to (since Node API 0.27), saved as its name: {@code signups} for a log of the
   * node's namespace, {@code server/signups} for one of the server (shown as "Server › signups").
   * The form offers the namespace's logs, then the server's; typing a new name makes a namespace
   * log at deploy. On a {@code List<String>} it holds several, saved as a JSON array. The node
   * reaches a log with {@link NodeHost#flowLog}, and only the logs its FLOW_LOG fields name. The
   * draft check refuses a name that is not a log's, and a server log that does not exist when the
   * deploy cannot make it.
   */
  FLOW_LOG
}
