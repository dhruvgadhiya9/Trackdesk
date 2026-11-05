package com.trackdesk.teams.infrastructure;

import com.trackdesk.teams.domain.TeamMember;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamMemberRepository extends JpaRepository<TeamMember, UUID> {
  List<TeamMember> findByTeamId(UUID teamId);

  List<TeamMember> findByUserId(UUID userId);

  void deleteByTeamId(UUID teamId);
}
