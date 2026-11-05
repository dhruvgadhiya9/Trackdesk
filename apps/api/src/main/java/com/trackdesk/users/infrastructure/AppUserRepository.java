package com.trackdesk.users.infrastructure;

import com.trackdesk.users.domain.AppUser;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {

  long countByRoleAndStatus(String role, String status);

  List<AppUser> findByRoleInAndStatusOrderByFullNameAsc(Collection<String> roles, String status);
}
