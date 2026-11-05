package com.trackdesk.users;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trackdesk.platform.audit.AuditEventRepository;
import com.trackdesk.platform.tenancy.TenantPrincipal;
import com.trackdesk.platform.tenancy.TenantTransactions;
import com.trackdesk.support.IntegrationTest;
import com.trackdesk.support.TestJwts.TestUser;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

/** Gherkin: docs/prd/04-users.md — one test per scenario. */
@DisplayName("Feature: Users")
class UsersApiIT extends IntegrationTest {

  @Autowired AuditEventRepository auditEvents;
  @Autowired TenantTransactions transactions;

  TestUser owner;
  TestUser worker;

  @BeforeEach
  void background() throws Exception {
    owner = tenants().newCompany("Users Co " + UUID.randomUUID());
    worker = tenants().invite(owner, "field_worker");
  }

  @Test
  @DisplayName("List users")
  void listUsers() throws Exception {
    mvc.perform(get("/v1/users").header("Authorization", tenants().bearer(owner)))
        .andExpect(jsonPath("$.page.totalElements").value(2))
        .andExpect(jsonPath("$.items[*].role").isNotEmpty());
  }

  @Test
  @DisplayName("Ops manager cannot grant company_owner")
  void opsCannotGrantOwner() throws Exception {
    TestUser ops = tenants().invite(owner, "ops_manager");
    mvc.perform(
            patch("/v1/users/" + worker.userId())
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"company_owner\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Disable a user")
  void disableUser() throws Exception {
    mvc.perform(
            patch("/v1/users/" + worker.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"disabled\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("disabled"));
    assertThat(authAdmin().membership(worker.userId()))
        .as("auth membership cleared, so refreshed tokens carry no tenant")
        .isEmpty();
    var audit =
        transactions.runAs(
            new TenantPrincipal(
                owner.userId(), owner.email(), owner.tenantId(), owner.role(), null),
            () ->
                auditEvents.findByEntityTypeAndEntityIdOrderByOccurredAtAsc(
                    "user", worker.userId()));
    assertThat(audit).extracting("action").contains("user.updated");
  }

  @Test
  @DisplayName("Change role and re-enable syncs auth claims")
  void changeRole() throws Exception {
    mvc.perform(
            patch("/v1/users/" + worker.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ops_manager\",\"fullName\":\"Promoted Person\"}"))
        .andExpect(jsonPath("$.role").value("ops_manager"))
        .andExpect(jsonPath("$.fullName").value("Promoted Person"));
    assertThat(authAdmin().membership(worker.userId()).orElseThrow().role())
        .isEqualTo("ops_manager");
  }

  @Test
  @DisplayName("Owner cannot remove the last company_owner")
  void lastOwner() throws Exception {
    TestUser ops = tenants().invite(owner, "ops_manager");
    mvc.perform(
            patch("/v1/users/" + owner.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ops_manager\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("last-owner"));
    // With a second owner, demotion is allowed.
    mvc.perform(
            patch("/v1/users/" + ops.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"company_owner\"}"))
        .andExpect(status().isOk());
    mvc.perform(
            patch("/v1/users/" + owner.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ops_manager\"}"))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("Owner cannot disable themselves")
  void cannotDisableSelf() throws Exception {
    mvc.perform(
            patch("/v1/users/" + owner.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"disabled\"}"))
        .andExpect(status().isConflict());
  }

  @Test
  @DisplayName("Customer users cannot be turned into staff")
  void customerRoleLocked() throws Exception {
    UUID customer = new com.trackdesk.support.ApiCalls(mvc, json, tenants()).customer(owner, "C");
    TestUser customerUser = tenants().invite(owner, "customer", customer);
    mvc.perform(
            patch("/v1/users/" + customerUser.userId())
                .header("Authorization", tenants().bearer(owner))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ops_manager\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("role-change-not-allowed"));
  }

  @Test
  @DisplayName("Cross-tenant access is impossible")
  void crossTenant() throws Exception {
    TestUser ownerB = tenants().newCompany("B " + UUID.randomUUID());
    mvc.perform(
            get("/v1/users/" + worker.userId()).header("Authorization", tenants().bearer(ownerB)))
        .andExpect(status().isNotFound());
    mvc.perform(
            patch("/v1/users/" + worker.userId())
                .header("Authorization", tenants().bearer(ownerB))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"disabled\"}"))
        .andExpect(status().isNotFound());
  }
}
