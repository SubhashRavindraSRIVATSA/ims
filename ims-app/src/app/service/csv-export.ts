import { Product } from '../entity/product';

/** Quotes every cell; text that a spreadsheet would run as a formula is prefixed with an apostrophe. */
function cell(value: unknown): string {
  let text = String(value ?? '');
  if (typeof value === 'string' && /^[=+\-@\t\r]/.test(text)) text = "'" + text;
  return '"' + text.replace(/"/g, '""') + '"';
}

/** Semicolon-separated with decimal commas, which French Excel opens directly. */
export function productsToCsv(products: Product[], unitSymbol: (code: string) => string): string {
  const num = (n: number) => String(n).replace('.', ',');
  const rows: unknown[][] = [['Product', 'Description', 'Category', 'Supermarket', 'Quantity', 'Unit', 'Price per unit (EUR)']];
  for (const p of products) {
    rows.push([p.name, p.description, p.category?.name, p.supermarket?.name, num(p.quantity), unitSymbol(p.unit), num(p.price)]);
  }
  return rows.map((r) => r.map(cell).join(';')).join('\r\n');
}

export function downloadCsv(filename: string, csv: string): void {
  // The byte order mark makes Excel read the file as UTF-8 (accents, euro sign).
  const url = URL.createObjectURL(new Blob(['\uFEFF' + csv], { type: 'text/csv;charset=utf-8' }));
  const link = document.createElement('a');
  link.href = url;
  link.download = filename;
  link.click();
  URL.revokeObjectURL(url);
}
