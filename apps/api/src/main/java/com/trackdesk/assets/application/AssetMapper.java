package com.trackdesk.assets.application;

import com.trackdesk.assets.domain.Asset;
import com.trackdesk.assets.domain.AssetType;
import com.trackdesk.contracts.model.AssetDto;
import com.trackdesk.contracts.model.AssetStatusDto;
import com.trackdesk.contracts.model.AssetTypeDto;
import com.trackdesk.contracts.model.ComplianceStandardDto;
import com.trackdesk.contracts.model.GeoPointDto;
import com.trackdesk.platform.persistence.GeoPoints;
import com.trackdesk.platform.persistence.TimeMapper;
import org.locationtech.jts.geom.Point;
import org.mapstruct.Mapper;

@Mapper(uses = TimeMapper.class)
public interface AssetMapper {

  AssetDto toDto(Asset asset);

  default GeoPointDto toDto(Point point) {
    return GeoPoints.toDto(point);
  }

  default AssetTypeDto type(AssetType type) {
    return type == null ? null : AssetTypeDto.fromValue(type.wire());
  }

  default AssetType type(AssetTypeDto dto) {
    return dto == null ? null : AssetType.valueOf(dto.name());
  }

  default ComplianceStandardDto standard(AssetType.Standard s) {
    return s == null ? null : ComplianceStandardDto.fromValue(s.name());
  }

  default AssetType.Standard standard(ComplianceStandardDto dto) {
    return dto == null ? null : AssetType.Standard.valueOf(dto.getValue());
  }

  default AssetStatusDto status(Asset.Status s) {
    return s == null ? null : AssetStatusDto.fromValue(s.name().toLowerCase());
  }

  default Asset.Status status(AssetStatusDto dto) {
    return dto == null ? null : Asset.Status.valueOf(dto.name());
  }
}
