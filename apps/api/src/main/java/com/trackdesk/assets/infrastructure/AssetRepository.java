package com.trackdesk.assets.infrastructure;

import com.trackdesk.assets.domain.Asset;
import com.trackdesk.assets.domain.AssetType;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** RLS scopes rows (tenant, own customer for customers, assigned jobs for field workers). */
public interface AssetRepository extends JpaRepository<Asset, UUID> {

  @Query(
      """
      select a from Asset a
      where a.status = :status
        and (:siteId is null or a.siteId = :siteId)
        and (:standard is null or a.standard = :standard)
      """)
  Page<Asset> search(
      @Param("siteId") UUID siteId,
      @Param("standard") AssetType.Standard standard,
      @Param("status") Asset.Status status,
      Pageable pageable);

  @Query(
      "select lower(a.serialNumber) from Asset a where a.siteId = :siteId and a.serialNumber is not null")
  List<String> serialNumbersAtSite(@Param("siteId") UUID siteId);
}
