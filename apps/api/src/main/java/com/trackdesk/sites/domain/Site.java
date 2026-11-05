package com.trackdesk.sites.domain;

import com.trackdesk.platform.persistence.Address;
import com.trackdesk.platform.persistence.TenantScopedEntity;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

/** A customer's site. Location drives geofenced arrival; no location = geofence disabled. */
@Entity
@Table(name = "site")
public class Site extends TenantScopedEntity {

  public enum Status {
    ACTIVE,
    ARCHIVED
  }

  public enum LocationSource {
    GEOCODED,
    MANUAL
  }

  @Column(nullable = false, updatable = false)
  private UUID customerId;

  @Column(nullable = false)
  private String name;

  @Embedded
  @AttributeOverrides({
    @AttributeOverride(name = "line1", column = @Column(name = "address_line1")),
    @AttributeOverride(name = "line2", column = @Column(name = "address_line2")),
    @AttributeOverride(name = "city", column = @Column(name = "city")),
    @AttributeOverride(name = "postcode", column = @Column(name = "postcode"))
  })
  private Address address;

  @JdbcTypeCode(SqlTypes.GEOGRAPHY)
  @Column(columnDefinition = "geography(Point,4326)")
  private Point location;

  @Column(name = "location_source")
  @Enumerated(EnumType.STRING)
  private LocationSourceColumn locationSource;

  private String accessNotes;

  @Column(nullable = false)
  @Enumerated(EnumType.STRING)
  private StatusColumn status;

  @Version private Long version;

  @CreationTimestamp
  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(nullable = false)
  private Instant updatedAt;

  protected Site() {}

  public static Site create(UUID customerId, SiteDetails details) {
    Site s = new Site();
    s.customerId = customerId;
    s.status = StatusColumn.active;
    s.apply(details);
    return s;
  }

  public void update(SiteDetails details, long expectedVersion) {
    if (version != null && version != expectedVersion) {
      throw new StaleSiteException(getId());
    }
    apply(details);
  }

  public void archive() {
    status = StatusColumn.archived;
  }

  /** Sets the location; a null point clears it (geofence disabled). */
  public void locate(Point point, LocationSource source) {
    this.location = point;
    this.locationSource =
        point == null ? null : LocationSourceColumn.valueOf(source.name().toLowerCase());
  }

  private void apply(SiteDetails d) {
    this.name = d.name().trim();
    this.address = d.address();
    this.accessNotes =
        d.accessNotes() == null || d.accessNotes().isBlank() ? null : d.accessNotes();
  }

  public UUID getCustomerId() {
    return customerId;
  }

  public String getName() {
    return name;
  }

  public Address getAddress() {
    return address;
  }

  public Point getLocation() {
    return location;
  }

  public LocationSource getLocationSource() {
    return locationSource == null
        ? null
        : LocationSource.valueOf(locationSource.name().toUpperCase());
  }

  public String getAccessNotes() {
    return accessNotes;
  }

  public Status getStatus() {
    return Status.valueOf(status.name().toUpperCase());
  }

  public Long getVersion() {
    return version;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  /** Lower-case column values matching the DB check constraints. */
  enum StatusColumn {
    active,
    archived
  }

  enum LocationSourceColumn {
    geocoded,
    manual
  }

  /** Editable fields. */
  public record SiteDetails(String name, Address address, String accessNotes) {
    public SiteDetails {
      if (name == null || name.isBlank()) {
        throw new IllegalArgumentException("Site name is required");
      }
    }
  }

  public static class StaleSiteException extends RuntimeException {
    public StaleSiteException(UUID id) {
      super("Site " + id + " was modified by someone else");
    }
  }
}
