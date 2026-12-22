import { Injectable } from '@angular/core';
import { LOW_STOCK_THRESHOLD, Product } from '../entity/product';

export interface StockReportOptions {
  /** Maps a unit code (KILOGRAMS) to its symbol (kg). */
  unitSymbol: (code: string) => string;
  /** Human-readable description of active filters, shown under the title. */
  filterNote?: string;
}

const EUR = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR' });
const EUR_PRECISE = new Intl.NumberFormat('en-IE', { style: 'currency', currency: 'EUR', minimumFractionDigits: 2, maximumFractionDigits: 3 });
const NUM = new Intl.NumberFormat('en-IE', { maximumFractionDigits: 3 });

const BRAND: [number, number, number] = [15, 107, 79];
const SOFT: [number, number, number] = [227, 244, 236];

/** Builds and downloads a stock report PDF. jsPDF is loaded lazily so it stays out of the main bundle. */
@Injectable({ providedIn: 'root' })
export class PdfExportService {
  /** Downloads the report. */
  async exportStock(products: Product[], options: StockReportOptions): Promise<void> {
    const doc = await this.buildStockReport(products, options);
    doc.save(`stock-report-${new Date().toISOString().slice(0, 10)}.pdf`);
  }

  /** Builds the report document (separate from saving so it can be tested). */
  async buildStockReport(products: Product[], options: StockReportOptions) {
    const [{ jsPDF }, { default: autoTable }] = await Promise.all([import('jspdf'), import('jspdf-autotable')]);

    const doc = new jsPDF({ orientation: 'landscape', unit: 'pt', format: 'a4' });
    const pageW = doc.internal.pageSize.getWidth();
    const margin = 40;

    const status = (p: Product) => (p.quantity === 0 ? 'Out of stock' : p.quantity <= LOW_STOCK_THRESHOLD ? 'Low stock' : 'In stock');
    const value = (p: Product) => p.price * p.quantity;

    // ---- Aggregates ----
    const totalValue = products.reduce((s, p) => s + value(p), 0);
    const lowCount = products.filter((p) => p.quantity > 0 && p.quantity <= LOW_STOCK_THRESHOLD).length;
    const outCount = products.filter((p) => p.quantity === 0).length;

    const byCategory = new Map<string, { products: number; value: number; low: number; out: number }>();
    for (const p of products) {
      const key = p.category?.name ?? 'Uncategorised';
      const row = byCategory.get(key) ?? { products: 0, value: 0, low: 0, out: 0 };
      row.products++;
      row.value += value(p);
      if (p.quantity === 0) row.out++;
      else if (p.quantity <= LOW_STOCK_THRESHOLD) row.low++;
      byCategory.set(key, row);
    }
    const categoryRows = [...byCategory.entries()].sort((a, b) => b[1].value - a[1].value);

    // ---- Header band ----
    doc.setFillColor(...BRAND);
    doc.rect(0, 0, pageW, 70, 'F');
    doc.setTextColor(255, 255, 255);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(20);
    doc.text('Stock Report', margin, 36);
    doc.setFont('helvetica', 'normal');
    doc.setFontSize(10);
    const generated = new Date().toLocaleString('en-GB', { dateStyle: 'long', timeStyle: 'short' });
    doc.text(`Generated ${generated}`, margin, 54);
    doc.text('Grocery IMS', pageW - margin, 36, { align: 'right' });
    if (options.filterNote) doc.text(`Filter: ${options.filterNote}`, pageW - margin, 54, { align: 'right' });

    // ---- KPI cards ----
    const kpis: [string, string][] = [
      ['Products', String(products.length)],
      ['Categories', String(byCategory.size)],
      ['Total stock value', EUR.format(totalValue)],
      [`Low stock (<= ${LOW_STOCK_THRESHOLD})`, String(lowCount)],
      ['Out of stock', String(outCount)],
    ];
    const gap = 12;
    const cardW = (pageW - margin * 2 - gap * (kpis.length - 1)) / kpis.length;
    kpis.forEach(([label, val], i) => {
      const x = margin + i * (cardW + gap);
      doc.setFillColor(...SOFT);
      doc.roundedRect(x, 88, cardW, 52, 6, 6, 'F');
      doc.setTextColor(90, 110, 102);
      doc.setFontSize(9);
      doc.text(label, x + 12, 106);
      doc.setTextColor(28, 43, 38);
      doc.setFont('helvetica', 'bold');
      doc.setFontSize(15);
      doc.text(val, x + 12, 128);
      doc.setFont('helvetica', 'normal');
    });

    // ---- Summary by category ----
    doc.setTextColor(28, 43, 38);
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(13);
    doc.text('Summary by category', margin, 166);

    autoTable(doc, {
      startY: 174,
      margin: { left: margin, right: margin },
      head: [['Category', 'Products', 'Stock value', 'Share', 'Low stock', 'Out of stock']],
      body: categoryRows.map(([name, r]) => [
        name,
        String(r.products),
        EUR.format(r.value),
        totalValue > 0 ? `${((r.value / totalValue) * 100).toFixed(1)}%` : '0.0%',
        String(r.low),
        String(r.out),
      ]),
      foot: [['Total', String(products.length), EUR.format(totalValue), totalValue > 0 ? '100%' : '-', String(lowCount), String(outCount)]],
      theme: 'striped',
      headStyles: { fillColor: BRAND, textColor: 255 },
      footStyles: { fillColor: SOFT, textColor: [28, 43, 38], fontStyle: 'bold' },
      alternateRowStyles: { fillColor: [247, 250, 248] },
      styles: { fontSize: 9.5, cellPadding: 5 },
      columnStyles: {
        1: { halign: 'right' }, 2: { halign: 'right' }, 3: { halign: 'right' },
        4: { halign: 'right' }, 5: { halign: 'right' },
      },
    });

    // ---- Stock details ----
    const afterSummary = (doc as any).lastAutoTable.finalY as number;
    doc.setFont('helvetica', 'bold');
    doc.setFontSize(13);
    doc.setTextColor(28, 43, 38);
    const needsNewPage = afterSummary > doc.internal.pageSize.getHeight() - 140;
    if (needsNewPage) doc.addPage();
    const detailsTitleY = needsNewPage ? 50 : afterSummary + 30;
    doc.text('Stock details', margin, detailsTitleY);

    const sorted = [...products].sort(
      (a, b) => (a.category?.name ?? '').localeCompare(b.category?.name ?? '') || a.name.localeCompare(b.name),
    );

    autoTable(doc, {
      startY: detailsTitleY + 8,
      margin: { left: margin, right: margin, bottom: 40 },
      head: [['Product', 'Category', 'Supermarket', 'Unit price', 'In stock', 'Status', 'Stock value']],
      body: sorted.map((p) => {
        const sym = options.unitSymbol(p.unit);
        return [
          p.name,
          p.category?.name ?? '',
          p.supermarket?.name ?? '',
          `${EUR_PRECISE.format(p.price)} / ${sym}`,
          `${NUM.format(p.quantity)} ${sym}`,
          status(p),
          EUR.format(value(p)),
        ];
      }),
      theme: 'striped',
      headStyles: { fillColor: BRAND, textColor: 255 },
      alternateRowStyles: { fillColor: [247, 250, 248] },
      styles: { fontSize: 9, cellPadding: 4.5 },
      columnStyles: { 3: { halign: 'right' }, 4: { halign: 'right' }, 6: { halign: 'right' } },
      didParseCell: (data) => {
        if (data.section === 'body' && data.column.index === 5) {
          const s = String(data.cell.raw);
          if (s === 'Out of stock') data.cell.styles.textColor = [185, 28, 28];
          else if (s === 'Low stock') data.cell.styles.textColor = [180, 83, 9];
          else data.cell.styles.textColor = [4, 120, 87];
          data.cell.styles.fontStyle = 'bold';
        }
      },
    });

    // ---- Footer on every page ----
    const pages = doc.getNumberOfPages();
    const pageH = doc.internal.pageSize.getHeight();
    for (let i = 1; i <= pages; i++) {
      doc.setPage(i);
      doc.setFont('helvetica', 'normal');
      doc.setFontSize(8.5);
      doc.setTextColor(120, 135, 128);
      doc.text('Grocery IMS - stock report', margin, pageH - 18);
      doc.text(`Page ${i} of ${pages}`, pageW - margin, pageH - 18, { align: 'right' });
    }

    return doc;
  }
}
