package com.trackdesk.teams;

import static org.assertj.core.api.Assertions.assertThat;

import com.trackdesk.assets.domain.AssetType;
import com.trackdesk.teams.domain.WorkingHoursRules;
import com.trackdesk.teams.domain.WorkingHoursRules.Slot;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkingHoursRulesUnitTest {

  static Slot slot(int day, String from, String to) {
    return new Slot(day, LocalTime.parse(from), LocalTime.parse(to));
  }

  @Test
  void validWeek() {
    assertThat(
            WorkingHoursRules.validate(
                List.of(
                    slot(1, "08:00", "12:00"),
                    slot(1, "13:00", "17:00"),
                    slot(2, "08:00", "17:00"))))
        .isEmpty();
  }

  @Test
  void adjacentSlotsDoNotOverlap() {
    assertThat(
            WorkingHoursRules.validate(
                List.of(slot(1, "08:00", "12:00"), slot(1, "12:00", "16:00"))))
        .isEmpty();
  }

  @Test
  void overlapDetectedRegardlessOfOrder() {
    assertThat(
            WorkingHoursRules.validate(
                List.of(slot(3, "16:00", "18:00"), slot(3, "08:00", "17:00"))))
        .singleElement()
        .asString()
        .contains("overlaps");
  }

  @Test
  void endMustBeAfterStart() {
    assertThat(WorkingHoursRules.validate(List.of(slot(5, "17:00", "08:00")))).isNotEmpty();
  }

  @Test
  void assetTypeParsingIsLenientAndStandardDerived() {
    assertThat(AssetType.parse("Emergency light")).contains(AssetType.EMERGENCY_LIGHT);
    assertThat(AssetType.parse("EXIT-SIGN")).contains(AssetType.EXIT_SIGN);
    assertThat(AssetType.parse("flux capacitor")).isEmpty();
    assertThat(AssetType.SMOKE_DETECTOR.standard()).isEqualTo(AssetType.Standard.BS5839);
    assertThat(AssetType.CENTRAL_BATTERY.standard()).isEqualTo(AssetType.Standard.BS5266);
  }
}
