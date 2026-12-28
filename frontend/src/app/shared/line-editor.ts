import { httpResource } from '@angular/common/http';
import { Component, computed, input, model, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatAutocompleteModule } from '@angular/material/autocomplete';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Page, Product } from '../core/models';
import { MoneyPipe, toMajor, toMinor } from './money';

export interface Line {
  product: Product;
  quantity: number;
  /** Used for purchase orders only. */
  unitCostMinor: number;
}

/** Search products and build the lines of a sale, a transfer or a purchase order. */
@Component({
  selector: 'app-line-editor',
  imports: [
    FormsModule,
    MatAutocompleteModule,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MoneyPipe,
  ],
  template: `
    <mat-form-field class="search">
      <mat-label>Ajouter un produit (nom ou SKU)</mat-label>
      <input
        matInput
        [ngModel]="search()"
        (ngModelChange)="onSearch($event)"
        [matAutocomplete]="auto"
        name="product-search"
      />
      <mat-autocomplete #auto="matAutocomplete" (optionSelected)="add($event.option.value)">
        @for (product of options(); track product.id) {
          <mat-option [value]="product">
            {{ product.name }} <span class="muted">{{ product.sku }}</span>
          </mat-option>
        }
      </mat-autocomplete>
    </mat-form-field>

    @if (lines().length > 0) {
      <div class="table-box">
        <table>
          <thead>
            <tr>
              <th>Produit</th>
              <th>Quantité</th>
              @if (mode() === 'purchase') {
                <th>Coût unitaire</th>
              }
              @if (mode() === 'sale') {
                <th class="num">Total</th>
              }
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (line of lines(); track line.product.id) {
              <tr>
                <td>{{ line.product.name }}</td>
                <td>
                  <input
                    class="small"
                    type="number"
                    min="1"
                    step="1"
                    [attr.aria-label]="'Quantité de ' + line.product.name"
                    [ngModel]="line.quantity"
                    (ngModelChange)="update(line, { quantity: $event })"
                  />
                </td>
                @if (mode() === 'purchase') {
                  <td>
                    <input
                      class="small"
                      type="number"
                      min="0"
                      [attr.aria-label]="'Coût unitaire de ' + line.product.name"
                      [ngModel]="cost(line)"
                      (ngModelChange)="setCost(line, $event)"
                    />
                    {{ line.product.currency }}
                  </td>
                }
                @if (mode() === 'sale') {
                  <td class="num">
                    {{ line.quantity * line.product.unitPriceMinor | money: line.product.currency }}
                  </td>
                }
                <td><button matButton type="button" (click)="remove(line)">Retirer</button></td>
              </tr>
            }
          </tbody>
        </table>
      </div>
    }
  `,
  styles: `
    .search {
      width: min(100%, 420px);
    }
    td {
      vertical-align: middle;
    }
    .small {
      width: 90px;
      padding: 6px 8px;
      font: inherit;
      border: 1px solid var(--mat-sys-outline);
      border-radius: 3px;
    }
  `,
})
export class LineEditor {
  readonly lines = model.required<Line[]>();
  readonly mode = input<'sale' | 'transfer' | 'purchase'>('transfer');

  protected readonly search = signal('');
  private readonly found = httpResource<Page<Product>>(() => ({
    url: '/api/products',
    params: { active: true, size: 10, search: this.search() },
  }));
  protected readonly options = computed(() => {
    const chosen = new Set(this.lines().map((l) => l.product.id));
    return this.found.hasValue() ? this.found.value().content.filter((p) => !chosen.has(p.id)) : [];
  });

  /** The field briefly holds the selected product itself: only text is a search. */
  protected onSearch(value: string | Product): void {
    this.search.set(typeof value === 'string' ? value : '');
  }

  protected add(product: Product): void {
    this.lines.update((lines) => [...lines, { product, quantity: 1, unitCostMinor: 0 }]);
    // Goes through a value so that the text field is emptied after the selection.
    this.search.set(' ');
    setTimeout(() => this.search.set(''));
  }

  protected update(line: Line, change: Partial<Line>): void {
    this.lines.update((lines) => lines.map((l) => (l === line ? { ...l, ...change } : l)));
  }

  protected remove(line: Line): void {
    this.lines.update((lines) => lines.filter((l) => l !== line));
  }

  protected cost(line: Line): number {
    return toMajor(line.unitCostMinor, line.product.currency);
  }

  protected setCost(line: Line, amount: number | null): void {
    this.update(line, { unitCostMinor: toMinor(amount ?? 0, line.product.currency) });
  }
}

/** At least one line, and whole quantities above zero. */
export function validLines(lines: Line[]): boolean {
  return lines.length > 0 && lines.every((l) => Number.isInteger(l.quantity) && l.quantity > 0);
}

export function toRequestLines(lines: Line[]) {
  return lines.map((l) => ({ productId: l.product.id, quantity: l.quantity }));
}
