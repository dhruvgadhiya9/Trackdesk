import AxeBuilder from '@axe-core/playwright';
import { expect, test, type Page } from '@playwright/test';

// Sprint 1 screens (PRDs 02-05) against the mock API (synthetic data). Runs at 1280 and 1440.

async function expectNoA11yViolations(page: Page) {
  const results = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21aa'])
    .analyze();
  expect(results.violations).toEqual([]);
}

test.describe('Sites @mock-only', () => {
  test('lists sites and flags a missing location', async ({ page }) => {
    await page.goto('/ops/sites');
    await expect(page.getByRole('link', { name: 'Main Building' })).toBeVisible();
    const sportsHall = page.getByRole('row').filter({ hasText: 'Sports Hall' });
    await expect(sportsHall.getByText('Location missing')).toBeVisible();
    await expectNoA11yViolations(page);
  });

  test('empty, error and loading states', async ({ page }) => {
    await page.goto('/ops/sites?scenario=empty');
    await expect(page.getByTestId('empty-state')).toContainText('No sites for this customer');
    await page.goto('/ops/sites?scenario=error');
    await expect(page.getByTestId('error-state').first()).toBeVisible();
    await page.goto('/ops/sites?scenario=slow');
    await expect(page.getByTestId('loading-state').first()).toBeVisible();
  });

  test('creates a geocoded site and a site without location', async ({ page }) => {
    await page.goto('/ops/sites');
    await page.getByRole('button', { name: 'Add site' }).first().click();
    const dialog = page.getByRole('dialog', { name: 'Add site' });
    await dialog.getByRole('button', { name: 'Save site' }).click();
    await expect(dialog.getByText('Choose a customer')).toBeVisible();
    await dialog.getByLabel('Customer').selectOption({ index: 1 });
    await dialog.getByLabel('Site name').fill('Block C');
    await dialog.getByLabel('Postcode').fill('LS1 4AP');
    await dialog.getByRole('button', { name: 'Save site' }).click();
    await expect(page.getByText('Site "Block C" created')).toBeVisible();

    await page.getByRole('button', { name: 'Add site' }).first().click();
    await dialog.getByLabel('Customer').selectOption({ index: 1 });
    await dialog.getByLabel('Site name').fill('Unknown place');
    await dialog.getByLabel('Postcode').fill('ZZ9 9ZZ');
    await dialog.getByRole('button', { name: 'Save site' }).click();
    await expect(page.getByText(/location missing, geofence disabled/)).toBeVisible();
  });

  test('site detail shows assets and imports a CSV with row errors', async ({ page }) => {
    await page.goto('/ops/sites');
    await page.getByRole('link', { name: 'Main Building' }).click();
    await expect(page.getByRole('heading', { name: 'Main Building' })).toBeVisible();
    await expect(page.getByRole('cell', { name: 'Stairwell B' })).toBeVisible();
    await expectNoA11yViolations(page);

    await page.getByRole('button', { name: 'Import CSV' }).first().click();
    const dialog = page.getByRole('dialog', { name: 'Import assets from CSV' });
    await dialog.getByLabel('CSV file').setInputFiles({
      name: 'assets.csv',
      mimeType: 'text/csv',
      buffer: Buffer.from(
        'Asset Type,Serial Number,Location,Colour\nsmoke detector,SD-9,Hall,red\nflux capacitor,,Lab,\n',
      ),
    });
    await expect(dialog.getByText('1 created')).toBeVisible();
    await expect(dialog.getByText("Row 2: Unknown asset type 'flux capacitor'")).toBeVisible();
    await expect(dialog.getByText('Ignored columns: Colour')).toBeVisible();
  });
});

test.describe('Users @mock-only', () => {
  test('owner sees users, changes a role and disables a user', async ({ page }) => {
    await page.goto('/owner/team');
    await expect(page.getByRole('cell', { name: /Sam Patel/ })).toBeVisible();
    await page.getByLabel('Role for', { exact: false }).nth(1).selectOption('ops_manager');
    await expect(page.getByText(/updated$/)).toBeVisible();
    await page
      .getByRole('row')
      .filter({ hasText: 'Jo Evans' })
      .getByRole('button', { name: 'Disable' })
      .click();
    await expect(page.getByText(/disabled — they lose access within 15 minutes/)).toBeVisible();
    await expectNoA11yViolations(page);
  });

  test('error state', async ({ page }) => {
    await page.goto('/owner/team?scenario=error');
    await expect(page.getByTestId('error-state').first()).toBeVisible();
  });
});

test.describe('Teams @mock-only', () => {
  test('lists teams and technicians, creates a team, edits skills and hours', async ({ page }) => {
    await page.goto('/ops/teams');
    await expect(page.getByTestId('team-card')).toContainText('North');
    await expect(page.getByRole('cell', { name: 'Sam Patel' })).toBeVisible();
    await expectNoA11yViolations(page);

    await page.getByRole('button', { name: 'Create team' }).click();
    const dialog = page.getByRole('dialog', { name: 'Create team' });
    await dialog.getByLabel('Team name').fill('north');
    await dialog.getByLabel('Jo Evans').check();
    await dialog.getByRole('button', { name: 'Save team' }).click();
    await expect(dialog.getByText('A team with this name already exists')).toBeVisible();
    await dialog.getByLabel('Team name').fill('Emergency Lighting');
    await dialog.getByRole('button', { name: 'Save team' }).click();
    await expect(
      page.getByTestId('team-card').filter({ hasText: 'Emergency Lighting' }),
    ).toContainText('Jo Evans');

    await page
      .getByRole('row')
      .filter({ hasText: 'Jo Evans' })
      .getByRole('button', { name: 'Edit' })
      .click();
    const tech = page.getByRole('dialog', { name: 'Edit Jo Evans' });
    await tech.getByLabel('FIA certified').check();
    await tech.getByLabel('Mon').check();
    await tech.getByLabel('Ends').fill('07:00');
    await tech.getByRole('button', { name: 'Save' }).click();
    await expect(tech.getByText('End time must be after start time')).toBeVisible();
    await tech.getByLabel('Ends').fill('16:00');
    await tech.getByRole('button', { name: 'Save' }).click();
    await expect(page.getByRole('row').filter({ hasText: 'Jo Evans' })).toContainText(
      'Mon 08:00–16:00',
    );
  });

  test('empty state', async ({ page }) => {
    await page.goto('/ops/teams?scenario=empty');
    await expect(page.getByText('No teams — create one')).toBeVisible();
  });
});
