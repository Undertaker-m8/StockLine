import { StockLine } from '../../core/models';
import { Line } from '../../shared/line-editor';

export interface Source {
  id: number;
  name: string;
  /** Available quantities, ready to display. */
  stock: string;
  /** Has enough of every requested product. */
  complete: boolean;
}

/** Locations that can supply the request, the ones that cover it entirely first. */
export function findSources(stock: StockLine[], lines: Line[], destination: number | null): Source[] {
  const byLocation = new Map<number, StockLine[]>();
  for (const line of stock) {
    if (line.locationId !== destination) {
      byLocation.set(line.locationId, [...(byLocation.get(line.locationId) ?? []), line]);
    }
  }
  return [...byLocation.entries()]
    .map(([id, available]) => ({
      id,
      name: available[0].locationName,
      stock: available.map((s) => `${s.quantity} ${s.productName}`).join(' ; '),
      complete: lines.every((l) =>
        available.some((s) => s.productId === l.product.id && s.quantity >= l.quantity),
      ),
    }))
    .sort((a, b) => Number(b.complete) - Number(a.complete) || a.name.localeCompare(b.name, 'fr'));
}
