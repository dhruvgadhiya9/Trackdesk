import { describe, expect, it } from 'vitest';
import { parseCsv, toAssetRows } from './csv';

describe('parseCsv', () => {
  it('handles quotes, escaped quotes, commas and CRLF', () => {
    expect(parseCsv('a,b\r\n"x, y","say ""hi"""\n')).toEqual([
      ['a', 'b'],
      ['x, y', 'say "hi"'],
    ]);
  });
  it('drops blank lines', () => {
    expect(parseCsv('a\n\n\nb\n')).toEqual([['a'], ['b']]);
  });
});

describe('toAssetRows', () => {
  it('maps common header spellings and reports unknown columns', () => {
    const { rows, ignoredColumns } = toAssetRows(
      'Asset Type,Make,Serial Number,Location,Colour\nsmoke_detector,Apollo,SD-1,"Hall, level 1",red\n',
    );
    expect(rows).toEqual([
      {
        assetType: 'smoke_detector',
        manufacturer: 'Apollo',
        serialNumber: 'SD-1',
        locationDescription: 'Hall, level 1',
      },
    ]);
    expect(ignoredColumns).toEqual(['Colour']);
  });
});
