// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * Whether a TLS connection a node makes checks the server's certificate (since Node API 0.5). The
 * host gives {@link #UNVERIFIED} only to a node whose type says so for its config ({@code
 * skipsTlsChecks(config, services)}); the draft check then warns, the node log says so when it
 * starts, and the running configuration marks the node.
 */
public enum TlsTrust {
  /** The certificate is checked: its chain against the authorities the server trusts, its name. */
  VERIFIED,

  /**
   * The certificate is not checked: any certificate is taken, whoever signed it, expired or not,
   * for whatever name. Protocol versions and ciphers are as for any connection, and a client
   * certificate the server offers is still offered. Anything sent can be read or changed on the
   * way: for a device on a network you trust, when its certificate cannot be put in the server's
   * trusted authorities.
   */
  UNVERIFIED
}
