package com.trackdesk.teams.infrastructure;

import com.trackdesk.teams.domain.WorkingHoursSlot;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WorkingHoursRepository extends JpaRepository<WorkingHoursSlot, UUID> {
  List<WorkingHoursSlot> findByUserIdOrderByDayOfWeekAscStartsAtAsc(UUID userId);

  void deleteByUserId(UUID userId);
}
