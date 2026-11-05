'use client';

import { useState, type ChangeEvent, type FormEvent } from 'react';
import {
  ApiError,
  createAsset,
  getSite,
  importAssets,
  listAssets,
  unwrap,
  type Asset,
  type AssetImportResult,
  type AssetType,
} from '@trackdesk/contracts';
import {
  Badge,
  Button,
  Card,
  CardHeader,
  EmptyState,
  ErrorState,
  Input,
  LoadingState,
  MapPanel,
  Modal,
  PageHeader,
  Select,
  Table,
  useToast,
} from '@trackdesk/ui';
import { toAssetRows } from '@/lib/csv';
import { useLoad } from '@/lib/useLoad';

const ASSET_TYPES: { value: AssetType; label: string }[] = [
  { value: 'fire_alarm_panel', label: 'Fire alarm panel (BS 5839)' },
  { value: 'smoke_detector', label: 'Smoke detector (BS 5839)' },
  { value: 'heat_detector', label: 'Heat detector (BS 5839)' },
  { value: 'call_point', label: 'Manual call point (BS 5839)' },
  { value: 'sounder', label: 'Sounder (BS 5839)' },
  { value: 'beacon', label: 'Beacon (BS 5839)' },
  { value: 'emergency_light', label: 'Emergency light (BS 5266)' },
  { value: 'exit_sign', label: 'Exit sign (BS 5266)' },
  { value: 'central_battery', label: 'Central battery (BS 5266)' },
  { value: 'other', label: 'Other' },
];
const typeLabel = (t: AssetType) =>
  ASSET_TYPES.find((x) => x.value === t)?.label.replace(/ \(.*\)/, '') ?? t;

/** Site detail with its BS 5839 / BS 5266 asset register (PRDs 02, 03). */
export function SiteDetailScreen({ siteId }: { siteId: string }) {
  const [site] = useLoad(async () => unwrap(await getSite(siteId)), [siteId]);
  const [assets, reloadAssets] = useLoad(
    async () => unwrap(await listAssets({ siteId, size: 100 })),
    [siteId],
  );
  const [adding, setAdding] = useState(false);
  const [importing, setImporting] = useState(false);
  const toast = useToast();

  if (site.kind === 'loading') return <LoadingState label="Loading site" />;
  if (site.kind === 'error') return <ErrorState description={site.message} />;
  const s = site.data;

  return (
    <>
      <PageHeader
        title={s.name}
        description={
          [s.address?.line1, s.address?.city, s.address?.postcode].filter(Boolean).join(', ') ||
          'No address'
        }
        actions={
          <>
            <Button variant="secondary" onClick={() => setImporting(true)}>
              Import CSV
            </Button>
            <Button onClick={() => setAdding(true)}>Add asset</Button>
          </>
        }
      />
      <div className="mb-6 grid grid-cols-3 gap-4">
        <Card className="col-span-1">
          <CardHeader title="Site" />
          <dl className="flex flex-col gap-2 text-sm">
            <div>
              <dt className="text-fg-muted">Location</dt>
              <dd>
                {s.location ? (
                  <Badge tone="success">
                    {s.locationSource === 'manual' ? 'Pinned' : 'Geocoded'}
                  </Badge>
                ) : (
                  <Badge tone="warning">Location missing — geofence disabled</Badge>
                )}
              </dd>
            </div>
            <div>
              <dt className="text-fg-muted">Access notes</dt>
              <dd>{s.accessNotes ?? '–'}</dd>
            </div>
          </dl>
        </Card>
        <div className="col-span-2">
          {s.location ? (
            <MapPanel
              title="Site location"
              markers={[{ id: s.id, label: s.name, kind: 'site', ...s.location }]}
            />
          ) : (
            <EmptyState
              title="No location"
              description="Edit the site to add a postcode or map pin."
            />
          )}
        </div>
      </div>

      <h2 className="mb-3 text-lg font-semibold">Assets</h2>
      {assets.kind === 'loading' ? <LoadingState label="Loading assets" rows={4} /> : null}
      {assets.kind === 'error' ? (
        <ErrorState description={assets.message} onRetry={reloadAssets} />
      ) : null}
      {assets.kind === 'ready' && assets.data.items.length === 0 ? (
        <EmptyState
          title="No assets registered"
          description="Import a CSV or add assets one by one."
          action={<Button onClick={() => setImporting(true)}>Import CSV</Button>}
        />
      ) : null}
      {assets.kind === 'ready' && assets.data.items.length > 0 ? (
        <Table<Asset>
          caption="Assets"
          rows={assets.data.items}
          rowKey={(a) => a.id}
          columns={[
            { key: 'type', header: 'Type', render: (a) => typeLabel(a.assetType) },
            {
              key: 'standard',
              header: 'Standard',
              render: (a) => <Badge tone="info">{a.standard}</Badge>,
            },
            { key: 'where', header: 'Location', render: (a) => a.locationDescription ?? '–' },
            { key: 'make', header: 'Manufacturer', render: (a) => a.manufacturer ?? '–' },
            { key: 'serial', header: 'Serial', render: (a) => a.serialNumber ?? '–' },
          ]}
        />
      ) : null}

      <AddAssetModal
        open={adding}
        siteId={siteId}
        onClose={() => setAdding(false)}
        onCreated={() => {
          setAdding(false);
          toast('Asset added', 'success');
          reloadAssets();
        }}
      />
      <ImportModal
        open={importing}
        siteId={siteId}
        onClose={() => setImporting(false)}
        onImported={(r) => {
          toast(`${r.created} assets imported`, r.errors.length ? 'info' : 'success');
          reloadAssets();
        }}
      />
    </>
  );
}

