package com.trackdesk.sites.application;

import com.trackdesk.contracts.model.CreateSiteRequestDto;
import com.trackdesk.contracts.model.SiteDto;
import com.trackdesk.contracts.model.SitePageDto;
import com.trackdesk.contracts.model.SiteStatusDto;
import com.trackdesk.contracts.model.UpdateSiteRequestDto;
import com.trackdesk.customers.application.CustomerQueries;
import com.trackdesk.platform.audit.Audited;
import com.trackdesk.platform.persistence.Address;
import com.trackdesk.platform.persistence.GeoPoints;
import com.trackdesk.platform.web.ApiException;
import com.trackdesk.platform.web.Pages;
import com.trackdesk.sites.domain.Site;
import com.trackdesk.sites.domain.Site.LocationSource;
import com.trackdesk.sites.domain.Site.SiteDetails;
import com.trackdesk.sites.infrastructure.SiteRepository;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Site use cases (PRD 02). Location: manual pin wins; otherwise geocode the address. */
@Service
@Transactional
public class SiteService implements SiteQueries {

  private final SiteRepository repository;
  private final SiteMapper mapper;
  private final CustomerQueries customers;
  private final MapsClient maps;

  public SiteService(
      SiteRepository repository, SiteMapper mapper, CustomerQueries customers, MapsClient maps) {
    this.repository = repository;
    this.mapper = mapper;
    this.customers = customers;
    this.maps = maps;
  }

  @Transactional(readOnly = true)
  public SitePageDto list(
      UUID customerId, SiteStatusDto status, String search, Integer page, Integer size) {
    String statusValue = status == null ? "active" : status.getValue();
    Page<Site> result =
        repository.search(
            customerId,
            statusValue,
            likePattern(search),
            Pages.of(page, size, Sort.by(Sort.Order.asc("name"))));
    return new SitePageDto().items(result.map(mapper::toDto).getContent()).page(Pages.meta(result));
  }

  @Transactional(readOnly = true)
  public SiteDto get(UUID id) {
    return mapper.toDto(find(id));
  }

  @Audited(action = "site.created", entityType = "site")
  public SiteDto create(CreateSiteRequestDto request) {
    if (!customers.exists(request.getCustomerId())) {
      throw ApiException.notFound("Customer");
    }
    Address address = mapper.toAddress(request.getAddress());
    Site site =
        Site.create(
            request.getCustomerId(),
            new SiteDetails(request.getName(), address, request.getAccessNotes()));
    locate(site, request.getLocation(), address, true);
    return mapper.toDto(repository.saveAndFlush(site));
  }

  @Audited(action = "site.updated", entityType = "site")
  public SiteDto update(UUID id, UpdateSiteRequestDto request) {
    Site site = find(id);
    Address address = mapper.toAddress(request.getAddress());
    boolean addressChanged = !sameAddress(site.getAddress(), address);
    try {
      site.update(
          new SiteDetails(request.getName(), address, request.getAccessNotes()),
          request.getVersion());
    } catch (Site.StaleSiteException e) {
      throw ApiException.conflict("conflict", e.getMessage());
    }
    locate(site, request.getLocation(), address, addressChanged);
    return mapper.toDto(repository.saveAndFlush(site));
  }

  @Audited(action = "site.archived", entityType = "site")
  public SiteDto archive(UUID id) {
    Site site = find(id);
    site.archive();
    return mapper.toDto(repository.saveAndFlush(site));
  }

  @Override
  @Transactional(readOnly = true)
  public boolean exists(UUID siteId) {
    return repository.existsById(siteId);
  }

  private void locate(
      Site site,
      com.trackdesk.contracts.model.GeoPointDto pin,
      Address address,
      boolean regeocode) {
    if (pin != null) {
      site.locate(GeoPoints.fromDto(pin), LocationSource.MANUAL);
    } else if (regeocode) {
      site.locate(
          address == null
              ? null
              : maps.geocode(address.getLine1(), address.getPostcode())
                  .map(ll -> GeoPoints.of(ll.latitude(), ll.longitude()))
                  .orElse(null),
          LocationSource.GEOCODED);
    }
  }

  private static boolean sameAddress(Address a, Address b) {
    if (a == null || b == null) {
      return a == b;
    }
    return Objects.equals(a.getLine1(), b.getLine1())
        && Objects.equals(a.getPostcode(), b.getPostcode());
  }

  private Site find(UUID id) {
    return repository.findById(id).orElseThrow(() -> ApiException.notFound("Site"));
  }

  static String likePattern(String search) {
    if (search == null || search.isBlank()) {
      return null;
    }
    return "%"
        + search.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        + "%";
  }
}
