package com.trackdesk.teams.infrastructure;

import com.trackdesk.teams.domain.Team;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TeamRepository extends JpaRepository<Team, UUID> {}
