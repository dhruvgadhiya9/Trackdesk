package com.trackdesk.teams.domain;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Pure validation of a technician's weekly working hours (PRD 05). Times are Europe/London. */
public final class WorkingHoursRules {

  private WorkingHoursRules() {}

  public record Slot(int dayOfWeek, LocalTime startsAt, LocalTime endsAt) {}

  /** Returns human-readable problems; empty means valid. */
  public static List<String> validate(List<Slot> slots) {
    List<String> problems = new ArrayList<>();
    for (Slot s : slots) {
      if (s.dayOfWeek() < 1 || s.dayOfWeek() > 7) {
        problems.add("dayOfWeek must be 1-7");
      }
      if (!s.endsAt().isAfter(s.startsAt())) {
        problems.add("Day " + s.dayOfWeek() + ": end must be after start");
      }
    }
    List<Slot> sorted =
        slots.stream()
            .sorted(Comparator.comparingInt(Slot::dayOfWeek).thenComparing(Slot::startsAt))
            .toList();
    for (int i = 1; i < sorted.size(); i++) {
      Slot prev = sorted.get(i - 1);
      Slot cur = sorted.get(i);
      if (prev.dayOfWeek() == cur.dayOfWeek() && cur.startsAt().isBefore(prev.endsAt())) {
        problems.add(
            "Day "
                + cur.dayOfWeek()
                + ": "
                + cur.startsAt()
                + "-"
                + cur.endsAt()
                + " overlaps "
                + prev.startsAt()
                + "-"
                + prev.endsAt());
      }
    }
    return problems;
  }
}
