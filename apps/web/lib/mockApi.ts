/**
 * In-browser mock backend for UI development and Playwright (NEXT_PUBLIC_API_MOCKS=1).
 * Scenario via the page URL: ?scenario=empty | error | slow. SYNTHETIC DATA ONLY.
 * Mirrors the API contract closely enough for UI tests; the real rules are tested in Java.
 */
import {
  buildAsset,
  buildCustomer,
  buildCustomerPage,
  buildMe,
  buildSite,
  buildTeam,
  buildTechnicianProfile,
  buildUser,
  reseed,
} from '@trackdesk/contracts/mocks';
import type { Asset, Customer, Site, Team, TechnicianProfile, User } from '@trackdesk/contracts';

reseed(42);
let customers: Customer[] = buildCustomerPage(8).items;
const firstCustomer = customers[0]!;
let sites: Site[] = [
  buildSite({ customerId: firstCustomer.id, name: 'Main Building', locationSource: 'geocoded' }),
  buildSite({
    customerId: firstCustomer.id,
    name: 'Sports Hall',
    location: undefined,
    locationSource: undefined,
  }),
];
let assets: Asset[] = [
  buildAsset({
    siteId: sites[0]!.id,
    assetType: 'smoke_detector',
    standard: 'BS5839',
    locationDescription: 'Reception',
  }),
  buildAsset({
    siteId: sites[0]!.id,
    assetType: 'emergency_light',
    standard: 'BS5266',
    locationDescription: 'Stairwell B',
  }),
];
let technicians: TechnicianProfile[] = [
  buildTechnicianProfile({ fullName: 'Sam Patel', skills: ['BS5839'] }),
  buildTechnicianProfile({ fullName: 'Jo Evans', skills: ['BS5266'], workingHours: [] }),
];
let teams: Team[] = [buildTeam({ name: 'North', memberIds: [technicians[0]!.userId] })];
const users: User[] = [
  buildUser({ fullName: 'Olivia Owner', email: 'owner@example.test', role: 'company_owner' }),
  ...technicians.map((t) =>
    buildUser({ id: t.userId, fullName: t.fullName, email: t.email, role: 'field_worker' }),
  ),
];

const json = (status: number, body: unknown) =>
  new Response(body === undefined ? null : JSON.stringify(body), {
    status,
    headers: { 'Content-Type': status >= 400 ? 'application/problem+json' : 'application/json' },
  });
const page = <T>(items: T[]) => ({
  items,
  page: { page: 0, size: 20, totalElements: items.length, totalPages: 1 },
});
const problem = (status: number, code: string, detail?: string) =>
  json(status, { type: 'about:blank', title: code, status, code, detail });

