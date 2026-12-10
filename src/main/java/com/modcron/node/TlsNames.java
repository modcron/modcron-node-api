// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

import java.net.Socket;
import java.nio.ByteBuffer;
import java.security.Principal;
import java.security.cert.Certificate;
import java.security.cert.CertificateException;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.List;
import javax.net.ssl.ExtendedSSLSession;
import javax.net.ssl.SNIServerName;
import javax.net.ssl.SSLEngine;
import javax.net.ssl.SSLEngineResult;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLSession;
import javax.net.ssl.SSLSessionContext;
import javax.net.ssl.X509ExtendedTrustManager;
import javax.net.ssl.X509TrustManager;

/**
 * The host name check of {@link NodeHost#trustManager(TlsTrust, String)}, done by Java's own trust
 * manager: after the chain is checked as the library asked, the chain is given again with an engine
 * whose handshake session names the host and which asks for endpoint identification ("HTTPS"), so
 * the JDK checks the name by the rules of its own TLS connections. Nothing of the rules is written
 * here; this class only says the result in words.
 */
final class TlsNames {
  private TlsNames() {}

  /** {@code chain}'s checks, then, for a server's chain and a non-null host, the name. */
  static X509ExtendedTrustManager checking(X509TrustManager chain, String host) {
    return new X509ExtendedTrustManager() {
      @Override
      public void checkClientTrusted(X509Certificate[] certs, String authType)
          throws CertificateException {
        chain.checkClientTrusted(certs, authType);
      }

      @Override
      public void checkClientTrusted(X509Certificate[] certs, String authType, Socket socket)
          throws CertificateException {
        if (chain instanceof X509ExtendedTrustManager e)
          e.checkClientTrusted(certs, authType, socket);
        else chain.checkClientTrusted(certs, authType);
      }

      @Override
      public void checkClientTrusted(X509Certificate[] certs, String authType, SSLEngine engine)
          throws CertificateException {
        if (chain instanceof X509ExtendedTrustManager e)
          e.checkClientTrusted(certs, authType, engine);
        else chain.checkClientTrusted(certs, authType);
      }

      @Override
      public void checkServerTrusted(X509Certificate[] certs, String authType)
          throws CertificateException {
        chain.checkServerTrusted(certs, authType);
        name(certs, authType);
      }

      // A library's own socket or engine seldom asks for endpoint identification (that is why
      // this trust manager exists): the name is checked after it, whatever it asked.
      @Override
      public void checkServerTrusted(X509Certificate[] certs, String authType, Socket socket)
          throws CertificateException {
        if (chain instanceof X509ExtendedTrustManager e)
          e.checkServerTrusted(certs, authType, socket);
        else chain.checkServerTrusted(certs, authType);
        name(certs, authType);
      }

      @Override
      public void checkServerTrusted(X509Certificate[] certs, String authType, SSLEngine engine)
          throws CertificateException {
        if (chain instanceof X509ExtendedTrustManager e)
          e.checkServerTrusted(certs, authType, engine);
        else chain.checkServerTrusted(certs, authType);
        name(certs, authType);
      }

      @Override
      public X509Certificate[] getAcceptedIssuers() {
        return chain.getAcceptedIssuers();
      }

      private void name(X509Certificate[] certs, String authType) throws CertificateException {
        if (host == null) return;
        if (certs == null || certs.length == 0)
          throw new CertificateException("The server at " + host + " showed no certificate.");
        if (!(chain instanceof X509ExtendedTrustManager e))
          throw new CertificateException(
              "The certificate of the server at "
                  + host
                  + " cannot be checked for its name: this server's trust manager cannot do it.");
        try {
          e.checkServerTrusted(certs, authType, new NamedEngine(host));
        } catch (CertificateException wrongName) {
          throw new CertificateException(words(certs[0], host), wrongName);
        }
      }
    };
  }

  /** The refusal, naming the host and the names the certificate is for. */
  static String words(X509Certificate cert, String host) {
    List<String> names = new ArrayList<>();
    try {
      var sans = cert.getSubjectAlternativeNames();
      if (sans != null)
        for (List<?> san : sans)
          if (san.size() >= 2
              && san.get(0) instanceof Integer type
              && (type == 2 || type == 7)
              && san.get(1) instanceof String n) names.add(n);
    } catch (java.security.cert.CertificateParsingException e) {
      // no names to say
    }
    if (names.isEmpty()) {
      String cn = commonName(cert);
      if (cn != null) names.add(cn);
    }
    return "The server at "
        + host
        + " showed a certificate for "
        + (names.isEmpty() ? "no name" : String.join(", ", names))
        + ", not for "
        + host
        + ": connect by a name the certificate has, or get a certificate for "
        + host
        + ".";
  }

  /** The most specific common name of the certificate's subject, for the words only; or null. */
  private static String commonName(X509Certificate cert) {
    try {
      var rdns = new javax.naming.ldap.LdapName(cert.getSubjectX500Principal().getName()).getRdns();
      String cn = null;
      for (var rdn : rdns)
        if (rdn.getType().equalsIgnoreCase("CN") && rdn.getValue() instanceof String v) cn = v;
      return cn;
    } catch (javax.naming.InvalidNameException e) {
      return null;
    }
  }

