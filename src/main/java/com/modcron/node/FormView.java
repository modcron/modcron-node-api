// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.time.Instant;
import java.time.ZoneId;

/**
 * What a node type has when a configuration form asks it for live choices or parameters (since Node
 * API 0.6; {@code options(source, config, form)} and {@code params(source, config, form)}): the
 * services its configuration names, and HTTP as a running node has it (the server's proxy, its
 * extra certificates). Nothing else: no context, secrets by name, files or plugin data.
 *
 * <p>The call runs on a thread of its own and is interrupted after 5 seconds. What it returns is
 * shown in the form and kept in the server's memory for a minute; it is never saved in the
 * configuration.
 */
public interface FormView extends ServiceView {

  /** An HTTP client builder for the outside world, as {@link NodeHost#httpClient()}. */
  java.net.http.HttpClient.Builder httpClient();

  /**
   * As {@link NodeHost#httpClient(TlsTrust)}: {@link TlsTrust#UNVERIFIED} only for a node type that
   * says it skips TLS checks for this configuration.
   */
  java.net.http.HttpClient.Builder httpClient(TlsTrust trust) throws NodeError;

  /**
   * A current access token of a service that signs in with OAuth, as {@link NodeHost#accessToken}.
   */
  String accessToken(String serviceName) throws NodeError;

  Instant now();

  /**
   * The running instance of a service the form's configuration names (since Node API 0.10), as
   * {@link NodeHost#serviceInstance}: for live choices the instance knows (what a far side offers,
   * learnt over its connection). Answer from what it holds; never connect here. Never call its
   * lifecycle methods ({@code start}, {@code stop}, {@code handle}, {@code webSocket}, {@code
   * state}): the engine does.
   *
   * <p>When it throws {@link MemberGone} (the instance does not run) and the form had a list for
   * the same field and inputs before, the server shows that last list, marked as the last one with
   * these words, rather than none.
   *
   * @throws MemberGone in words when the service runs no instance now
   * @throws NodeError no such service, the configuration does not name it, or it is not a {@code
   *     type}
   */
  default <T> T serviceInstance(String name, Class<T> type) throws NodeError {
    throw new UnsupportedOperationException("This form offers no service instances");
  }

  /**
   * The triggers of a type the node may call, for a multi-select kept by node id (since Node API
   * 0.10): as {@link NodeHost#callables}, each as its node id and the name shown: its name, or
   * "Namespace › name" for another namespace's, sorted by what is shown.
   */
  default java.util.List<Choice> callables(String typeId) {
    return java.util.List.of();
  }

  ZoneId timeZone();

  /**
   * The script folders the node's namespace may use, and their scripts' names (since Node API 0.6):
   * for a Folder and a Script field whose choices come live. Names only; nothing runs. Empty on a
   * server with no script folders (and on a host from before).
   */
  default ScriptNames scripts() {
    return ScriptNames.NONE;
  }

  /** Names of script folders and scripts, for a configuration form ({@link FormView#scripts()}). */
  interface ScriptNames {
    /** The folders the node's namespace may use, sorted. */
    java.util.List<String> folders();

    /**
     * The scripts in a folder, names relative to it, sorted.
     *
     * @throws NodeError no such folder for this namespace
     */
    java.util.List<String> list(String folder) throws NodeError;

    ScriptNames NONE =
        new ScriptNames() {
          @Override
          public java.util.List<String> folders() {
            return java.util.List.of();
          }

          @Override
          public java.util.List<String> list(String folder) throws NodeError {
            throw new NodeError("This server runs no scripts: it has no script folders.");
          }
        };
  }
}
