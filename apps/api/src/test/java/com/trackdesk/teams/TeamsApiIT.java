package com.trackdesk.teams;

import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trackdesk.support.ApiCalls;
import com.trackdesk.support.IntegrationTest;
import com.trackdesk.support.TestJwts.TestUser;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Gherkin: docs/prd/05-teams.md — one test per scenario. */
@DisplayName("Feature: Teams")
class TeamsApiIT extends IntegrationTest {

  TestUser owner;
  TestUser ops;
  TestUser worker1;
  TestUser worker2;

  @BeforeEach
  void background() throws Exception {
    owner = tenants().newCompany("Teams Co " + UUID.randomUUID());
    ops = tenants().invite(owner, "ops_manager");
    worker1 = tenants().invite(owner, "field_worker");
    worker2 = tenants().invite(owner, "field_worker");
  }

  @Test
  @DisplayName("Create a team and add members")
  void createTeam() throws Exception {
    mvc.perform(
            post("/v1/teams")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "name",
                            "North",
                            "memberIds",
                            List.of(worker1.userId().toString(), worker2.userId().toString())))))
        .andExpect(status().isCreated())
        .andExpect(
            jsonPath(
                "$.memberIds",
                containsInAnyOrder(worker1.userId().toString(), worker2.userId().toString())));
    mvc.perform(get("/v1/teams").header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].memberIds", hasSize(2)));
  }

  @Test
  @DisplayName("Duplicate team names are rejected")
  void duplicateName() throws Exception {
    new ApiCalls(mvc, json, tenants()).postForId(ops, "/v1/teams", Map.of("name", "North"));
    mvc.perform(
            post("/v1/teams")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"north\"}"))
        .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("Only field workers and ops managers can be members")
  void customerCannotBeMember() throws Exception {
    UUID customer = new ApiCalls(mvc, json, tenants()).customer(ops, "Cust");
    TestUser customerUser = tenants().invite(owner, "customer", customer);
    mvc.perform(
            post("/v1/teams")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "name", "X", "memberIds", List.of(customerUser.userId().toString())))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid-member"));
  }

  @Test
  @DisplayName("Update team replaces members")
  void updateMembers() throws Exception {
    UUID team =
        new ApiCalls(mvc, json, tenants())
            .postForId(
                ops,
                "/v1/teams",
                Map.of("name", "South", "memberIds", List.of(worker1.userId().toString())));
    mvc.perform(
            put("/v1/teams/" + team)
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "name",
                            "South West",
                            "memberIds",
                            List.of(worker2.userId().toString())))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("South West"))
        .andExpect(jsonPath("$.memberIds", containsInAnyOrder(worker2.userId().toString())));
  }

  @Test
  @DisplayName("Set working hours")
  void setWorkingHours() throws Exception {
    mvc.perform(
            put("/v1/technicians/" + worker1.userId() + "/working-hours")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content("[{\"dayOfWeek\":1,\"startsAt\":\"08:00\",\"endsAt\":\"17:00\"}]"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.workingHours[0].startsAt").value("08:00"))
        .andExpect(jsonPath("$.workingHours[0].endsAt").value("17:00"));
  }

  @Test
  @DisplayName("Overlapping working hours are rejected")
  void overlapRejected() throws Exception {
    mvc.perform(
            put("/v1/technicians/" + worker1.userId() + "/working-hours")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "[{\"dayOfWeek\":1,\"startsAt\":\"08:00\",\"endsAt\":\"17:00\"},"
                        + "{\"dayOfWeek\":1,\"startsAt\":\"16:00\",\"endsAt\":\"18:00\"}]"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("invalid-working-hours"));
  }

  @Test
  @DisplayName("Set skills; technician list shows skills, hours and teams")
  void skillsAndTechnicianList() throws Exception {
    mvc.perform(
            put("/v1/technicians/" + worker1.userId() + "/skills")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content("[\"BS5839\",\"BS5266\"]"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.skills", containsInAnyOrder("BS5839", "BS5266")));
    mvc.perform(get("/v1/technicians").header("Authorization", tenants().bearer(ops)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(3))) // ops + 2 workers; owner is not a technician
        .andExpect(
            jsonPath(
                "$[?(@.userId == '" + worker1.userId() + "')].skills[*]",
                containsInAnyOrder("BS5839", "BS5266")));
  }

  @Test
  @DisplayName("Field worker sees only own team and cannot manage teams")
  void fieldWorkerView() throws Exception {
    ApiCalls api = new ApiCalls(mvc, json, tenants());
    api.postForId(
        ops,
        "/v1/teams",
        Map.of("name", "Mine", "memberIds", List.of(worker1.userId().toString())));
    api.postForId(
        ops,
        "/v1/teams",
        Map.of("name", "Not mine", "memberIds", List.of(worker2.userId().toString())));
    mvc.perform(get("/v1/teams").header("Authorization", tenants().bearer(worker1)))
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].name").value("Mine"));
    mvc.perform(
            post("/v1/teams")
                .header("Authorization", tenants().bearer(worker1))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Rogue\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Cross-tenant: cannot add a user from tenant B to my team")
  void crossTenantMember() throws Exception {
    TestUser ownerB = tenants().newCompany("B " + UUID.randomUUID());
    TestUser workerB = tenants().invite(ownerB, "field_worker");
    mvc.perform(
            post("/v1/teams")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "name", "Poach", "memberIds", List.of(workerB.userId().toString())))))
        .andExpect(status().isNotFound());
  }
}
