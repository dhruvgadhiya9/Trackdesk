package com.trackdesk.teams.infrastructure;

import com.trackdesk.teams.domain.TechnicianSkill;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TechnicianSkillRepository extends JpaRepository<TechnicianSkill, UUID> {
  List<TechnicianSkill> findByUserIdOrderBySkill(UUID userId);

  void deleteByUserId(UUID userId);
}
