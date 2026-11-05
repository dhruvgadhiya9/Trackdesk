package com.trackdesk.teams.domain;

import com.trackdesk.platform.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "technician_skill")
public class TechnicianSkill extends TenantScopedEntity {

  @Column(nullable = false, updatable = false)
  private UUID userId;

  @Column(nullable = false, updatable = false)
  private String skill;

  protected TechnicianSkill() {}

  public TechnicianSkill(UUID userId, String skill) {
    this.userId = userId;
    this.skill = skill;
  }

  public UUID getUserId() {
    return userId;
  }

  public String getSkill() {
    return skill;
  }
}
