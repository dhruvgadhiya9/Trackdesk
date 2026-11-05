package com.trackdesk.teams.domain;

import com.trackdesk.platform.persistence.TenantScopedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "team")
public class Team extends TenantScopedEntity {

  @Column(nullable = false)
  private String name;

  @CreationTimestamp
  @Column(nullable = false, updatable = false)
  private Instant createdAt;

  @UpdateTimestamp
  @Column(nullable = false)
  private Instant updatedAt;

  protected Team() {}

  public Team(String name) {
    rename(name);
  }

  public final void rename(String newName) {
    if (newName == null || newName.isBlank()) {
      throw new IllegalArgumentException("Team name is required");
    }
    this.name = newName.trim();
  }

  public String getName() {
    return name;
  }
}
