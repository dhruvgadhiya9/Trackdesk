package com.trackdesk.teams.api;

import com.trackdesk.contracts.api.TeamsApi;
import com.trackdesk.contracts.model.CreateTeamRequestDto;
import com.trackdesk.contracts.model.SkillDto;
import com.trackdesk.contracts.model.TeamDto;
import com.trackdesk.contracts.model.TechnicianProfileDto;
import com.trackdesk.contracts.model.WorkingHoursDto;
import com.trackdesk.platform.security.Permission;
import com.trackdesk.teams.application.TeamService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TeamsController implements TeamsApi {

  private final TeamService service;

  public TeamsController(TeamService service) {
    this.service = service;
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.TEAMS_READ + "')")
  public ResponseEntity<List<TeamDto>> listTeams() {
    return ResponseEntity.ok(service.listTeams());
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.TEAMS_WRITE + "')")
  public ResponseEntity<TeamDto> createTeam(CreateTeamRequestDto request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(service.create(request));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.TEAMS_WRITE + "')")
  public ResponseEntity<TeamDto> updateTeam(UUID teamId, CreateTeamRequestDto request) {
    return ResponseEntity.ok(service.update(teamId, request));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.TEAMS_WRITE + "')")
  public ResponseEntity<List<TechnicianProfileDto>> listTechnicians() {
    return ResponseEntity.ok(service.listTechnicians());
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.TEAMS_WRITE + "')")
  public ResponseEntity<TechnicianProfileDto> setWorkingHours(
      UUID userId, List<WorkingHoursDto> request) {
    return ResponseEntity.ok(service.setWorkingHours(userId, request));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.TEAMS_WRITE + "')")
  public ResponseEntity<TechnicianProfileDto> setSkills(UUID userId, Set<SkillDto> request) {
    return ResponseEntity.ok(service.setSkills(userId, List.copyOf(request)));
  }
}
