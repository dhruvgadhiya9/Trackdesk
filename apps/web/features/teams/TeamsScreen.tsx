'use client';

import { useState, type FormEvent } from 'react';
import {
  ApiError,
  createTeam,
  listTeams,
  listTechnicians,
  setSkills,
  setWorkingHours,
  unwrap,
  updateTeam,
  type Skill,
  type Team,
  type TechnicianProfile,
} from '@trackdesk/contracts';
import {
  Badge,
  Button,
  Card,
  CardHeader,
  Checkbox,
  CheckboxGroup,
  EmptyState,
  ErrorState,
  Input,
  LoadingState,
  Modal,
  PageHeader,
  Table,
  useToast,
} from '@trackdesk/ui';
import { useLoad } from '@/lib/useLoad';

const SKILLS: { value: Skill; label: string }[] = [
  { value: 'BS5839', label: 'BS 5839 fire alarms' },
  { value: 'BS5266', label: 'BS 5266 emergency lighting' },
  { value: 'FIA', label: 'FIA certified' },
  { value: 'NICEIC', label: 'NICEIC' },
  { value: 'FIRST_AID', label: 'First aid' },
];
const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

/** Teams, skills and working hours (PRD 05). */
export function TeamsScreen() {
  const [teams, reloadTeams] = useLoad(async () => unwrap(await listTeams()), []);
  const [techs, reloadTechs] = useLoad(async () => unwrap(await listTechnicians()), []);
  const [editingTeam, setEditingTeam] = useState<Team | 'new' | null>(null);
  const [editingTech, setEditingTech] = useState<TechnicianProfile | null>(null);
  const toast = useToast();

  const nameOf = (id: string) =>
    techs.kind === 'ready'
      ? (techs.data.find((t) => t.userId === id)?.fullName ??
        techs.data.find((t) => t.userId === id)?.email ??
        'Unknown')
      : '…';

  return (
    <>
      <PageHeader
        title="Teams & technicians"
        description="Teams, skills and working hours drive dispatch suggestions (Europe/London)."
        actions={<Button onClick={() => setEditingTeam('new')}>Create team</Button>}
      />

      <h2 className="mb-3 text-lg font-semibold">Teams</h2>
      {teams.kind === 'loading' ? <LoadingState label="Loading teams" rows={2} /> : null}
      {teams.kind === 'error' ? (
        <ErrorState description={teams.message} onRetry={reloadTeams} />
      ) : null}
      {teams.kind === 'ready' && teams.data.length === 0 ? (
        <EmptyState
          title="No teams — create one"
          description="Group technicians by area or specialism."
        />
      ) : null}
      {teams.kind === 'ready' && teams.data.length > 0 ? (
        <div className="mb-8 grid grid-cols-3 gap-4">
          {teams.data.map((t) => (
            <Card key={t.id} data-testid="team-card">
              <CardHeader
                title={t.name}
                actions={
                  <Button size="sm" variant="ghost" onClick={() => setEditingTeam(t)}>
                    Edit
                  </Button>
                }
              />
              <p className="text-sm text-fg-muted">
                {t.memberIds.length === 0 ? 'No members' : t.memberIds.map(nameOf).join(', ')}
              </p>
            </Card>
          ))}
        </div>
      ) : null}

      <h2 className="mb-3 text-lg font-semibold">Technicians</h2>
      {techs.kind === 'loading' ? <LoadingState label="Loading technicians" rows={3} /> : null}
      {techs.kind === 'error' ? (
        <ErrorState description={techs.message} onRetry={reloadTechs} />
      ) : null}
      {techs.kind === 'ready' && techs.data.length === 0 ? (
        <EmptyState
          title="No technicians yet"
          description="Invite field workers from the Team page."
        />
      ) : null}
      {techs.kind === 'ready' && techs.data.length > 0 ? (
        <Table<TechnicianProfile>
          caption="Technicians"
          rows={techs.data}
          rowKey={(t) => t.userId}
          columns={[
            { key: 'name', header: 'Name', render: (t) => t.fullName ?? t.email },
            {
              key: 'skills',
              header: 'Skills',
              render: (t) =>
                t.skills.length ? (
                  <span className="flex flex-wrap gap-1">
                    {t.skills.map((s) => (
                      <Badge key={s} tone="info">
                        {s}
                      </Badge>
                    ))}
                  </span>
                ) : (
                  '–'
                ),
            },
            {
              key: 'hours',
              header: 'Working hours',
              render: (t) =>
                t.workingHours.length
                  ? t.workingHours
                      .map((h) => `${DAYS[h.dayOfWeek - 1]} ${h.startsAt}–${h.endsAt}`)
                      .join(', ')
                  : '–',
            },
            {
              key: 'edit',
              header: 'Actions',
              render: (t) => (
                <Button size="sm" variant="secondary" onClick={() => setEditingTech(t)}>
                  Edit
                </Button>
              ),
            },
          ]}
        />
      ) : null}

      {editingTeam ? (
        <TeamModal
          team={editingTeam === 'new' ? null : editingTeam}
          technicians={techs.kind === 'ready' ? techs.data : []}
          onClose={() => setEditingTeam(null)}
          onSaved={() => {
            setEditingTeam(null);
            toast('Team saved', 'success');
            reloadTeams();
          }}
        />
      ) : null}
      {editingTech ? (
        <TechnicianModal
          tech={editingTech}
          onClose={() => setEditingTech(null)}
          onSaved={() => {
            setEditingTech(null);
            toast('Technician updated', 'success');
            reloadTechs();
          }}
        />
      ) : null}
    </>
  );
}

