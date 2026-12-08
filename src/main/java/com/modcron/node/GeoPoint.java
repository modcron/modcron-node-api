// SPDX-License-Identifier: Apache-2.0
package com.modcron.node;

/**
 * A place on Earth in decimal degrees (since Node API 0.5): the server's location ({@code
 * host.location()}, setting {@code modcron.location}), for nodes that need one, such as a Schedule
 * that follows sunrise and sunset.
 *
 * @param latitude from -90 (south) to 90 (north)
 * @param longitude from -180 (west) to 180 (east)
 */
public record GeoPoint(double latitude, double longitude) {
  public GeoPoint {
    if (!(latitude >= -90 && latitude <= 90))
      throw new IllegalArgumentException("A latitude is from -90 to 90, not " + latitude);
    if (!(longitude >= -180 && longitude <= 180))
      throw new IllegalArgumentException("A longitude is from -180 to 180, not " + longitude);
  }
}
