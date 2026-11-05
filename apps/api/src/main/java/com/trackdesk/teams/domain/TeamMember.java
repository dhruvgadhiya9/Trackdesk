package com.trackdesk.teams.domain;

import com.trackdesk.platform.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "team_member")
public class TeamMember extends TenantScopedEntity {

  @Column(nullable = false, updatable = false)
  private UUID teamId;

  @Column(nullable = false, updatable = false)
  private UUID userId;

  protected TeamMember() {}

  public TeamMember(UUID teamId, UUID userId) {
    this.teamId = teamId;
    this.userId = userId;
  }

  public UUID getTeamId() {
    return teamId;
  }

  public UUID getUserId() {
    return userId;
  }
}
