package com.trackdesk.sites.api;

import com.trackdesk.contracts.api.SitesApi;
import com.trackdesk.contracts.model.CreateSiteRequestDto;
import com.trackdesk.contracts.model.SiteDto;
import com.trackdesk.contracts.model.SitePageDto;
import com.trackdesk.contracts.model.SiteStatusDto;
import com.trackdesk.contracts.model.UpdateSiteRequestDto;
import com.trackdesk.platform.security.Permission;
import com.trackdesk.sites.application.SiteService;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SitesController implements SitesApi {

  private final SiteService service;

  public SitesController(SiteService service) {
    this.service = service;
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.SITES_READ + "')")
  public ResponseEntity<SitePageDto> listSites(
      UUID customerId, SiteStatusDto status, String search, Integer page, Integer size) {
    return ResponseEntity.ok(service.list(customerId, status, search, page, size));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.SITES_READ + "')")
  public ResponseEntity<SiteDto> getSite(UUID siteId) {
    return ResponseEntity.ok(service.get(siteId));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.SITES_WRITE + "')")
  public ResponseEntity<SiteDto> createSite(CreateSiteRequestDto request) {
    SiteDto created = service.create(request);
    return ResponseEntity.created(URI.create("/v1/sites/" + created.getId())).body(created);
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.SITES_WRITE + "')")
  public ResponseEntity<SiteDto> updateSite(UUID siteId, UpdateSiteRequestDto request) {
    return ResponseEntity.ok(service.update(siteId, request));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.SITES_WRITE + "')")
  public ResponseEntity<SiteDto> archiveSite(UUID siteId) {
    return ResponseEntity.ok(service.archive(siteId));
  }
}
