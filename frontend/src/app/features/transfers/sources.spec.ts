import { Product, StockLine } from '../../core/models';
import { findSources } from './sources';

function stock(locationId: number, productId: number, quantity: number): StockLine {
  return {
    locationId,
    locationName: `Lieu ${locationId}`,
    productId,
    productName: `Pièce ${productId}`,
    quantity,
  } as StockLine;
}

function line(id: number, quantity: number) {
  return { product: { id } as Product, quantity, unitCostMinor: 0 };
}

describe('findSources', () => {
  it('puts complete sources first and leaves out the destination', () => {
    const available = [stock(1, 7, 100), stock(2, 7, 3), stock(3, 7, 20), stock(3, 8, 5)];

    const sources = findSources(available, [line(7, 10), line(8, 2)], 1);

    expect(sources.map((s) => [s.id, s.complete])).toEqual([
      [3, true],
      [2, false],
    ]);
    expect(sources[0].stock).toBe('20 Pièce 7 ; 5 Pièce 8');
  });
});
