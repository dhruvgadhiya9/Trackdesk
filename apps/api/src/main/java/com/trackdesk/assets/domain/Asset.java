package com.trackdesk.assets.domain;

import com.trackdesk.platform.persistence.TenantScopedEntity;
import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;
import org.locationtech.jts.geom.Point;

/** A piece of BS 5839 / BS 5266 equipment at a site. Decommissioned, never deleted. */
@Entity
@Table(name = "asset")
public class Asset extends TenantScopedEntity {

  public enum Status {
    ACTIVE,
    DECOMMISSIONED
  }

  @Column(nullable = false, updatable = false)
  private UUID siteId;

  @Column(nullable = false, updatable = false)
  @Convert(converter = TypeConverter.class)
  private AssetType assetType;

  @Column(nullable = false, updatable = false)
  @Convert(converter = StandardConverter.class)
  private AssetType.Standard standard;

  private String manufacturer;
  private String model;
  private String serialNumber;
  private String locationDescription;

  @JdbcTypeCode(SqlTypes.GEOGRAPHY)
  @Column(columnDefinition = "geography(Point,4326)")
  private Point location;

  private LocalDate installedOn;

  @Column(nullable = false)
  @Convert(converter = StatusConverter.class)
  private Status status;

  @Version private Long version;

  @CreationTimestamp
  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(nullable = false)
  private Instant updatedAt;

  protected Asset() {}

  /** The standard is always derived from the type (PRD 03: "Standard is derived from type"). */
  public static Asset register(UUID siteId, AssetType type, AssetDetails details) {
    Asset a = new Asset();
    a.siteId = siteId;
    a.assetType = type;
    a.standard = type.standard();
    a.status = Status.ACTIVE;
    a.apply(details);
    return a;
  }

  public void update(AssetDetails details, Status newStatus, long expectedVersion) {
    if (version != null && version != expectedVersion) {
      throw new StaleAssetException(getId());
    }
    apply(details);
    this.status = newStatus;
  }

  private void apply(AssetDetails d) {
    this.manufacturer = blank(d.manufacturer());
    this.model = blank(d.model());
    this.serialNumber = blank(d.serialNumber());
    this.locationDescription = blank(d.locationDescription());
    this.location = d.location();
    this.installedOn = d.installedOn();
  }

  private static String blank(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  public UUID getSiteId() {
    return siteId;
  }

  public AssetType getAssetType() {
    return assetType;
  }

  public AssetType.Standard getStandard() {
    return standard;
  }

  public String getManufacturer() {
    return manufacturer;
  }

  public String getModel() {
    return model;
  }

  public String getSerialNumber() {
    return serialNumber;
  }

  public String getLocationDescription() {
    return locationDescription;
  }

  public Point getLocation() {
    return location;
  }

  public LocalDate getInstalledOn() {
    return installedOn;
  }

  public Status getStatus() {
    return status;
  }

  public Long getVersion() {
    return version;
  }

  public record AssetDetails(
      String manufacturer,
      String model,
      String serialNumber,
      String locationDescription,
      Point location,
      LocalDate installedOn) {}

  public static class StaleAssetException extends RuntimeException {
    public StaleAssetException(UUID id) {
      super("Asset " + id + " was modified by someone else");
    }
  }

  public static class TypeConverter implements AttributeConverter<AssetType, String> {
    @Override
    public String convertToDatabaseColumn(AssetType t) {
      return t == null ? null : t.wire();
    }

    @Override
    public AssetType convertToEntityAttribute(String v) {
      return v == null ? null : AssetType.valueOf(v.toUpperCase(Locale.ROOT));
    }
  }

  public static class StandardConverter implements AttributeConverter<AssetType.Standard, String> {
    @Override
    public String convertToDatabaseColumn(AssetType.Standard s) {
      return s == null ? null : s.name();
    }

    @Override
    public AssetType.Standard convertToEntityAttribute(String v) {
      return v == null ? null : AssetType.Standard.valueOf(v);
    }
  }

  public static class StatusConverter implements AttributeConverter<Status, String> {
    @Override
    public String convertToDatabaseColumn(Status s) {
      return s == null ? null : s.name().toLowerCase(Locale.ROOT);
    }

    @Override
    public Status convertToEntityAttribute(String v) {
      return v == null ? null : Status.valueOf(v.toUpperCase(Locale.ROOT));
    }
  }
}
