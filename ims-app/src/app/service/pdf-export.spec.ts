import { TestBed } from '@angular/core/testing';
import { PdfExportService } from './pdf-export';
import { Product } from '../entity/product';

const sample = (over: Partial<Product>): Product => ({
  id: 1, name: 'Rice', description: '', price: 3.2, quantity: 20, unit: 'KILOGRAMS', icon: null,
  category: { id: 1, name: 'Grains' }, supermarket: { id: 1, name: 'Lidl' }, ...over,
});

describe('PdfExportService', () => {
  it('builds a stock report PDF', async () => {
    const service = TestBed.inject(PdfExportService);
    const doc = await service.buildStockReport(
      [
        sample({}),
        sample({ id: 2, name: 'Milk', quantity: 3, unit: 'LITRES', category: { id: 2, name: 'Dairy' } }),
        sample({ id: 3, name: 'Eggs', quantity: 0, unit: 'UNITS', category: { id: 2, name: 'Dairy' } }),
      ],
      { unitSymbol: (c) => ({ KILOGRAMS: 'kg', LITRES: 'L', UNITS: 'pcs' } as Record<string, string>)[c] ?? '' },
    );

    const bytes = new Uint8Array(doc.output('arraybuffer') as ArrayBuffer);
    expect(bytes.byteLength).toBeGreaterThan(2000);
    expect(new TextDecoder().decode(bytes.slice(0, 5))).toBe('%PDF-');
    expect(doc.getNumberOfPages()).toBeGreaterThanOrEqual(1);
  });
});
