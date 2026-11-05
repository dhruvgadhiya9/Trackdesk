package com.trackdesk.sites.application;

import com.trackdesk.contracts.model.AddressDto;
import com.trackdesk.contracts.model.GeoPointDto;
import com.trackdesk.contracts.model.LocationSourceDto;
import com.trackdesk.contracts.model.SiteDto;
import com.trackdesk.contracts.model.SiteStatusDto;
import com.trackdesk.platform.persistence.Address;
import com.trackdesk.platform.persistence.GeoPoints;
import com.trackdesk.platform.persistence.TimeMapper;
import com.trackdesk.sites.domain.Site;
import org.locationtech.jts.geom.Point;
import org.mapstruct.Mapper;

@Mapper(uses = TimeMapper.class)
public interface SiteMapper {

  SiteDto toDto(Site site);

  AddressDto toDto(Address address);

  default GeoPointDto toDto(Point point) {
    return GeoPoints.toDto(point);
  }

  default SiteStatusDto status(Site.Status status) {
    return status == null ? null : SiteStatusDto.fromValue(status.name().toLowerCase());
  }

  default LocationSourceDto source(Site.LocationSource source) {
    return source == null ? null : LocationSourceDto.fromValue(source.name().toLowerCase());
  }

  default Address toAddress(AddressDto dto) {
    return dto == null
        ? null
        : new Address(dto.getLine1(), dto.getLine2(), dto.getCity(), dto.getPostcode());
  }
}
