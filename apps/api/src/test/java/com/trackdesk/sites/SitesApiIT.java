package com.trackdesk.sites;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.trackdesk.support.ApiCalls;
import com.trackdesk.support.IntegrationTest;
import com.trackdesk.support.TestJwts.TestUser;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** Gherkin: docs/prd/02-sites.md — one test per scenario. */
@DisplayName("Feature: Sites")
class SitesApiIT extends IntegrationTest {

  TestUser owner;
  TestUser ops;
  ApiCalls api;
  UUID customer;

  @BeforeEach
  void background() throws Exception {
    owner = tenants().newCompany("Sites Co " + UUID.randomUUID());
    ops = tenants().invite(owner, "ops_manager");
    api = new ApiCalls(mvc, json, tenants());
    customer = api.customer(ops, "Northside Academy");
  }

  @Test
  @DisplayName("Create a site with geocoded location")
  void geocoded() throws Exception {
    mvc.perform(
            post("/v1/sites")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "customerId", customer.toString(),
                            "name", "Main Building",
                            "address", Map.of("line1", "1 Park Row", "postcode", "LS1 4AP")))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.customerId").value(customer.toString()))
        .andExpect(jsonPath("$.locationSource").value("geocoded"))
        .andExpect(jsonPath("$.location.latitude").value(53.7997))
        .andExpect(jsonPath("$.location.longitude").value(-1.5492))
        .andExpect(jsonPath("$.address.postcode").value("LS1 4AP"));
  }

  @Test
  @DisplayName("Manual pin overrides geocoding")
  void manualPin() throws Exception {
    String body =
        json.writeValueAsString(
            Map.of(
                "customerId", customer.toString(),
                "name", "Pinned",
                "address", Map.of("postcode", "LS1 4AP"),
                "location", Map.of("latitude", 51.5007, "longitude", -0.1246)));
    mvc.perform(
            post("/v1/sites")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.locationSource").value("manual"))
        .andExpect(jsonPath("$.location.latitude").value(51.5007))
        .andExpect(jsonPath("$.location.longitude").value(-0.1246));
  }

  @Test
  @DisplayName("Geocoding failure saves without a location (geofence disabled)")
  void geocodeFails() throws Exception {
    mvc.perform(
            post("/v1/sites")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "customerId", customer.toString(),
                            "name", "Unknown",
                            "address", Map.of("postcode", "ZZ9 9ZZ")))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.location").doesNotExist())
        .andExpect(jsonPath("$.locationSource").doesNotExist());
  }

  @Test
  @DisplayName("Site requires an existing customer in my tenant")
  void customerFromOtherTenant() throws Exception {
    TestUser ownerB = tenants().newCompany("Other " + UUID.randomUUID());
    UUID customerB = api.customer(ownerB, "B customer");
    mvc.perform(
            post("/v1/sites")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("customerId", customerB.toString(), "name", "Sneaky"))))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("Update with optimistic locking; archive hides from default list")
  void updateAndArchive() throws Exception {
    UUID site = api.site(ops, customer, "Block C");
    String update =
        json.writeValueAsString(
            Map.of("name", "Block C (east)", "accessNotes", "Key safe 1234 at gate", "version", 0));
    mvc.perform(
            put("/v1/sites/" + site)
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(update))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.version").value(1))
        .andExpect(jsonPath("$.locationSource").value("manual"));
    mvc.perform(
            put("/v1/sites/" + site)
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(update))
        .andExpect(status().isConflict());
    mvc.perform(
            post("/v1/sites/" + site + "/archive").header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$.status").value("archived"));
    mvc.perform(
            get("/v1/sites")
                .param("customerId", customer.toString())
                .header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$.page.totalElements").value(0));
  }

  @Test
  @DisplayName("Customer sees only own sites")
  void customerSeesOwnSites() throws Exception {
    UUID other = api.customer(ops, "Oakwood Retail");
    api.site(ops, customer, "Main Building");
    api.site(ops, other, "Unit 4");
    TestUser customerUser = tenants().invite(owner, "customer", customer);
    mvc.perform(get("/v1/sites").header("Authorization", tenants().bearer(customerUser)))
        .andExpect(jsonPath("$.page.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].name").value("Main Building"));
  }

  @Test
  @DisplayName("Field worker sees only sites of jobs assigned to them")
  void fieldWorkerSeesAssignedSitesOnly() throws Exception {
    UUID assigned = api.site(ops, customer, "Assigned site");
    api.site(ops, customer, "Other site");
    TestUser worker = tenants().invite(owner, "field_worker");
    mvc.perform(get("/v1/sites").header("Authorization", tenants().bearer(worker)))
        .andExpect(jsonPath("$.page.totalElements").value(0));
    ApiCalls.assignJobViaSql(worker, customer, assigned);
    mvc.perform(get("/v1/sites").header("Authorization", tenants().bearer(worker)))
        .andExpect(jsonPath("$.page.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].id").value(assigned.toString()));
  }

  @Test
  @DisplayName("Field worker cannot create sites")
  void fieldWorkerForbidden() throws Exception {
    TestUser worker = tenants().invite(owner, "field_worker");
    mvc.perform(
            post("/v1/sites")
                .header("Authorization", tenants().bearer(worker))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("customerId", customer.toString(), "name", "x"))))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("Cross-tenant access is impossible")
  void crossTenant() throws Exception {
    UUID site = api.site(ops, customer, "Secret site");
    TestUser ownerB = tenants().newCompany("B " + UUID.randomUUID());
    mvc.perform(get("/v1/sites/" + site).header("Authorization", tenants().bearer(ownerB)))
        .andExpect(status().isNotFound());
    mvc.perform(
            put("/v1/sites/" + site)
                .header("Authorization", tenants().bearer(ownerB))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"hijack\",\"version\":0}"))
        .andExpect(status().isNotFound());
  }
}