export async function mockFetch(url: string, init?: RequestInit): Promise<Response> {
  const scenario = new URLSearchParams(window.location.search).get('scenario');
  const path = new URL(url, window.location.origin);
  const method = (init?.method ?? 'GET').toUpperCase();
  const body = () => JSON.parse(String(init?.body ?? '{}'));
  const p = path.pathname;
  const q = path.searchParams;

  if (scenario === 'slow') await new Promise((r) => setTimeout(r, 1500));
  if (p === '/v1/me') {
    const role = window.location.pathname.startsWith('/owner') ? 'company_owner' : 'ops_manager';
    return json(200, buildMe(role, { tenantName: 'Acme Fire and Safety Ltd' }));
  }
  if (scenario === 'error') return problem(500, 'internal', 'Mock failure');
  const empty = scenario === 'empty';

  // Customers
  if (p === '/v1/customers' && method === 'GET') {
    const search = q.get('search')?.toLowerCase() ?? '';
    return json(
      200,
      page(empty ? [] : customers.filter((c) => c.name.toLowerCase().includes(search))),
    );
  }
  if (p === '/v1/customers' && method === 'POST') {
    const b = body() as Partial<Customer>;
    if (!b.name?.trim())
      return json(400, {
        type: 'about:blank',
        title: 'Bad Request',
        status: 400,
        code: 'validation',
        errors: [{ field: 'name', message: 'must not be blank' }],
      });
    const created = buildCustomer({ ...b, name: b.name, version: 0 });
    customers = [created, ...customers];
    return json(201, created);
  }

  // Sites
  if (p === '/v1/sites' && method === 'GET') {
    const cid = q.get('customerId');
    const search = q.get('search')?.toLowerCase() ?? '';
    return json(
      200,
      page(
        empty
          ? []
          : sites.filter(
              (s) => (!cid || s.customerId === cid) && s.name.toLowerCase().includes(search),
            ),
      ),
    );
  }
  if (p === '/v1/sites' && method === 'POST') {
    const b = body() as Partial<Site>;
    const geocoded = !b.location && b.address?.postcode?.toUpperCase().startsWith('LS');
    const created = buildSite({
      ...b,
      location: b.location ?? (geocoded ? { latitude: 53.7997, longitude: -1.5492 } : undefined),
      locationSource: b.location ? 'manual' : geocoded ? 'geocoded' : undefined,
    });
    sites = [created, ...sites];
    return json(201, created);
  }
  const siteMatch = p.match(/^\/v1\/sites\/([^/]+)$/);
  if (siteMatch && method === 'GET') {
    const s = sites.find((x) => x.id === siteMatch[1]);
    return s ? json(200, s) : problem(404, 'not-found');
  }
  const importMatch = p.match(/^\/v1\/sites\/([^/]+)\/assets\/import$/);
  if (importMatch && method === 'POST') {
    const { rows } = body() as {
      rows: { assetType?: string; serialNumber?: string; locationDescription?: string }[];
    };
    const known = [
      'smoke_detector',
      'heat_detector',
      'call_point',
      'emergency_light',
      'exit_sign',
      'sounder',
    ];
    const errors: { row: number; message: string }[] = [];
    rows.forEach((r, i) => {
      const t = r.assetType?.toLowerCase().replace(/[\s-]+/g, '_');
      if (!t || !known.includes(t))
        errors.push({ row: i + 1, message: `Unknown asset type '${r.assetType}'` });
      else
        assets.push(
          buildAsset({
            siteId: importMatch[1],
            assetType: t as Asset['assetType'],
            locationDescription: r.locationDescription,
            serialNumber: r.serialNumber,
          }),
        );
    });
    return json(200, { created: rows.length - errors.length, errors, duplicateSerialWarnings: [] });
  }

  // Assets
  if (p === '/v1/assets' && method === 'GET') {
    return json(
      200,
      page(empty ? [] : assets.filter((a) => !q.get('siteId') || a.siteId === q.get('siteId'))),
    );
  }
  if (p === '/v1/assets' && method === 'POST') {
    const b = body() as Partial<Asset>;
    const standard = ['emergency_light', 'exit_sign', 'central_battery'].includes(b.assetType ?? '')
      ? 'BS5266'
      : 'BS5839';
    const created = buildAsset({ ...b, standard });
    assets = [...assets, created];
    return json(201, created);
  }

  // Users
  if (p === '/v1/users' && method === 'GET')
    return json(200, page(empty ? users.slice(0, 1) : users));
  const userMatch = p.match(/^\/v1\/users\/([^/]+)$/);
  if (userMatch && method === 'PATCH') {
    const u = users.find((x) => x.id === userMatch[1]);
    if (!u) return problem(404, 'not-found');
    Object.assign(u, body());
    return json(200, u);
  }
  if (p === '/v1/invitations' && method === 'POST') {
    const b = body() as { email: string; role: string };
    return json(201, {
      id: crypto.randomUUID(),
      email: b.email,
      role: b.role,
      status: 'pending',
      expiresAt: new Date(Date.now() + 7 * 86400_000).toISOString(),
    });
  }

  // Teams
  if (p === '/v1/teams' && method === 'GET') return json(200, empty ? [] : teams);
  if (p === '/v1/teams' && method === 'POST') {
    const b = body() as { name: string; memberIds?: string[] };
    if (teams.some((t) => t.name.toLowerCase() === b.name.toLowerCase()))
      return problem(409, 'duplicate-or-invalid-reference');
    const t = buildTeam({ name: b.name, memberIds: b.memberIds ?? [] });
    teams = [...teams, t];
    return json(201, t);
  }
  const teamMatch = p.match(/^\/v1\/teams\/([^/]+)$/);
  if (teamMatch && method === 'PUT') {
    const t = teams.find((x) => x.id === teamMatch[1]);
    if (!t) return problem(404, 'not-found');
    Object.assign(t, body());
    return json(200, t);
  }
  if (p === '/v1/technicians' && method === 'GET') return json(200, empty ? [] : technicians);
  const techMatch = p.match(/^\/v1\/technicians\/([^/]+)\/(working-hours|skills)$/);
  if (techMatch && method === 'PUT') {
    const t = technicians.find((x) => x.userId === techMatch[1]);
    if (!t) return problem(404, 'not-found');
    if (techMatch[2] === 'skills') t.skills = body();
    else t.workingHours = body();
    technicians = [...technicians];
    return json(200, t);
  }

  return problem(501, 'not-implemented');
}
