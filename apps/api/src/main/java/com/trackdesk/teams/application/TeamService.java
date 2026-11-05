package com.trackdesk.teams.application;

import com.trackdesk.contracts.model.CreateTeamRequestDto;
import com.trackdesk.contracts.model.RoleDto;
import com.trackdesk.contracts.model.SkillDto;
import com.trackdesk.contracts.model.TeamDto;
import com.trackdesk.contracts.model.TechnicianProfileDto;
import com.trackdesk.contracts.model.WorkingHoursDto;
import com.trackdesk.platform.audit.Audited;
import com.trackdesk.platform.web.ApiException;
import com.trackdesk.teams.domain.Team;
import com.trackdesk.teams.domain.TeamMember;
import com.trackdesk.teams.domain.TechnicianSkill;
import com.trackdesk.teams.domain.WorkingHoursRules;
import com.trackdesk.teams.domain.WorkingHoursSlot;
import com.trackdesk.teams.infrastructure.TeamMemberRepository;
import com.trackdesk.teams.infrastructure.TeamRepository;
import com.trackdesk.teams.infrastructure.TechnicianSkillRepository;
import com.trackdesk.teams.infrastructure.WorkingHoursRepository;
import com.trackdesk.users.application.UserDirectory;
import com.trackdesk.users.application.UserDirectory.UserSummary;
import java.time.LocalTime;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Teams, technician skills and working hours (PRD 05). */
@Service
@Transactional
public class TeamService {

  private static final Set<String> MEMBER_ROLES = Set.of("field_worker", "ops_manager");

  private final TeamRepository teams;
  private final TeamMemberRepository members;
  private final TechnicianSkillRepository skills;
  private final WorkingHoursRepository hours;
  private final UserDirectory users;

  public TeamService(
      TeamRepository teams,
      TeamMemberRepository members,
      TechnicianSkillRepository skills,
      WorkingHoursRepository hours,
      UserDirectory users) {
    this.teams = teams;
    this.members = members;
    this.skills = skills;
    this.hours = hours;
    this.users = users;
  }

  /** Field workers only see teams they belong to (RLS). */
  @Transactional(readOnly = true)
  public List<TeamDto> listTeams() {
    Map<UUID, List<UUID>> byTeam =
        members.findAll().stream()
            .collect(
                Collectors.groupingBy(
                    TeamMember::getTeamId,
                    Collectors.mapping(TeamMember::getUserId, Collectors.toList())));
    return teams.findAll(Sort.by("name")).stream()
        .map(t -> toDto(t, byTeam.getOrDefault(t.getId(), List.of())))
        .toList();
  }

  @Audited(action = "team.created", entityType = "team")
  public TeamDto create(CreateTeamRequestDto request) {
    List<UUID> memberIds = validMembers(request.getMemberIds());
    Team team = teams.saveAndFlush(new Team(request.getName()));
    memberIds.forEach(u -> members.save(new TeamMember(team.getId(), u)));
    members.flush();
    return toDto(team, memberIds);
  }

  @Audited(action = "team.updated", entityType = "team")
  public TeamDto update(UUID teamId, CreateTeamRequestDto request) {
    Team team = teams.findById(teamId).orElseThrow(() -> ApiException.notFound("Team"));
    List<UUID> memberIds = validMembers(request.getMemberIds());
    team.rename(request.getName());
    members.deleteByTeamId(teamId);
    members.flush();
    memberIds.forEach(u -> members.save(new TeamMember(teamId, u)));
    teams.saveAndFlush(team);
    return toDto(team, memberIds);
  }

  @Transactional(readOnly = true)
  public List<TechnicianProfileDto> listTechnicians() {
    Map<UUID, List<UUID>> teamsByUser =
        members.findAll().stream()
            .collect(
                Collectors.groupingBy(
                    TeamMember::getUserId,
                    Collectors.mapping(TeamMember::getTeamId, Collectors.toList())));
    return users.technicians().stream()
        .map(u -> profile(u, teamsByUser.getOrDefault(u.id(), List.of())))
        .toList();
  }

  @Audited(action = "technician.working_hours_set", entityType = "user", idParam = "userId")
  public TechnicianProfileDto setWorkingHours(UUID userId, List<WorkingHoursDto> request) {
    UserSummary user = technician(userId);
    List<WorkingHoursRules.Slot> slots =
        request.stream()
            .map(
                h ->
                    new WorkingHoursRules.Slot(
                        h.getDayOfWeek(),
                        LocalTime.parse(h.getStartsAt()),
                        LocalTime.parse(h.getEndsAt())))
            .toList();
    List<String> problems = WorkingHoursRules.validate(slots);
    if (!problems.isEmpty()) {
      throw ApiException.badRequest("invalid-working-hours", String.join("; ", problems));
    }
    hours.deleteByUserId(userId);
    hours.flush();
    slots.forEach(s -> hours.save(new WorkingHoursSlot(userId, s)));
    hours.flush();
    return profile(user, teamIdsOf(userId));
  }

  @Audited(action = "technician.skills_set", entityType = "user", idParam = "userId")
  public TechnicianProfileDto setSkills(UUID userId, List<SkillDto> request) {
    UserSummary user = technician(userId);
    skills.deleteByUserId(userId);
    skills.flush();
    new LinkedHashSet<>(request)
        .forEach(s -> skills.save(new TechnicianSkill(userId, s.getValue())));
    skills.flush();
    return profile(user, teamIdsOf(userId));
  }

  private List<UUID> validMembers(List<UUID> requested) {
    if (requested == null) {
      return List.of();
    }
    List<UUID> unique = List.copyOf(new LinkedHashSet<>(requested));
    for (UUID id : unique) {
      UserSummary u = users.find(id).orElseThrow(() -> ApiException.notFound("User " + id));
      if (!MEMBER_ROLES.contains(u.role())) {
        throw ApiException.badRequest(
            "invalid-member", "Only field workers and ops managers can be team members");
      }
    }
    return unique;
  }

  private UserSummary technician(UUID userId) {
    UserSummary u = users.find(userId).orElseThrow(() -> ApiException.notFound("User"));
    if (!MEMBER_ROLES.contains(u.role())) {
      throw ApiException.badRequest(
          "not-a-technician", "User is not a field worker or ops manager");
    }
    return u;
  }

  private List<UUID> teamIdsOf(UUID userId) {
    return members.findByUserId(userId).stream().map(TeamMember::getTeamId).toList();
  }

  private TechnicianProfileDto profile(UserSummary u, List<UUID> teamIds) {
    return new TechnicianProfileDto()
        .userId(u.id())
        .email(u.email())
        .fullName(u.fullName())
        .role(RoleDto.fromValue(u.role()))
        .skills(
            skills.findByUserIdOrderBySkill(u.id()).stream()
                .map(s -> SkillDto.fromValue(s.getSkill()))
                .toList())
        .workingHours(
            hours.findByUserIdOrderByDayOfWeekAscStartsAtAsc(u.id()).stream()
                .map(
                    h ->
                        new WorkingHoursDto()
                            .dayOfWeek(h.getDayOfWeek())
                            .startsAt(h.getStartsAt().toString())
                            .endsAt(h.getEndsAt().toString()))
                .toList())
        .teamIds(teamIds);
  }

  private static TeamDto toDto(Team team, List<UUID> memberIds) {
    return new TeamDto().id(team.getId()).name(team.getName()).memberIds(memberIds);
  }
}
