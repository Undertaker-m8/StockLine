import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Movement, Page, Product } from '../../core/models';
import { LabelPipe } from '../../shared/labels';
import { LocationFilter, params } from '../../shared/location-filter';
import { Pager } from '../../shared/pager';

/** Start of a local day as sent to the API; the end date is included in the period. */
export function dayStart(date: string, plusDays = 0): string | null {
  if (!date) {
    return null;
  }
  const [year, month, day] = date.split('-').map(Number);
  return new Date(year, month - 1, day + plusDays).toISOString();
}

@Component({
  selector: 'app-movements',
  imports: [
    DatePipe,
    FormsModule,
    LabelPipe,
    LocationFilter,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    Pager,
  ],
  template: `
    <div class="page-head"><h1>Mouvements</h1></div>
    <section class="panel">
      <div class="row">
        <app-location-filter [(location)]="location" />
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Produit</mat-label>
          <mat-select [(ngModel)]="product">
            <mat-option [value]="null">Tous les produits</mat-option>
            @for (p of productOptions(); track p.id) {
              <mat-option [value]="p.id">{{ p.name }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Du</mat-label>
          <input matInput type="date" [(ngModel)]="from" />
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Au</mat-label>
          <input matInput type="date" [(ngModel)]="to" />
        </mat-form-field>
      </div>
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>Date</th>
              <th>Produit</th>
              <th>Lieu</th>
              <th>Type</th>
              <th class="num">Quantité</th>
              <th>Par</th>
              <th>Note</th>
            </tr>
          </thead>
          <tbody>
            @for (m of page()?.content; track m.id) {
              <tr>
                <td data-label="Date" class="nowrap">{{ m.occurredAt | date: 'dd/MM/yy HH:mm' }}</td>
                <td data-label="Produit">{{ m.productName }}</td>
                <td data-label="Lieu" class="nowrap">{{ m.locationName }}</td>
                <td data-label="Type">
                  {{ m.type | label }}{{ m.referenceId && m.type !== 'LOSS' ? ' n° ' + m.referenceId : '' }}
                </td>
                <td data-label="Quantité" class="num">
                  {{ m.quantityDelta > 0 ? '+' : '' }}{{ m.quantityDelta }}
                </td>
                <td data-label="Par">{{ m.actorEmail }}</td>
                <td data-label="Note">{{ m.note }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager [data]="page()" [failed]="!!movements.error()" [(index)]="index" empty="Aucun mouvement." />
    </section>
  `,
})
export class Movements {
  protected readonly location = signal<number | null>(null);
  protected readonly product = signal<number | null>(null);
  protected readonly from = signal('');
  protected readonly to = signal('');
  protected readonly index = linkedSignal<unknown, number>({
    source: () => [this.location(), this.product(), this.from(), this.to()],
    computation: () => 0,
  });
  private readonly products = httpResource<Page<Product>>(() => '/api/products?size=100');
  protected readonly movements = httpResource<Page<Movement>>(() => ({
    url: '/api/movements',
    params: params({
      page: this.index(),
      locationId: this.location(),
      productId: this.product(),
      from: dayStart(this.from()),
      to: dayStart(this.to(), 1),
    }),
  }));

  protected productOptions() {
    return this.products.hasValue() ? this.products.value().content : [];
  }

  protected page() {
    return this.movements.hasValue() ? this.movements.value() : undefined;
  }
}