  /**
   * The least an engine needs for Java's trust manager to check a server's name: a handshake
   * session naming the host and asking nothing else, and endpoint identification. It never
   * handshakes. Its session's protocol is none, so the trust manager applies its default algorithm
   * constraints to the chain, not a handshake's (there was none here).
   */
  private static final class NamedEngine extends SSLEngine {
    private final Session session;

    NamedEngine(String host) {
      super(host, -1);
      this.session = new Session(host);
    }

    @Override
    public SSLSession getHandshakeSession() {
      return session;
    }

    @Override
    public SSLParameters getSSLParameters() {
      SSLParameters p = new SSLParameters();
      p.setEndpointIdentificationAlgorithm("HTTPS");
      return p;
    }

    @Override
    public SSLSession getSession() {
      return session;
    }

    @Override
    public SSLEngineResult wrap(ByteBuffer[] src, int offset, int length, ByteBuffer dst) {
      throw new UnsupportedOperationException("never handshakes");
    }

    @Override
    public SSLEngineResult unwrap(ByteBuffer src, ByteBuffer[] dsts, int offset, int length) {
      throw new UnsupportedOperationException("never handshakes");
    }

    @Override
    public Runnable getDelegatedTask() {
      return null;
    }

    @Override
    public void closeInbound() {}

    @Override
    public boolean isInboundDone() {
      return true;
    }

    @Override
    public void closeOutbound() {}

    @Override
    public boolean isOutboundDone() {
      return true;
    }

    @Override
    public String[] getSupportedCipherSuites() {
      return new String[0];
    }

    @Override
    public String[] getEnabledCipherSuites() {
      return new String[0];
    }

    @Override
    public void setEnabledCipherSuites(String[] suites) {}

    @Override
    public String[] getSupportedProtocols() {
      return new String[0];
    }

    @Override
    public String[] getEnabledProtocols() {
      return new String[0];
    }

    @Override
    public void setEnabledProtocols(String[] protocols) {}

    @Override
    public void beginHandshake() {}

    @Override
    public SSLEngineResult.HandshakeStatus getHandshakeStatus() {
      return SSLEngineResult.HandshakeStatus.NOT_HANDSHAKING;
    }

    @Override
    public void setUseClientMode(boolean mode) {}

    @Override
    public boolean getUseClientMode() {
      return true;
    }

    @Override
    public void setNeedClientAuth(boolean need) {}

    @Override
    public boolean getNeedClientAuth() {
      return false;
    }

    @Override
    public void setWantClientAuth(boolean want) {}

    @Override
    public boolean getWantClientAuth() {
      return false;
    }

    @Override
    public void setEnableSessionCreation(boolean flag) {}

    @Override
    public boolean getEnableSessionCreation() {
      return false;
    }
  }

  /** A handshake session that only names the peer's host. */
  private static final class Session extends ExtendedSSLSession {
    private final String host;

    Session(String host) {
      this.host = host;
    }

    @Override
    public String getPeerHost() {
      return host;
    }

    @Override
    public int getPeerPort() {
      return -1;
    }

    @Override
    public String getProtocol() {
      return "NONE";
    }

    @Override
    public List<SNIServerName> getRequestedServerNames() {
      return List.of();
    }

    @Override
    public List<byte[]> getStatusResponses() {
      return List.of();
    }

    @Override
    public String[] getLocalSupportedSignatureAlgorithms() {
      return new String[0];
    }

    @Override
    public String[] getPeerSupportedSignatureAlgorithms() {
      return new String[0];
    }

    @Override
    public byte[] getId() {
      return new byte[0];
    }

    @Override
    public SSLSessionContext getSessionContext() {
      return null;
    }

    @Override
    public long getCreationTime() {
      return 0;
    }

    @Override
    public long getLastAccessedTime() {
      return 0;
    }

    @Override
    public void invalidate() {}

    @Override
    public boolean isValid() {
      return false;
    }

    @Override
    public void putValue(String name, Object value) {}

    @Override
    public Object getValue(String name) {
      return null;
    }

    @Override
    public void removeValue(String name) {}

    @Override
    public String[] getValueNames() {
      return new String[0];
    }

    @Override
    public Certificate[] getPeerCertificates() {
      return null;
    }

    @Override
    public Certificate[] getLocalCertificates() {
      return null;
    }

    @Override
    public Principal getPeerPrincipal() {
      return null;
    }

    @Override
    public Principal getLocalPrincipal() {
      return null;
    }

    @Override
    public String getCipherSuite() {
      return "SSL_NULL_WITH_NULL_NULL";
    }

    @Override
    public int getPacketBufferSize() {
      return 16709;
    }

    @Override
    public int getApplicationBufferSize() {
      return 16384;
    }
  }
}