function AddAssetModal({
  open,
  siteId,
  onClose,
  onCreated,
}: {
  open: boolean;
  siteId: string;
  onClose: () => void;
  onCreated: () => void;
}) {
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);
  async function submit(e: FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    const get = (k: string) => String(f.get(k) ?? '').trim() || undefined;
    if (!get('assetType')) return setError('Choose an asset type');
    setBusy(true);
    setError(undefined);
    try {
      await createAsset({
        siteId,
        assetType: get('assetType') as AssetType,
        locationDescription: get('locationDescription'),
        manufacturer: get('manufacturer'),
        serialNumber: get('serialNumber'),
      });
      onCreated();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Could not add asset');
    } finally {
      setBusy(false);
    }
  }
  return (
    <Modal open={open} title="Add asset" onClose={onClose}>
      <form onSubmit={submit} className="flex flex-col gap-4" noValidate>
        <Select
          name="assetType"
          label="Type"
          placeholder="Choose…"
          options={ASSET_TYPES}
          error={error}
        />
        <Input name="locationDescription" label="Where is it?" placeholder="Stairwell B, level 2" />
        <Input name="manufacturer" label="Manufacturer" />
        <Input name="serialNumber" label="Serial number" />
        <div className="flex justify-end gap-2">
          <Button type="button" variant="secondary" onClick={onClose}>
            Cancel
          </Button>
          <Button type="submit" loading={busy}>
            Save asset
          </Button>
        </div>
      </form>
    </Modal>
  );
}

function ImportModal({
  open,
  siteId,
  onClose,
  onImported,
}: {
  open: boolean;
  siteId: string;
  onClose: () => void;
  onImported: (r: AssetImportResult) => void;
}) {
  const [result, setResult] = useState<AssetImportResult>();
  const [ignored, setIgnored] = useState<string[]>([]);
  const [error, setError] = useState<string>();
  const [busy, setBusy] = useState(false);

  async function onFile(e: ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    setError(undefined);
    setResult(undefined);
    const { rows, ignoredColumns } = toAssetRows(await file.text());
    setIgnored(ignoredColumns);
    if (rows.length === 0) return setError('The file has no data rows.');
    if (rows.length > 1000) return setError('Maximum 1000 rows per import.');
    setBusy(true);
    try {
      const r = unwrap(await importAssets(siteId, { rows }));
      setResult(r);
      onImported(r);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Import failed');
    } finally {
      setBusy(false);
    }
  }

  return (
    <Modal
      open={open}
      title="Import assets from CSV"
      onClose={() => {
        setResult(undefined);
        onClose();
      }}
    >
      <div className="flex flex-col gap-4">
        <p className="text-sm text-fg-muted">
          Columns: Asset Type, Manufacturer, Model, Serial Number, Location, Installed (YYYY-MM-DD).
        </p>
        <Input
          type="file"
          accept=".csv,text/csv"
          label="CSV file"
          onChange={onFile}
          disabled={busy}
          error={error}
        />
        {busy ? <LoadingState label="Importing" rows={1} /> : null}
        {ignored.length ? (
          <p className="text-xs text-fg-muted">Ignored columns: {ignored.join(', ')}</p>
        ) : null}
        {result ? (
          <div role="status" className="flex flex-col gap-2 text-sm">
            <p>
              <Badge tone="success">{result.created} created</Badge>{' '}
              {result.errors.length ? (
                <Badge tone="danger">{result.errors.length} rejected</Badge>
              ) : null}
            </p>
            {result.errors.length ? (
              <ul className="list-disc pl-5 text-danger-fg">
                {result.errors.map((e) => (
                  <li key={e.row}>
                    Row {e.row}: {e.message}
                  </li>
                ))}
              </ul>
            ) : null}
            {result.duplicateSerialWarnings.length ? (
              <p className="text-warning-fg">
                Duplicate serial numbers: {result.duplicateSerialWarnings.join(', ')}
              </p>
            ) : null}
          </div>
        ) : null}
      </div>
    </Modal>
  );
}
