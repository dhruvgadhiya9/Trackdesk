package com.trackdesk.assets.domain;

import java.util.Locale;
import java.util.Optional;

/** Equipment types and the statutory standard each falls under (PRD 03). */
public enum AssetType {
  FIRE_ALARM_PANEL(Standard.BS5839),
  SMOKE_DETECTOR(Standard.BS5839),
  HEAT_DETECTOR(Standard.BS5839),
  CALL_POINT(Standard.BS5839),
  SOUNDER(Standard.BS5839),
  BEACON(Standard.BS5839),
  EMERGENCY_LIGHT(Standard.BS5266),
  EXIT_SIGN(Standard.BS5266),
  CENTRAL_BATTERY(Standard.BS5266),
  OTHER(Standard.OTHER);

  public enum Standard {
    BS5839,
    BS5266,
    OTHER
  }

  private final Standard standard;

  AssetType(Standard standard) {
    this.standard = standard;
  }

  public Standard standard() {
    return standard;
  }

  /** Wire value, e.g. "emergency_light". */
  public String wire() {
    return name().toLowerCase(Locale.ROOT);
  }

  /**
   * Lenient parse for CSV input: accepts "Emergency light", "emergency_light", "EMERGENCY-LIGHT".
   */
  public static Optional<AssetType> parse(String raw) {
    if (raw == null || raw.isBlank()) {
      return Optional.empty();
    }
    String normalised = raw.trim().toUpperCase(Locale.ROOT).replaceAll("[\\s-]+", "_");
    try {
      return Optional.of(valueOf(normalised));
    } catch (IllegalArgumentException e) {
      return Optional.empty();
    }
  }
}
