package com.trackdesk.users.application;

import com.trackdesk.contracts.model.MeDto;
import com.trackdesk.contracts.model.RoleDto;
import com.trackdesk.contracts.model.UpdateUserRequestDto;
import com.trackdesk.contracts.model.UserDto;
import com.trackdesk.contracts.model.UserPageDto;
import com.trackdesk.platform.audit.Audited;
import com.trackdesk.platform.auth.AuthAdminClient;
import com.trackdesk.platform.security.Permission;
import com.trackdesk.platform.tenancy.TenantContext;
import com.trackdesk.platform.tenancy.TenantPrincipal;
import com.trackdesk.platform.web.ApiException;
import com.trackdesk.platform.web.Pages;
import com.trackdesk.tenants.application.TenantEvents.TenantCreated;
import com.trackdesk.tenants.application.TenantQueries;
import com.trackdesk.users.domain.AppUser;
import com.trackdesk.users.infrastructure.AppUserRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService implements UserDirectory {

  private final AppUserRepository users;
  private final TenantQueries tenants;
  private final UserMapper mapper;
  private final AuthAdminClient authAdmin;

  public UserService(
      AppUserRepository users,
      TenantQueries tenants,
      UserMapper mapper,
      AuthAdminClient authAdmin) {
    this.users = users;
    this.tenants = tenants;
    this.mapper = mapper;
    this.authAdmin = authAdmin;
  }

  /**
   * SECURITY-REVIEW-REQUIRED: role changes and disabling (PRD 04). Staff roles only; the last
   * active company_owner cannot be demoted or disabled; auth claims are synced before commit
   * (disabled users lose their tenant claim, so refreshed tokens have no access).
   */
  @Transactional
  @Audited(action = "user.updated", entityType = "user")
  public UserDto update(UUID userId, UpdateUserRequestDto request) {
    TenantPrincipal caller = TenantContext.requirePrincipal();
    AppUser user = users.findById(userId).orElseThrow(() -> ApiException.notFound("User"));
    boolean wasActiveOwner = isActiveOwner(user);
    String oldRole = user.getRole();
    boolean wasActive = user.isActive();

    if (request.getRole() != null && !request.getRole().getValue().equals(user.getRole())) {
      try {
        user.changeRole(request.getRole().getValue());
      } catch (IllegalArgumentException e) {
        throw ApiException.badRequest("role-change-not-allowed", e.getMessage());
      }
    }
    if (request.getStatus() != null) {
      if (request.getStatus() == UpdateUserRequestDto.StatusEnum.DISABLED) {
        if (userId.equals(caller.userId())) {
          throw ApiException.conflict("cannot-disable-self", "You cannot disable your own account");
        }
        user.disable();
      } else {
        user.enable();
      }
    }
    if (request.getFullName() != null) {
      user.rename(request.getFullName());
    }
    users.saveAndFlush(user);
    if (wasActiveOwner
        && !isActiveOwner(user)
        && users.countByRoleAndStatus("company_owner", "active") == 0) {
      throw ApiException.conflict(
          "last-owner", "A company must keep at least one active company owner");
    }
    if (!user.isActive() && wasActive) {
      authAdmin.clearMembership(userId);
    } else if (user.isActive() && (!wasActive || !oldRole.equals(user.getRole()))) {
      authAdmin.setMembership(userId, user.getTenantId(), user.getRole(), user.getCustomerId());
    }
    return mapper.toDto(user);
  }

  private static boolean isActiveOwner(AppUser u) {
    return "company_owner".equals(u.getRole()) && u.isActive();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<UserSummary> find(UUID userId) {
    return users.findById(userId).map(UserService::summary);
  }

  @Override
  @Transactional(readOnly = true)
  public List<UserSummary> technicians() {
    return users
        .findByRoleInAndStatusOrderByFullNameAsc(List.of("field_worker", "ops_manager"), "active")
        .stream()
        .map(UserService::summary)
        .toList();
  }

  private static UserSummary summary(AppUser u) {
    return new UserSummary(u.getId(), u.getEmail(), u.getFullName(), u.getRole(), u.isActive());
  }

  /** Works for users without a company too (they get no permissions until onboarding). */
  @Transactional(readOnly = true)
  public MeDto me() {
    TenantPrincipal p = TenantContext.requirePrincipal();
    MeDto me = new MeDto().userId(p.userId()).email(p.email()).permissions(new ArrayList<>());
    if (!p.hasTenant()) {
      return me;
    }
    users.findById(p.userId()).ifPresent(u -> me.email(u.getEmail()).fullName(u.getFullName()));
    me.tenantId(p.tenantId()).tenantName(tenants.currentTenantName().orElse(null));
    if (p.role() != null) {
      me.role(RoleDto.fromValue(p.role()));
      me.permissions(Permission.forRole(p.role()).stream().sorted().toList());
    }
    return me;
  }

  @Transactional(readOnly = true)
  public UserPageDto list(Integer page, Integer size) {
    Page<AppUser> result = users.findAll(Pages.of(page, size, Sort.by("email")));
    return new UserPageDto().items(result.map(mapper::toDto).getContent()).page(Pages.meta(result));
  }

  @Transactional(readOnly = true)
  public UserDto get(UUID id) {
    return users.findById(id).map(mapper::toDto).orElseThrow(() -> ApiException.notFound("User"));
  }

  /**
   * Provisions the company owner inside the onboarding transaction (synchronous listener; the
   * tenant context is already the new tenant).
   */
  @EventListener
  @Transactional(propagation = Propagation.MANDATORY)
  public void onTenantCreated(TenantCreated event) {
    users.save(
        new AppUser(
            event.ownerUserId(), event.ownerEmail(), event.ownerFullName(), "company_owner", null));
  }
}
