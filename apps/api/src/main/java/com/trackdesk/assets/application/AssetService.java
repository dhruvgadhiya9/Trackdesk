package com.trackdesk.assets.application;

import com.trackdesk.assets.domain.Asset;
import com.trackdesk.assets.domain.Asset.AssetDetails;
import com.trackdesk.assets.domain.AssetType;
import com.trackdesk.assets.infrastructure.AssetRepository;
import com.trackdesk.contracts.model.AssetDto;
import com.trackdesk.contracts.model.AssetImportErrorDto;
import com.trackdesk.contracts.model.AssetImportRequestDto;
import com.trackdesk.contracts.model.AssetImportResultDto;
import com.trackdesk.contracts.model.AssetImportRowDto;
import com.trackdesk.contracts.model.AssetPageDto;
import com.trackdesk.contracts.model.AssetStatusDto;
import com.trackdesk.contracts.model.ComplianceStandardDto;
import com.trackdesk.contracts.model.CreateAssetRequestDto;
import com.trackdesk.contracts.model.UpdateAssetRequestDto;
import com.trackdesk.platform.audit.AuditService;
import com.trackdesk.platform.audit.Audited;
import com.trackdesk.platform.persistence.GeoPoints;
import com.trackdesk.platform.web.ApiException;
import com.trackdesk.platform.web.Pages;
import com.trackdesk.sites.application.SiteQueries;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Asset use cases (PRD 03). */
@Service
@Transactional
public class AssetService {

  private final AssetRepository repository;
  private final AssetMapper mapper;
  private final SiteQueries sites;
  private final AuditService audit;

  public AssetService(
      AssetRepository repository, AssetMapper mapper, SiteQueries sites, AuditService audit) {
    this.repository = repository;
    this.mapper = mapper;
    this.sites = sites;
    this.audit = audit;
  }

  @Transactional(readOnly = true)
  public AssetPageDto list(
      UUID siteId,
      ComplianceStandardDto standard,
      AssetStatusDto status,
      Integer page,
      Integer size) {
    Asset.Status effective = status == null ? Asset.Status.ACTIVE : mapper.status(status);
    Page<Asset> result =
        repository.search(
            siteId,
            mapper.standard(standard),
            effective,
            Pages.of(page, size, Sort.by("assetType", "locationDescription")));
    return new AssetPageDto()
        .items(result.map(mapper::toDto).getContent())
        .page(Pages.meta(result));
  }

  @Transactional(readOnly = true)
  public AssetDto get(UUID id) {
    return mapper.toDto(find(id));
  }

  @Audited(action = "asset.created", entityType = "asset")
  public AssetDto create(CreateAssetRequestDto r) {
    requireSite(r.getSiteId());
    Asset asset =
        Asset.register(
            r.getSiteId(),
            mapper.type(r.getAssetType()),
            new AssetDetails(
                r.getManufacturer(),
                r.getModel(),
                r.getSerialNumber(),
                r.getLocationDescription(),
                GeoPoints.fromDto(r.getLocation()),
                r.getInstalledOn()));
    return mapper.toDto(repository.saveAndFlush(asset));
  }

  @Audited(action = "asset.updated", entityType = "asset")
  public AssetDto update(UUID id, UpdateAssetRequestDto r) {
    Asset asset = find(id);
    try {
      asset.update(
          new AssetDetails(
              r.getManufacturer(),
              r.getModel(),
              r.getSerialNumber(),
              r.getLocationDescription(),
              GeoPoints.fromDto(r.getLocation()),
              r.getInstalledOn()),
          mapper.status(r.getStatus()),
          r.getVersion());
    } catch (Asset.StaleAssetException e) {
      throw ApiException.conflict("conflict", e.getMessage());
    }
    return mapper.toDto(repository.saveAndFlush(asset));
  }

  /**
   * Bulk import: valid rows are created, invalid rows reported with 1-based row numbers. Serial
   * numbers already present at the site (or repeated in the file) are created but warned about.
   */
  public AssetImportResultDto importAssets(UUID siteId, AssetImportRequestDto request) {
    requireSite(siteId);
    Set<String> existing = new HashSet<>(repository.serialNumbersAtSite(siteId));
    Set<String> duplicateWarnings = new LinkedHashSet<>();
    List<AssetImportErrorDto> errors = new ArrayList<>();
    List<Asset> valid = new ArrayList<>();
    List<AssetImportRowDto> rows = request.getRows();
    for (int i = 0; i < rows.size(); i++) {
      AssetImportRowDto row = rows.get(i);
      int rowNumber = i + 1;
      var type = AssetType.parse(row.getAssetType());
      if (type.isEmpty()) {
        errors.add(error(rowNumber, "Unknown asset type '" + row.getAssetType() + "'"));
        continue;
      }
      LocalDate installedOn = null;
      if (row.getInstalledOn() != null && !row.getInstalledOn().isBlank()) {
        try {
          installedOn = LocalDate.parse(row.getInstalledOn().trim());
        } catch (DateTimeParseException e) {
          errors.add(error(rowNumber, "installedOn must be YYYY-MM-DD"));
          continue;
        }
      }
      String serial = row.getSerialNumber();
      if (serial != null && !serial.isBlank() && !existing.add(serial.trim().toLowerCase())) {
        duplicateWarnings.add(serial.trim());
      }
      valid.add(
          Asset.register(
              siteId,
              type.get(),
              new AssetDetails(
                  row.getManufacturer(),
                  row.getModel(),
                  serial,
                  row.getLocationDescription(),
                  null,
                  installedOn)));
    }
    repository.saveAll(valid);
    repository.flush();
    audit.record(
        "assets.imported",
        "site",
        siteId,
        Map.of("created", valid.size(), "rejected", errors.size()));
    return new AssetImportResultDto()
        .created(valid.size())
        .errors(errors)
        .duplicateSerialWarnings(new ArrayList<>(duplicateWarnings));
  }

  private static AssetImportErrorDto error(int row, String message) {
    return new AssetImportErrorDto().row(row).message(message);
  }

  private void requireSite(UUID siteId) {
    if (!sites.exists(siteId)) {
      throw ApiException.notFound("Site");
    }
  }

  private Asset find(UUID id) {
    return repository.findById(id).orElseThrow(() -> ApiException.notFound("Asset"));
  }
}
