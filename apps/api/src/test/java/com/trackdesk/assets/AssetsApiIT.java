package com.trackdesk.assets;

import static org.hamcrest.Matchers.contains;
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

/** Gherkin: docs/prd/03-assets.md — one test per scenario. */
@DisplayName("Feature: Assets")
class AssetsApiIT extends IntegrationTest {

  TestUser owner;
  TestUser ops;
  ApiCalls api;
  UUID customer;
  UUID site;

  @BeforeEach
  void background() throws Exception {
    owner = tenants().newCompany("Assets Co " + UUID.randomUUID());
    ops = tenants().invite(owner, "ops_manager");
    api = new ApiCalls(mvc, json, tenants());
    customer = api.customer(ops, "Northside Academy");
    site = api.site(ops, customer, "Main Building");
  }

  @Test
  @DisplayName("Register an emergency light")
  void registerEmergencyLight() throws Exception {
    mvc.perform(
            post("/v1/assets")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "siteId", site.toString(),
                            "assetType", "emergency_light",
                            "locationDescription", "Stairwell B, level 2"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.standard").value("BS5266"))
        .andExpect(jsonPath("$.locationDescription").value("Stairwell B, level 2"))
        .andExpect(jsonPath("$.status").value("active"));
  }

  @Test
  @DisplayName("Standard is derived from type")
  void standardDerived() throws Exception {
    mvc.perform(
            post("/v1/assets")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("siteId", site.toString(), "assetType", "smoke_detector"))))
        .andExpect(jsonPath("$.standard").value("BS5839"));
  }

  @Test
  @DisplayName("Optional indoor point location")
  void pointLocation() throws Exception {
    mvc.perform(
            post("/v1/assets")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "siteId", site.toString(),
                            "assetType", "call_point",
                            "location", Map.of("latitude", 53.80001, "longitude", -1.55002)))))
        .andExpect(jsonPath("$.location.latitude").value(53.80001))
        .andExpect(jsonPath("$.location.longitude").value(-1.55002));
  }

  @Test
  @DisplayName("Bulk import (CSV): valid rows created, invalid rows reported with row numbers")
  void bulkImport() throws Exception {
    var rows =
        List.of(
            Map.of(
                "assetType",
                "Smoke detector",
                "serialNumber",
                "SD-1",
                "locationDescription",
                "Hall"),
            Map.of("assetType", "flux capacitor"),
            Map.of("assetType", "emergency_light", "installedOn", "31/12/2020"),
            Map.of("assetType", "EXIT-SIGN", "serialNumber", "sd-1"));
    mvc.perform(
            post("/v1/sites/" + site + "/assets/import")
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("rows", rows))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.created").value(2))
        .andExpect(jsonPath("$.errors[*].row", contains(2, 3)))
        .andExpect(jsonPath("$.duplicateSerialWarnings", contains("sd-1")));
    mvc.perform(
            get("/v1/assets")
                .param("siteId", site.toString())
                .header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$.page.totalElements").value(2));
  }

  @Test
  @DisplayName("Decommissioned assets are kept and excluded from the default list")
  void decommission() throws Exception {
    UUID asset = api.asset(ops, site, "heat_detector");
    mvc.perform(
            put("/v1/assets/" + asset)
                .header("Authorization", tenants().bearer(ops))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"status\":\"decommissioned\",\"version\":0}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("decommissioned"));
    mvc.perform(
            get("/v1/assets")
                .param("siteId", site.toString())
                .header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$.page.totalElements").value(0));
    mvc.perform(
            get("/v1/assets")
                .param("siteId", site.toString())
                .param("status", "decommissioned")
                .header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$.page.totalElements").value(1));
  }

  @Test
  @DisplayName("Filter by standard")
  void filterByStandard() throws Exception {
    api.asset(ops, site, "smoke_detector");
    api.asset(ops, site, "emergency_light");
    mvc.perform(
            get("/v1/assets")
                .param("siteId", site.toString())
                .param("standard", "BS5266")
                .header("Authorization", tenants().bearer(ops)))
        .andExpect(jsonPath("$.page.totalElements").value(1))
        .andExpect(jsonPath("$.items[0].assetType").value("emergency_light"));
  }

  @Test
  @DisplayName("Customer sees own assets; field worker only at assigned sites")
  void roleNarrowing() throws Exception {
    api.asset(ops, site, "smoke_detector");
    UUID other = api.customer(ops, "Other");
    UUID otherSite = api.site(ops, other, "Other site");
    api.asset(ops, otherSite, "smoke_detector");
    TestUser customerUser = tenants().invite(owner, "customer", customer);
    mvc.perform(get("/v1/assets").header("Authorization", tenants().bearer(customerUser)))
        .andExpect(jsonPath("$.page.totalElements").value(1));
    TestUser worker = tenants().invite(owner, "field_worker");
    mvc.perform(get("/v1/assets").header("Authorization", tenants().bearer(worker)))
        .andExpect(jsonPath("$.page.totalElements").value(0));
    ApiCalls.assignJobViaSql(worker, other, otherSite);
    mvc.perform(get("/v1/assets").header("Authorization", tenants().bearer(worker)))
        .andExpect(jsonPath("$.page.totalElements").value(1));
  }

  @Test
  @DisplayName("Cross-tenant access is impossible")
  void crossTenant() throws Exception {
    UUID asset = api.asset(ops, site, "smoke_detector");
    TestUser ownerB = tenants().newCompany("B " + UUID.randomUUID());
    mvc.perform(get("/v1/assets/" + asset).header("Authorization", tenants().bearer(ownerB)))
        .andExpect(status().isNotFound());
    mvc.perform(
            post("/v1/assets")
                .header("Authorization", tenants().bearer(ownerB))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("siteId", site.toString(), "assetType", "sounder"))))
        .andExpect(status().isNotFound());
  }
}
