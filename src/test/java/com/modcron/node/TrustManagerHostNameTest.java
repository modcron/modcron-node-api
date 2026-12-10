// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.security.cert.CertificateException;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;
import org.junit.jupiter.api.Test;

/**
 * {@link NodeHost#trustManager(TlsTrust, String)} (SQL Server's driver skips its own host name
 * check when given a trust manager, so a certificate for localhost passed on 127.0.0.1). Test
 * certificates (self-signed, made with openssl, valid for a hundred years) in tls-names/: sans.pem
 * (DNS db.example.com and *.svc.example.com, IP 192.168.1.20 and ::1, common name
 * ignored.example.com), cn-only.pem (no names but the common name legacy.example.com),
 * localhost.pem (DNS localhost).
 */
class TrustManagerHostNameTest {

  static X509Certificate cert(String name) throws Exception {
    try (InputStream in =
        TrustManagerHostNameTest.class.getResourceAsStream("/tls-names/" + name)) {
      return (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(in);
    }
  }

  /** Java's own PKIX trust manager, trusting the three test certificates. */
  static X509ExtendedTrustManager pkix() throws Exception {
    java.security.KeyStore ks = java.security.KeyStore.getInstance("PKCS12");
    ks.load(null, null);
    for (String c : List.of("sans.pem", "cn-only.pem", "localhost.pem"))
      ks.setCertificateEntry(c, cert(c));
    var f = javax.net.ssl.TrustManagerFactory.getInstance("PKIX");
    f.init(ks);
    return (X509ExtendedTrustManager) f.getTrustManagers()[0];
  }

  /** The server's chain check, counted; or one that refuses every chain. */
  static final class FakeChain extends X509ExtendedTrustManager {
    final boolean refuse;
    final List<String> calls = new ArrayList<>();
    final X509ExtendedTrustManager real;

    FakeChain(boolean refuse) throws Exception {
      this.refuse = refuse;
      this.real = pkix();
    }

    private void check(String what) throws CertificateException {
      calls.add(what);
      if (refuse) throw new CertificateException("chain refused");
    }

    @Override
    public void checkClientTrusted(X509Certificate[] c, String a) throws CertificateException {
      check("client");
    }

    @Override
    public void checkServerTrusted(X509Certificate[] c, String a) throws CertificateException {
      check("server");
      real.checkServerTrusted(c, a);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] c, String a, java.net.Socket s)
        throws CertificateException {
      check("client");
    }

    @Override
    public void checkServerTrusted(X509Certificate[] c, String a, java.net.Socket s)
        throws CertificateException {
      check("server-socket");
      real.checkServerTrusted(c, a, s);
    }

    @Override
    public void checkClientTrusted(X509Certificate[] c, String a, javax.net.ssl.SSLEngine e)
        throws CertificateException {
      check("client");
    }

    @Override
    public void checkServerTrusted(X509Certificate[] c, String a, javax.net.ssl.SSLEngine e)
        throws CertificateException {
      check("server-engine");
      real.checkServerTrusted(c, a, e);
    }

    @Override
    public X509Certificate[] getAcceptedIssuers() {
      return real.getAcceptedIssuers();
    }
  }

  /** A host with only the API's defaults, giving {@code chain} as its trust manager. */
  static NodeHost<?> host(X509TrustManager chain, List<TlsTrust> asked) {
    InvocationHandler h =
        (proxy, method, args) -> {
          if (method.getName().equals("trustManager") && args.length == 1) {
            asked.add((TlsTrust) args[0]);
            return chain;
          }
          if (method.getName().equals("accessToken")) return "token-of-" + args[0];
          if (method.isDefault()) return InvocationHandler.invokeDefault(proxy, method, args);
          throw new AssertionError("not a default: " + method.getName());
        };
    return (NodeHost<?>)
        Proxy.newProxyInstance(NodeHost.class.getClassLoader(), new Class<?>[] {NodeHost.class}, h);
  }

  static void passes(X509ExtendedTrustManager t, String cert) throws Exception {
    t.checkServerTrusted(new X509Certificate[] {cert(cert)}, "EC");
  }

  @Test
  void theRightNamePassesAfterTheChain() throws Exception {
    var chain = new FakeChain(false);
    var asked = new ArrayList<TlsTrust>();
    var host = host(chain, asked);
    for (String name :
        List.of(
            "db.example.com",
            "DB.Example.COM",
            "db.example.com.",
            "a.svc.example.com",
            "192.168.1.20",
            "::1",
            "[::1]",
            "0:0:0:0:0:0:0:1"))
      assertThatCode(() -> passes(host.trustManager(TlsTrust.VERIFIED, name), "sans.pem"))
          .as(name)
          .doesNotThrowAnyException();
    // the common name counts only when there is no DNS name
    assertThatCode(
            () -> passes(host.trustManager(TlsTrust.VERIFIED, "legacy.example.com"), "cn-only.pem"))
        .doesNotThrowAnyException();
    assertThat(asked).containsOnly(TlsTrust.VERIFIED);
    // the library's chain check, then Java's name check on the same chain
    assertThat(chain.calls).containsOnly("server", "server-engine").hasSize(18);
  }

