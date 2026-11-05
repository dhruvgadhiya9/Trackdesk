package com.trackdesk.teams.domain;

import com.trackdesk.platform.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "working_hours")
public class WorkingHoursSlot extends TenantScopedEntity {

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false)
  private short dayOfWeek;

  @Column(nullable = false)
  private LocalTime startsAt;

  @Column(nullable = false)
  private LocalTime endsAt;

  protected WorkingHoursSlot() {}

  public WorkingHoursSlot(UUID userId, WorkingHoursRules.Slot slot) {
    this.userId = userId;
    this.dayOfWeek = (short) slot.dayOfWeek();
    this.startsAt = slot.startsAt();
    this.endsAt = slot.endsAt();
  }

  public UUID getUserId() {
    return userId;
  }

  public int getDayOfWeek() {
    return dayOfWeek;
  }

  public LocalTime getStartsAt() {
    return startsAt;
  }

  public LocalTime getEndsAt() {
    return endsAt;
  }
}
