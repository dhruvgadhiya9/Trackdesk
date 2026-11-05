package com.trackdesk.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.trackdesk.support.TestJwts.TestUser;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/** Helpers to create fixtures through the API (and, for not-yet-built modules, via SQL). */
public class ApiCalls {

  private final MockMvc mvc;
  private final ObjectMapper json;
  private final TestTenants tenants;

  public ApiCalls(MockMvc mvc, ObjectMapper json, TestTenants tenants) {
    this.mvc = mvc;
    this.json = json;
    this.tenants = tenants;
  }

  public UUID postForId(TestUser as, String path, Object body) throws Exception {
    String response =
        mvc.perform(
                post(path)
                    .header("Authorization", tenants.bearer(as))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(body)))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getContentAsString();
    return UUID.fromString(json.readTree(response).get("id").asText());
  }

  public UUID customer(TestUser as, String name) throws Exception {
    return postForId(as, "/v1/customers", Map.of("name", name));
  }

  public UUID site(TestUser as, UUID customerId, String name) throws Exception {
    return postForId(
        as,
        "/v1/sites",
        Map.of(
            "customerId",
            customerId.toString(),
            "name",
            name,
            "location",
            Map.of("latitude", 53.8, "longitude", -1.55)));
  }

  public UUID asset(TestUser as, UUID siteId, String type) throws Exception {
    return postForId(as, "/v1/assets", Map.of("siteId", siteId.toString(), "assetType", type));
  }

  /**
   * Jobs arrive in Sprint 2; until then tests that need "a job assigned to a field worker" insert
   * one directly as the container superuser (synthetic data).
   */
  public static void assignJobViaSql(TestUser worker, UUID customerId, UUID siteId)
      throws Exception {
    var pg = PostgresContainer.get();
    try (Connection c =
            DriverManager.getConnection(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
        PreparedStatement ps =
            c.prepareStatement(
                """
                insert into job (tenant_id, customer_id, site_id, reference, job_type, status, assigned_user_id)
                values (?, ?, ?, ?, 'service', 'scheduled', ?)
                """)) {
      ps.setObject(1, worker.tenantId());
      ps.setObject(2, customerId);
      ps.setObject(3, siteId);
      ps.setString(4, "JOB-" + UUID.randomUUID().toString().substring(0, 8));
      ps.setObject(5, worker.userId());
      ps.executeUpdate();
    }
  }
}