function TeamModal({
  team,
  technicians,
  onClose,
  onSaved,
}: {
  team: Team | null;
  technicians: TechnicianProfile[];
  onClose: () => void;
  onSaved: () => void;
}) {
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    const name = String(f.get('name') ?? '').trim();
    if (!name) return setError('Name is required');
    const body = { name, memberIds: f.getAll('members').map(String) };
    setBusy(true);
    try {
      if (team) await updateTeam(team.id, body);
      else await createTeam(body);
      onSaved();
    } catch (err) {
      setError(
        err instanceof ApiError && err.status === 409
          ? 'A team with this name already exists'
          : 'Could not save team',
      );
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal open title={team ? `Edit ${team.name}` : 'Create team'} onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <Input name="name" label="Team name" defaultValue={team?.name} error={error} />
        <CheckboxGroup legend="Members">
          {technicians.length === 0 ? (
            <p className="text-sm text-fg-muted">No technicians yet.</p>
          ) : null}
          {technicians.map((t) => (
            <Checkbox
              key={t.userId}
              name="members"
              value={t.userId}
              label={t.fullName ?? t.email}
              description={t.role === 'ops_manager' ? 'Operations manager' : 'Field worker'}
              defaultChecked={team?.memberIds.includes(t.userId)}
            />
          ))}
        </CheckboxGroup>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            Save team
          </Button>
        </div>
      </form>
    </Modal>
  );
}

function TechnicianModal({
  tech,
  onClose,
  onSaved,
}: {
  tech: TechnicianProfile;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const firstWeekday = tech.workingHours.find((h) => h.dayOfWeek <= 5);

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    const days = f.getAll('days').map(Number);
    const startsAt = String(f.get('startsAt'));
    const endsAt = String(f.get('endsAt'));
    if (days.length && endsAt <= startsAt) return setError('End time must be after start time');
    setBusy(true);
    setError(undefined);
    try {
      await setSkills(tech.userId, f.getAll('skills').map(String) as Skill[]);
      await setWorkingHours(
        tech.userId,
        days.map((d) => ({ dayOfWeek: d, startsAt, endsAt })),
      );
      onSaved();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not save');
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal open title={`Edit ${tech.fullName ?? tech.email}`} onClose={onClose} size="lg">
      <form onSubmit={submit} className="flex flex-col gap-6" noValidate>
        <CheckboxGroup legend="Skills">
          {SKILLS.map((s) => (
            <Checkbox
              key={s.value}
              name="skills"
              value={s.value}
              label={s.label}
              defaultChecked={tech.skills.includes(s.value)}
            />
          ))}
        </CheckboxGroup>
        <CheckboxGroup legend="Working days (Europe/London)">
          <div className="flex flex-wrap gap-4">
            {DAYS.map((d, i) => (
              <Checkbox
                key={d}
                name="days"
                value={String(i + 1)}
                label={d}
                defaultChecked={tech.workingHours.some((h) => h.dayOfWeek === i + 1)}
              />
            ))}
          </div>
        </CheckboxGroup>
        <div className="grid grid-cols-2 gap-4">
          <Input
            name="startsAt"
            type="time"
            label="Starts"
            defaultValue={firstWeekday?.startsAt ?? '08:00'}
          />
          <Input
            name="endsAt"
            type="time"
            label="Ends"
            defaultValue={firstWeekday?.endsAt ?? '17:00'}
            error={error}
          />
        </div>
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            Save
          </Button>
        </div>
      </form>
    </Modal>
  );
}