  @Test
  void aWrongNameIsRefusedInWordsNamingBoth() throws Exception {
    var host = host(new FakeChain(false), new ArrayList<>());
    // the SQL Server case: a certificate for localhost, the node connecting to 127.0.0.1
    assertThatThrownBy(
            () -> passes(host.trustManager(TlsTrust.VERIFIED, "127.0.0.1"), "localhost.pem"))
        .isInstanceOf(CertificateException.class)
        .hasMessage(
            "The server at 127.0.0.1 showed a certificate for localhost, not for 127.0.0.1: connect"
                + " by a name the certificate has, or get a certificate for 127.0.0.1.");
    assertThatThrownBy(
            () -> passes(host.trustManager(TlsTrust.VERIFIED, "other.example.com"), "sans.pem"))
        .hasMessageStartingWith(
            "The server at other.example.com showed a certificate for db.example.com,"
                + " *.svc.example.com, 192.168.1.20, 0:0:0:0:0:0:0:1, not for other.example.com");
    for (String name :
        List.of(
            "a.b.svc.example.com", // a wildcard is one label
            "svc.example.com", // and not none
            "ignored.example.com", // the common name does not count beside DNS names
            "192.168.1.21",
            "::2",
            "example.com"))
      assertThatThrownBy(() -> passes(host.trustManager(TlsTrust.VERIFIED, name), "sans.pem"))
          .as(name)
          .isInstanceOf(CertificateException.class)
          .hasMessageContaining("not for " + name);
    assertThatThrownBy(
            () -> passes(host.trustManager(TlsTrust.VERIFIED, "other.example.com"), "cn-only.pem"))
        .hasMessageStartingWith(
            "The server at other.example.com showed a certificate for legacy.example.com, not for");
  }

  @Test
  void aLibrarysOwnSocketOrEngineIsCheckedForTheNameToo() throws Exception {
    // SQL Server's driver hands the trust manager to its own TLS socket, which asks for no
    // endpoint identification: the JDK then calls the three-argument check
    var chain = new FakeChain(false);
    var t = host(chain, new ArrayList<>()).trustManager(TlsTrust.VERIFIED, "127.0.0.1");
    X509Certificate[] localhost = {cert("localhost.pem")};
    assertThatThrownBy(() -> t.checkServerTrusted(localhost, "EC", (java.net.Socket) null))
        .hasMessageStartingWith("The server at 127.0.0.1 showed a certificate for localhost");
    assertThatThrownBy(() -> t.checkServerTrusted(localhost, "EC", (javax.net.ssl.SSLEngine) null))
        .hasMessageStartingWith("The server at 127.0.0.1 showed a certificate for localhost");
    assertThat(chain.calls)
        .containsExactly("server-socket", "server-engine", "server-engine", "server-engine");
  }

  @Test
  void aTrustManagerThatCannotCheckNamesRefusesRatherThanPasses() throws Exception {
    X509TrustManager plain =
        new X509TrustManager() {
          @Override
          public void checkClientTrusted(X509Certificate[] c, String a) {}

          @Override
          public void checkServerTrusted(X509Certificate[] c, String a) {}

          @Override
          public X509Certificate[] getAcceptedIssuers() {
            return new X509Certificate[0];
          }
        };
    assertThatThrownBy(() ->
            passes(
                host(plain, new ArrayList<>()).trustManager(TlsTrust.VERIFIED, "db.example.com"),
                "sans.pem"))
        .hasMessage(
            "The certificate of the server at db.example.com cannot be checked for its name: this"
                + " server's trust manager cannot do it.");
  }

  @Test
  void withTheSwitchOffNothingIsCheckedTheNameNeither() throws Exception {
    var chain = new FakeChain(false);
    var asked = new ArrayList<TlsTrust>();
    var host = host(chain, asked);
    assertThatCode(
            () -> passes(host.trustManager(TlsTrust.UNVERIFIED, "127.0.0.1"), "localhost.pem"))
        .doesNotThrowAnyException();
    assertThat(asked).containsExactly(TlsTrust.UNVERIFIED);
  }

  @Test
  void aRefusedChainIsRefusedBeforeTheName() throws Exception {
    var host = host(new FakeChain(true), new ArrayList<>());
    assertThatThrownBy(
            () -> passes(host.trustManager(TlsTrust.VERIFIED, "db.example.com"), "sans.pem"))
        .hasMessage("chain refused");
    // a client's certificate is the chain's business alone
    var chain = new FakeChain(false);
    host(chain, new ArrayList<>())
        .trustManager(TlsTrust.VERIFIED, "elsewhere.example.com")
        .checkClientTrusted(new X509Certificate[] {cert("sans.pem")}, "EC");
    assertThat(chain.calls).containsExactly("client");
  }

  @Test
  void aHostNameIsNeeded() throws Exception {
    var host = host(new FakeChain(false), new ArrayList<>());
    for (String blank : new String[] {null, "", " "})
      assertThatThrownBy(() -> host.trustManager(TlsTrust.VERIFIED, blank))
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessage(
              "trustManager(trust, hostName) needs the host name or address the node connects"
                  + " to.");
  }

  @Test
  void anOlderHostGivesTheCurrentTokenForARenewal() throws Exception {
    assertThat(host(new FakeChain(false), new ArrayList<>()).renewAccessToken("mail"))
        .isEqualTo("token-of-mail");
  }
}
