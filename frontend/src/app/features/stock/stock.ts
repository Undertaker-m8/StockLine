import { httpResource } from '@angular/common/http';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { RouterLink } from '@angular/router';
import { Auth } from '../../core/auth';
import { Page, StockLine } from '../../core/models';
import { LocationFilter, params } from '../../shared/location-filter';
import { Pager } from '../../shared/pager';
import { AdjustmentDialog } from './adjustment-dialog';

@Component({
  selector: 'app-stock',
  imports: [
    FormsModule,
    LocationFilter,
    MatButtonModule,
    MatButtonToggleModule,
    MatFormFieldModule,
    MatInputModule,
    Pager,
    RouterLink,
  ],
  template: `
    <div class="page-head"><h1>Stock</h1></div>
    <section class="panel">
      <div class="row">
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Rechercher (nom ou SKU)</mat-label>
          <input matInput [(ngModel)]="search" />
        </mat-form-field>
        <app-location-filter [(location)]="location" />
        <mat-button-toggle-group
          [(ngModel)]="lowOnly"
          hideSingleSelectionIndicator
          aria-label="Niveau de stock"
        >
          <mat-button-toggle [value]="false">Tout le stock</mat-button-toggle>
          <mat-button-toggle [value]="true">Sous le seuil ({{ lowCount() }})</mat-button-toggle>
        </mat-button-toggle-group>
      </div>
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>SKU</th>
              <th>Produit</th>
              <th>Lieu</th>
              <th class="num">Quantité</th>
              <th class="num">Seuil</th>
              <th>Niveau</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (line of data(); track line.productId + '-' + line.locationId) {
              <tr>
                <td data-label="SKU" class="sku">{{ line.sku }}</td>
                <td data-label="Produit">{{ line.productName }}</td>
                <td data-label="Lieu">{{ line.locationName }}</td>
                <td data-label="Quantité" class="num">{{ line.quantity }}</td>
                <td data-label="Seuil" class="num">{{ line.reorderThreshold }}</td>
                <td data-label="Niveau">
                  @if (line.quantity === 0) {
                    <span class="badge out">Rupture</span>
                  } @else if (line.quantity < line.reorderThreshold) {
                    <span class="badge low">Stock bas</span>
                  }
                </td>
                <td class="actions">
                  @if (auth.isManager()) {
                    @if (line.quantity < line.reorderThreshold) {
                      <a
                        matButton
                        routerLink="/transferts"
                        [queryParams]="{ sku: line.sku, vers: line.locationId }"
                        >Réapprovisionner</a
                      >
                    }
                    <button matButton (click)="adjust(line)">Corriger</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager
        [data]="page()"
        [failed]="!!stock.error()"
        [(index)]="index"
        [empty]="lowOnly() ? 'Aucun produit sous son seuil.' : 'Aucun stock enregistré.'"
      />
    </section>
  `,
})
export class Stock {
  protected readonly auth = inject(Auth);
  private readonly dialog = inject(MatDialog);

  protected readonly location = signal<number | null>(null);
  protected readonly search = signal('');
  protected readonly lowOnly = signal(false);
  /** Back to the first page whenever a filter changes. */
  protected readonly index = linkedSignal<unknown, number>({
    source: () => [this.location(), this.lowOnly(), this.search()],
    computation: () => 0,
  });
  protected readonly stock = httpResource<Page<StockLine>>(() => ({
    url: this.lowOnly() ? '/api/stock/low' : '/api/stock',
    params: params({ page: this.index(), locationId: this.location(), search: this.search() }),
  }));
  private readonly low = httpResource<Page<StockLine>>(() => ({
    url: '/api/stock/low',
    params: params({ size: 1, locationId: this.location(), search: this.search() }),
  }));
  protected readonly lowCount = computed(() => (this.low.hasValue() ? this.low.value().totalElements : 0));

  protected page() {
    return this.stock.hasValue() ? this.stock.value() : undefined;
  }

  protected data() {
    return this.page()?.content ?? [];
  }

  protected adjust(line: StockLine): void {
    this.dialog
      .open(AdjustmentDialog, { data: line })
      .afterClosed()
      .subscribe((done) => {
        if (done) {
          this.stock.reload();
          this.low.reload();
        }
      });
  }
}
