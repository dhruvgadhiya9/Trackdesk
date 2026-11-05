-- SECURITY-REVIEW-REQUIRED: Sprint 1 — sites, assets, teams. Tightens RLS for field workers
-- (PRDs 02, 03, 05): a field worker sees only sites/assets where a job is assigned to them, and
-- only their own team membership, skills and working hours. Customer-role narrowing unchanged.

-- ---------------------------------------------------------------------------------------------
-- site: how the location was set (absent location = geofencing disabled)
-- ---------------------------------------------------------------------------------------------
alter table site add column location_source text
  check (location_source in ('geocoded', 'manual'));
alter table site add constraint site_location_source_ck
  check ((location is null) = (location_source is null));
create index site_tenant_name_ix on site (tenant_id, lower(name));

drop policy site_select on site;
drop policy site_update on site;
create policy site_select on site for select
  using (
    tenant_id = app_current_tenant()
    and (app_current_role() is distinct from 'customer' or customer_id = app_current_customer())
    and (
      app_current_role() is distinct from 'field_worker'
      or exists (
        select 1 from job j
        where j.tenant_id = site.tenant_id and j.site_id = site.id
          and j.assigned_user_id = app_current_user()
      )
    )
  );
create policy site_update on site for update
  using (tenant_id = app_current_tenant() and app_has_permission('sites:write'))
  with check (tenant_id = app_current_tenant());

-- ---------------------------------------------------------------------------------------------
-- asset: same narrowing through the parent site
-- ---------------------------------------------------------------------------------------------
drop policy asset_select on asset;
drop policy asset_update on asset;
create policy asset_select on asset for select
  using (
    tenant_id = app_current_tenant()
    and (
      app_current_role() is distinct from 'customer'
      or exists (
        select 1 from site s
        where s.tenant_id = asset.tenant_id and s.id = asset.site_id
          and s.customer_id = app_current_customer()
      )
    )
    and (
      app_current_role() is distinct from 'field_worker'
      or exists (
        select 1 from job j
        where j.tenant_id = asset.tenant_id and j.site_id = asset.site_id
          and j.assigned_user_id = app_current_user()
      )
    )
  );
create policy asset_update on asset for update
  using (tenant_id = app_current_tenant() and app_has_permission('assets:write'))
  with check (tenant_id = app_current_tenant());
create index asset_tenant_site_serial_ix on asset (tenant_id, site_id, lower(serial_number))
  where serial_number is not null;

-- ---------------------------------------------------------------------------------------------
-- teams: unique names per tenant; field workers see only their own rows
-- ---------------------------------------------------------------------------------------------
create unique index team_tenant_name_uq on team (tenant_id, lower(name));

drop policy team_select on team;
create policy team_select on team for select
  using (
    tenant_id = app_current_tenant()
    and (
      app_current_role() in ('company_owner', 'ops_manager')
      or exists (
        select 1 from team_member m
        where m.tenant_id = team.tenant_id and m.team_id = team.id and m.user_id = app_current_user()
      )
    )
  );

drop policy team_member_select on team_member;
create policy team_member_select on team_member for select
  using (
    tenant_id = app_current_tenant()
    and (app_current_role() in ('company_owner', 'ops_manager') or user_id = app_current_user())
  );

drop policy technician_skill_select on technician_skill;
create policy technician_skill_select on technician_skill for select
  using (
    tenant_id = app_current_tenant()
    and (app_current_role() in ('company_owner', 'ops_manager') or user_id = app_current_user())
  );
alter table technician_skill add constraint technician_skill_skill_ck
  check (skill in ('BS5839', 'BS5266', 'FIA', 'NICEIC', 'FIRST_AID'));

drop policy working_hours_select on working_hours;
create policy working_hours_select on working_hours for select
  using (
    tenant_id = app_current_tenant()
    and (app_current_role() in ('company_owner', 'ops_manager') or user_id = app_current_user())
  );
