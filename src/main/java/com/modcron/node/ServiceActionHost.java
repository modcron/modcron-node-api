// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * What a service type's action is given when a person performs it (since Node API 0.12): the
 * service's settings, its sign-in and the server's ways out, as a node has them.
 *
 * <p>An action runs only when a person (or a key) asks for it: never by the engine on its own,
 * never in a test run (simulate). It runs on a thread of its own and is stopped (interrupted) when
 * it takes longer than the server allows (30 s); after that, or once it has answered, every call
 * here refuses. "Test" must change nothing at the provider: it reads (who is signed in, the
 * server's greeting), it never sends, creates or deletes.
 *
 * @param <S> the service type's settings record
 */
public interface ServiceActionHost<S extends Record> {

  /** The service's name, as its nodes name it. */
  String serviceName();

  /** {@code server} or the namespace id: where the service is defined. */
  String scope();

  /**
   * The service's settings, its secret fields filled in, as a node's {@code host.service} gives.
   */
  S settings() throws NodeError;

  /**
   * A current access token for a service that signs in with OAuth, refreshed when needed.
   *
   * @throws NeedsSigningIn when it has no valid sign-in: someone must sign it in again
   * @throws NodeError in words for any other failure (the provider could not be reached)
   */
  String accessToken() throws NodeError;

  /** The service's own secrets (as {@link NodeHost#ownSecrets(String)} gives them). */
  OwnSecrets ownSecrets() throws NodeError;

  /**
   * An HTTP client builder set up as the server's own calls are (its proxy, its trusted
   * authorities), as {@link NodeHost#httpClient()}.
   */
  java.net.http.HttpClient.Builder httpClient();

  /**
   * As {@link #httpClient()}, checking the server's certificate or not, as {@link
   * NodeHost#httpClient(TlsTrust)}: {@link TlsTrust#UNVERIFIED} only when the actions class
   * implements {@link ServiceTlsChecks} and says so for these settings.
   *
   * @throws NodeError in words when it does not
   */
  java.net.http.HttpClient.Builder httpClient(TlsTrust trust) throws NodeError;

  /**
   * A socket factory for a library that opens its own TLS sockets, as {@link
   * NodeHost#tlsSocketFactory(TlsTrust)}; {@link TlsTrust#UNVERIFIED} only as for {@link
   * #httpClient(TlsTrust)}.
   *
   * @throws NodeError in words when the actions class does not say it skips TLS checks
   */
  javax.net.ssl.SSLSocketFactory tlsSocketFactory(TlsTrust trust) throws NodeError;

  /**
   * The trust manager behind {@link #tlsSocketFactory(TlsTrust)}, as {@link
   * NodeHost#trustManager(TlsTrust)} (it checks the chain only).
   *
   * @throws NodeError in words when the actions class does not say it skips TLS checks
   */
  javax.net.ssl.X509TrustManager trustManager(TlsTrust trust) throws NodeError;

  /**
   * As {@link #trustManager(TlsTrust)}, also checking the certificate is for {@code hostName}, as
   * {@link NodeHost#trustManager(TlsTrust, String)}.
   *
   * @throws NodeError in words when the actions class does not say it skips TLS checks
   * @throws IllegalArgumentException if {@code hostName} is null or blank
   */
  default javax.net.ssl.X509ExtendedTrustManager trustManager(TlsTrust trust, String hostName)
      throws NodeError {
    if (hostName == null || hostName.isBlank())
      throw new IllegalArgumentException(
          "trustManager(trust, hostName) needs the host name or address the action connects to.");
    javax.net.ssl.X509TrustManager chain = trustManager(trust);
    return TlsNames.checking(chain, trust == TlsTrust.VERIFIED ? hostName : null);
  }

  /**
   * TCP and UDP through the engine, as {@link NodeHost#network()}; {@link Network#connect(String,
   * int, TcpOptions, TlsTrust)} with {@link TlsTrust#UNVERIFIED} only as for {@link
   * #httpClient(TlsTrust)}.
   */
  Network network();

  /** The service's log lines (shown with the service). */
  Logger log();
}
