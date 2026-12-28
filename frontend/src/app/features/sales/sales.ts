import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { Locations } from '../../core/locations';
import { Page, Sale } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { Line, LineEditor, toRequestLines, validLines } from '../../shared/line-editor';
import { LocationFilter, params } from '../../shared/location-filter';
import { MoneyPipe } from '../../shared/money';
import { Pager } from '../../shared/pager';

/** Works without HTTPS too, unlike crypto.randomUUID. */
function newKey(): string {
  return Array.from(crypto.getRandomValues(new Uint8Array(16)), (b) => b.toString(16).padStart(2, '0')).join(
    '',
  );
}

@Component({
  selector: 'app-sales',
  imports: [
    DatePipe,
    FormsModule,
    LineEditor,
    LocationFilter,
    MatButtonModule,
    MatFormFieldModule,
    MatSelectModule,
    MoneyPipe,
    Pager,
  ],
  template: `
    <div class="page-head"><h1>Ventes</h1></div>
    <section class="panel">
      <h2>Nouvelle vente</h2>
      @if (locations.mine().length > 1) {
        <mat-form-field>
          <mat-label>Lieu de vente</mat-label>
          <mat-select [(ngModel)]="saleLocation">
            @for (l of locations.mine(); track l.id) {
              <mat-option [value]="l.id">{{ l.name }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      }
      <app-line-editor mode="sale" [(lines)]="lines" />
      @if (lines().length > 0) {
        <p class="row">
          <strong>Total : {{ total() | money: lines()[0].product.currency }}</strong>
          <button matButton="filled" [disabled]="!ready() || busy()" (click)="save()">
            Enregistrer la vente
          </button>
        </p>
      }
    </section>

    <section class="panel">
      <h2>Historique</h2>
      <app-location-filter [(location)]="location" />
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>N°</th>
              <th>Date</th>
              <th>Lieu</th>
              <th>Articles</th>
              <th class="num">Total</th>
            </tr>
          </thead>
          <tbody>
            @for (sale of page()?.content; track sale.id) {
              <tr>
                <td data-label="N°">{{ sale.id }}</td>
                <td data-label="Date" class="nowrap">{{ sale.createdAt | date: 'dd/MM/yy HH:mm' }}</td>
                <td data-label="Lieu" class="nowrap">{{ locations.name(sale.locationId) }}</td>
                <td data-label="Articles">
                  {{ summary(sale) }}
                </td>
                <td data-label="Total" class="num">{{ sale.totalMinor | money: sale.currency }}</td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager [data]="page()" [failed]="!!sales.error()" [(index)]="index" empty="Aucune vente." />
    </section>
  `,
})
export class Sales {
  protected readonly locations = inject(Locations);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);

  protected readonly lines = signal<Line[]>([]);
  protected readonly saleLocation = linkedSignal(() => this.locations.mine()[0]?.id ?? null);
  protected readonly busy = signal(false);
  protected readonly total = computed(() =>
    this.lines().reduce((sum, l) => sum + l.quantity * l.product.unitPriceMinor, 0),
  );
  protected readonly ready = computed(() => this.saleLocation() !== null && validLines(this.lines()));

  /** Kept until the sale is confirmed: sending the same form again cannot create a second sale. */
  private key = newKey();

  protected readonly location = signal<number | null>(null);
  protected readonly index = linkedSignal<unknown, number>({ source: this.location, computation: () => 0 });
  protected readonly sales = httpResource<Page<Sale>>(() => ({
    url: '/api/sales',
    params: params({ page: this.index(), locationId: this.location() }),
  }));

  protected page() {
    return this.sales.hasValue() ? this.sales.value() : undefined;
  }

  protected summary(sale: Sale): string {
    return sale.lines.map((l) => `${l.quantity} ${l.productName}`).join(', ');
  }

  protected save(): void {
    this.busy.set(true);
    const body = { locationId: this.saleLocation(), lines: toRequestLines(this.lines()) };
    this.http.post<Sale>('/api/sales', body, { headers: { 'Idempotency-Key': this.key } }).subscribe({
      next: (sale) => {
        this.key = newKey();
        this.lines.set([]);
        this.busy.set(false);
        this.notifier.success(`Vente n° ${sale.id} enregistrée`);
        this.sales.reload();
      },
      error: (e: HttpErrorResponse) => {
        this.busy.set(false);
        if (e.error?.code === 'IDEMPOTENCY_KEY_REUSED') {
          // The first attempt had been recorded, but its answer was lost and the form was then changed.
          this.key = newKey();
          this.sales.reload();
          this.notifier.success(
            "La première version de cette vente a déjà été enregistrée : vérifiez l'historique",
          );
        } else {
          this.notifier.error(e);
        }
      },
    });
  }
}
