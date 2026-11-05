package com.trackdesk.sites.application;

import java.util.UUID;

/** Read API of the sites module for other modules (assets, jobs, maintenance). */
public interface SiteQueries {

  /** True if the site exists and is visible to the caller (RLS). */
  boolean exists(UUID siteId);
}
