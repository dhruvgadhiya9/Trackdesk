package com.trackdesk.assets.api;

import com.trackdesk.assets.application.AssetService;
import com.trackdesk.contracts.api.AssetsApi;
import com.trackdesk.contracts.model.AssetDto;
import com.trackdesk.contracts.model.AssetImportRequestDto;
import com.trackdesk.contracts.model.AssetImportResultDto;
import com.trackdesk.contracts.model.AssetPageDto;
import com.trackdesk.contracts.model.AssetStatusDto;
import com.trackdesk.contracts.model.ComplianceStandardDto;
import com.trackdesk.contracts.model.CreateAssetRequestDto;
import com.trackdesk.contracts.model.UpdateAssetRequestDto;
import com.trackdesk.platform.security.Permission;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AssetsController implements AssetsApi {

  private final AssetService service;

  public AssetsController(AssetService service) {
    this.service = service;
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.ASSETS_READ + "')")
  public ResponseEntity<AssetPageDto> listAssets(
      UUID siteId,
      ComplianceStandardDto standard,
      AssetStatusDto status,
      Integer page,
      Integer size) {
    return ResponseEntity.ok(service.list(siteId, standard, status, page, size));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.ASSETS_READ + "')")
  public ResponseEntity<AssetDto> getAsset(UUID assetId) {
    return ResponseEntity.ok(service.get(assetId));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.ASSETS_WRITE + "')")
  public ResponseEntity<AssetDto> createAsset(CreateAssetRequestDto request) {
    AssetDto created = service.create(request);
    return ResponseEntity.created(URI.create("/v1/assets/" + created.getId())).body(created);
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.ASSETS_WRITE + "')")
  public ResponseEntity<AssetDto> updateAsset(UUID assetId, UpdateAssetRequestDto request) {
    return ResponseEntity.ok(service.update(assetId, request));
  }

  @Override
  @PreAuthorize("hasAuthority('" + Permission.ASSETS_WRITE + "')")
  public ResponseEntity<AssetImportResultDto> importAssets(
      UUID siteId, AssetImportRequestDto request) {
    return ResponseEntity.ok(service.importAssets(siteId, request));
  }
}
