'use client';

import Link from 'next/link';
import { useState, type FormEvent } from 'react';
import {
  ApiError,
  createSite,
  listCustomers,
  listSites,
  unwrap,
  type Site,
} from '@trackdesk/contracts';
import {
  Badge,
  Button,
  EmptyState,
  ErrorState,
  Input,
  LoadingState,
  Modal,
  PageHeader,
  Select,
  Table,
  useToast,
} from '@trackdesk/ui';
import { useLoad } from '@/lib/useLoad';

/** Sites list with customer filter and create (PRD 02). `basePath` = "/ops" or "/owner". */
export function SitesScreen({ basePath }: { basePath: string }) {
  const [customerId, setCustomerId] = useState('');
  const [search, setSearch] = useState('');
  const [creating, setCreating] = useState(false);
  const toast = useToast();

  const [customers] = useLoad(async () => unwrap(await listCustomers({ size: 100 })).items, []);
  const [sites, reload] = useLoad(
    async () =>
      unwrap(await listSites({ customerId: customerId || undefined, search: search || undefined })),
    [customerId, search],
  );

  const customerOptions =
    customers.kind === 'ready' ? customers.data.map((c) => ({ value: c.id, label: c.name })) : [];
  const customerName = (id: string) =>
    customers.kind === 'ready' ? (customers.data.find((c) => c.id === id)?.name ?? '–') : '–';

  return (
    <>
      <PageHeader
        title="Sites"
        description="Customer premises. A site needs a location for geofenced arrival."
        actions={<Button onClick={() => setCreating(true)}>Add site</Button>}
      />
      <div className="mb-4 grid max-w-2xl grid-cols-2 gap-4">
        <Select
          label="Customer"
          placeholder="All customers"
          options={customerOptions}
          value={customerId}
          onChange={(e) => setCustomerId(e.target.value)}
        />
        <Input
          label="Search sites"
          placeholder="Name contains…"
          value={search}
          onChange={(e) => setSearch(e.target.value)}
        />
      </div>

      {sites.kind === 'loading' ? <LoadingState label="Loading sites" rows={5} /> : null}
      {sites.kind === 'error' ? <ErrorState description={sites.message} onRetry={reload} /> : null}
      {sites.kind === 'ready' && sites.data.items.length === 0 ? (
        <EmptyState
          title="No sites for this customer"
          description="Add a site with an address or a map pin."
          action={<Button onClick={() => setCreating(true)}>Add site</Button>}
        />
      ) : null}
      {sites.kind === 'ready' && sites.data.items.length > 0 ? (
        <Table<Site>
          caption="Sites"
          rows={sites.data.items}
          rowKey={(s) => s.id}
          columns={[
            {
              key: 'name',
              header: 'Site',
              render: (s) => (
                <Link className="font-medium text-fg-link" href={`${basePath}/sites/${s.id}`}>
                  {s.name}
                </Link>
              ),
            },
            { key: 'customer', header: 'Customer', render: (s) => customerName(s.customerId) },
            { key: 'postcode', header: 'Postcode', render: (s) => s.address?.postcode ?? '–' },
            {
              key: 'location',
              header: 'Location',
              render: (s) =>
                s.location ? (
                  <Badge tone="success">
                    {s.locationSource === 'manual' ? 'Pinned' : 'Geocoded'}
                  </Badge>
                ) : (
                  <Badge tone="warning">Location missing</Badge>
                ),
            },
          ]}
        />
      ) : null}

      <CreateSiteModal
        open={creating}
        customerOptions={customerOptions}
        defaultCustomerId={customerId}
        onClose={() => setCreating(false)}
        onCreated={(s) => {
          setCreating(false);
          toast(
            s.location
              ? `Site "${s.name}" created`
              : `Site "${s.name}" created — location missing, geofence disabled`,
            s.location ? 'success' : 'info',
          );
          reload();
        }}
      />
    </>
  );
}

function CreateSiteModal({
  open,
  customerOptions,
  defaultCustomerId,
  onClose,
  onCreated,
}: {
  open: boolean;
  customerOptions: { value: string; label: string }[];
  defaultCustomerId: string;
  onClose: () => void;
  onCreated: (s: Site) => void;
}) {
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [busy, setBusy] = useState(false);

  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    const get = (k: string) => String(f.get(k) ?? '').trim();
    const next: Record<string, string> = {};
    if (!get('customerId')) next.customerId = 'Choose a customer';
    if (!get('name')) next.name = 'Name is required';
    const lat = get('latitude');
    const lng = get('longitude');
    if ((lat && !lng) || (!lat && lng)) next.latitude = 'Enter both latitude and longitude';
    if (Object.keys(next).length) return setErrors(next);
    setBusy(true);
    setErrors({});
    try {
      const site = unwrap(
        await createSite({
          customerId: get('customerId'),
          name: get('name'),
          address: {
            line1: get('line1') || undefined,
            city: get('city') || undefined,
            postcode: get('postcode') || undefined,
          },
          location: lat && lng ? { latitude: Number(lat), longitude: Number(lng) } : undefined,
          accessNotes: get('accessNotes') || undefined,
        }),
      );
      onCreated(site);
    } catch (err) {
      setErrors({ form: err instanceof ApiError ? err.message : 'Could not create site' });
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal open={open} title="Add site" onClose={onClose} size="lg">
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <Select
          name="customerId"
          label="Customer"
          placeholder="Choose…"
          options={customerOptions}
          defaultValue={defaultCustomerId}
          error={errors.customerId}
        />
        <Input name="name" label="Site name" error={errors.name} />
        <Input name="line1" label="Address line 1" />
        <div className="grid grid-cols-2 gap-4">
          <Input name="city" label="City" />
          <Input name="postcode" label="Postcode" hint="Used to geocode the site" />
        </div>
        <div className="grid grid-cols-2 gap-4">
          <Input
            name="latitude"
            label="Latitude (optional pin)"
            inputMode="decimal"
            error={errors.latitude}
          />
          <Input name="longitude" label="Longitude (optional pin)" inputMode="decimal" />
        </div>
        <Input name="accessNotes" label="Access notes" hint="Key safe, contact, parking" />
        {errors.form ? (
          <p role="alert" className="text-sm text-danger-fg">
            {errors.form}
          </p>
        ) : null}
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            Save site
          </Button>
        </div>
      </form>
    </Modal>
  );
}
