package com.trackdesk.platform.persistence;

import com.trackdesk.contracts.model.GeoPointDto;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

/**
 * WGS84 (SRID 4326) points for PostGIS {@code geography(Point,4326)} columns. JTS order is x =
 * longitude, y = latitude.
 */
public final class GeoPoints {

  public static final int WGS84 = 4326;
  private static final GeometryFactory FACTORY = new GeometryFactory(new PrecisionModel(), WGS84);

  private GeoPoints() {}

  public static Point of(double latitude, double longitude) {
    if (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180) {
      throw new IllegalArgumentException("Coordinates out of range");
    }
    return FACTORY.createPoint(new Coordinate(longitude, latitude));
  }

  public static Point fromDto(GeoPointDto dto) {
    return dto == null ? null : of(dto.getLatitude(), dto.getLongitude());
  }

  public static GeoPointDto toDto(Point point) {
    return point == null ? null : new GeoPointDto().latitude(point.getY()).longitude(point.getX());
  }
}
