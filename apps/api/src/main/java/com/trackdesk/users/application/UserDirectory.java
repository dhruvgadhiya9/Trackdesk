package com.trackdesk.users.application;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Read API of the users module for other modules (teams, dispatch). RLS-scoped. */
public interface UserDirectory {

  record UserSummary(UUID id, String email, String fullName, String role, boolean active) {}

  Optional<UserSummary> find(UUID userId);

  /** Active field workers and ops managers in the caller's tenant. */
  List<UserSummary> technicians();
}
