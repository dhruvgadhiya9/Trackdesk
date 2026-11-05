'use client';

import {
  ApiError,
  listUsers,
  unwrap,
  updateUser,
  type Role,
  type User,
} from '@trackdesk/contracts';
import {
  Badge,
  Button,
  EmptyState,
  ErrorState,
  LoadingState,
  PageHeader,
  Select,
  Table,
  useToast,
} from '@trackdesk/ui';
import { useLoad } from '@/lib/useLoad';
import { InviteForm } from './InviteForm';

const ROLE_LABEL: Record<Role, string> = {
  company_owner: 'Company owner',
  ops_manager: 'Operations manager',
  field_worker: 'Field worker',
  customer: 'Customer',
  portal_owner: 'Platform admin',
};
const STAFF_ROLES: Role[] = ['company_owner', 'ops_manager', 'field_worker'];

/** Company owner: users, roles and status (PRD 04) + invitations. */
export function UsersScreen() {
  const [users, reload] = useLoad(async () => unwrap(await listUsers({ size: 100 })), []);
  const toast = useToast();

  async function change(user: User, patch: { role?: Role; status?: 'active' | 'disabled' }) {
    try {
      await updateUser(user.id, patch as Parameters<typeof updateUser>[1]);
      toast(
        patch.status === 'disabled'
          ? `${user.email} disabled — they lose access within 15 minutes`
          : `${user.email} updated`,
        'success',
      );
      reload();
    } catch (err) {
      toast(err instanceof ApiError ? err.message : 'Update failed', 'danger');
    }
  }

  return (
    <>
      <PageHeader title="Team" description="Users, roles and invitations." />
      <div className="mb-8">
        <InviteForm />
      </div>
      <h2 className="mb-3 text-lg font-semibold">Users</h2>
      {users.kind === 'loading' ? <LoadingState label="Loading users" rows={4} /> : null}
      {users.kind === 'error' ? <ErrorState description={users.message} onRetry={reload} /> : null}
      {users.kind === 'ready' && users.data.items.length <= 1 ? (
        <EmptyState
          title="It's just you so far"
          description="Invite your field workers and managers above."
        />
      ) : null}
      {users.kind === 'ready' && users.data.items.length > 0 ? (
        <Table<User>
          caption="Users"
          rows={users.data.items}
          rowKey={(u) => u.id}
          columns={[
            {
              key: 'name',
              header: 'Name',
              render: (u) => (
                <span>
                  <span className="block font-medium">{u.fullName ?? '–'}</span>
                  <span className="text-xs text-fg-muted">{u.email}</span>
                </span>
              ),
            },
            {
              key: 'role',
              header: 'Role',
              render: (u) =>
                STAFF_ROLES.includes(u.role) ? (
                  <Select
                    label={`Role for ${u.email}`}
                    className="w-48"
                    value={u.role}
                    options={STAFF_ROLES.map((r) => ({ value: r, label: ROLE_LABEL[r] }))}
                    onChange={(e) => void change(u, { role: e.target.value as Role })}
                  />
                ) : (
                  ROLE_LABEL[u.role]
                ),
            },
            {
              key: 'status',
              header: 'Status',
              render: (u) => (
                <Badge tone={u.status === 'active' ? 'success' : 'neutral'}>{u.status}</Badge>
              ),
            },
            {
              key: 'actions',
              header: 'Actions',
              render: (u) =>
                u.status === 'active' ? (
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => void change(u, { status: 'disabled' })}
                  >
                    Disable
                  </Button>
                ) : (
                  <Button
                    size="sm"
                    variant="secondary"
                    onClick={() => void change(u, { status: 'active' })}
                  >
                    Enable
                  </Button>
                ),
            },
          ]}
        />
      ) : null}
    </>
  );
}
