package com.modcron.node;

/**
 * A {@code secrets.name} path (or {@code {{secrets.name}}} placeholder) named a secret the node
 * may not use: none of that name in its namespace, and no server secret of that name shared with
 * it. Thrown by {@link Path#read} and so by every rendering; the words are the same whichever node
 * type meets it, and name the secret, never a value. Node types let it become an error of the
 * message (wrapped in a {@link NodeError} like any other path problem): nothing is sent without its
 * secret.
 *
 * @since 0.19
 */
public final class SecretMissing extends IllegalArgumentException {

  private static final long serialVersionUID = 1L;

  private final String name;

  public SecretMissing(String name) {
    super(words(name));
    this.name = name;
  }

  /** The secret's name. */
  public String name() {
    return name;
  }

  /** The words for a secret that is missing, as every node type says them. */
  public static String words(String name) {
    return "No secret '"
        + name
        + "' for this node: secrets."
        + name
        + " could not be filled in. Add it in Settings › Secrets (a server secret must be shared with"
        + " this namespace).";
  }
}
