/**
 * Minimal RFC 4180 CSV parser for asset import (quoted fields, escaped quotes, CRLF).
 * Returns rows as objects keyed by the normalised header (lowercase, no spaces/underscores).
 */
export function parseCsv(text: string): string[][] {
  const rows: string[][] = [];
  let row: string[] = [];
  let field = '';
  let quoted = false;
  for (let i = 0; i < text.length; i++) {
    const ch = text[i]!;
    if (quoted) {
      if (ch === '"' && text[i + 1] === '"') {
        field += '"';
        i++;
      } else if (ch === '"') {
        quoted = false;
      } else {
        field += ch;
      }
    } else if (ch === '"') {
      quoted = true;
    } else if (ch === ',') {
      row.push(field);
      field = '';
    } else if (ch === '\n' || ch === '\r') {
      if (ch === '\r' && text[i + 1] === '\n') i++;
      row.push(field);
      rows.push(row);
      row = [];
      field = '';
    } else {
      field += ch;
    }
  }
  if (field !== '' || row.length > 0) {
    row.push(field);
    rows.push(row);
  }
  return rows.filter((r) => r.some((c) => c.trim() !== ''));
}

const HEADER_MAP: Record<string, string> = {
  type: 'assetType',
  assettype: 'assetType',
  manufacturer: 'manufacturer',
  make: 'manufacturer',
  model: 'model',
  serial: 'serialNumber',
  serialnumber: 'serialNumber',
  location: 'locationDescription',
  locationdescription: 'locationDescription',
  installed: 'installedOn',
  installedon: 'installedOn',
};

export type AssetCsvRow = Partial<
  Record<
    'assetType' | 'manufacturer' | 'model' | 'serialNumber' | 'locationDescription' | 'installedOn',
    string
  >
>;

/** Maps CSV rows to import rows. Unknown columns are ignored and reported. */
export function toAssetRows(text: string): { rows: AssetCsvRow[]; ignoredColumns: string[] } {
  const [header, ...data] = parseCsv(text);
  if (!header) return { rows: [], ignoredColumns: [] };
  const keys = header.map((h) => HEADER_MAP[h.toLowerCase().replace(/[\s_-]/g, '')]);
  const ignoredColumns = header.filter((_, i) => !keys[i]);
  const rows = data.map((cells) => {
    const row: AssetCsvRow = {};
    cells.forEach((value, i) => {
      const key = keys[i] as keyof AssetCsvRow | undefined;
      if (key && value.trim() !== '') row[key] = value.trim();
    });
    return row;
  });
  return { rows, ignoredColumns };
}
