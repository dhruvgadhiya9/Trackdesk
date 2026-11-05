package com.trackdesk.sites.infrastructure;

import com.trackdesk.sites.domain.Site;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** RLS scopes rows to the tenant (and to own customer / assigned jobs for narrower roles). */
public interface SiteRepository extends JpaRepository<Site, UUID> {

  @Query(
      value =
          """
          select * from site s
          where s.status = :status
            and (cast(:customerId as uuid) is null or s.customer_id = cast(:customerId as uuid))
            and (cast(:pattern as text) is null or lower(s.name) like cast(:pattern as text) escape '\\')
          """,
      countQuery =
          """
          select count(*) from site s
          where s.status = :status
            and (cast(:customerId as uuid) is null or s.customer_id = cast(:customerId as uuid))
            and (cast(:pattern as text) is null or lower(s.name) like cast(:pattern as text) escape '\\')
          """,
      nativeQuery = true)
  Page<Site> search(
      @Param("customerId") UUID customerId,
      @Param("status") String status,
      @Param("pattern") String likePattern,
      Pageable pageable);
}
