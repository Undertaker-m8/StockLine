import { HttpClient, httpResource } from '@angular/common/http';
import { Component, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Auth } from '../../core/auth';
import { Page, Product } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { params } from '../../shared/location-filter';
import { MoneyPipe } from '../../shared/money';
import { Pager } from '../../shared/pager';
import { ProductDialog } from './product-dialog';

@Component({
  selector: 'app-products',
  imports: [FormsModule, MatButtonModule, MatFormFieldModule, MatInputModule, MoneyPipe, Pager],
  template: `
    <div class="page-head">
      <h1>Produits</h1>
      @if (auth.isAdmin()) {
        <button matButton="filled" (click)="edit(null)">Nouveau produit</button>
      }
    </div>
    <section class="panel">
      <div class="row">
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Rechercher (nom ou SKU)</mat-label>
          <input matInput [(ngModel)]="search" />
        </mat-form-field>
      </div>
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>SKU</th>
              <th>Nom</th>
              <th>Catégorie</th>
              <th class="num">Prix</th>
              <th class="num">Seuil</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (p of page()?.content; track p.id) {
              <tr>
                <td data-label="SKU">{{ p.sku }}</td>
                <td data-label="Nom">
                  {{ p.name }}
                  @if (!p.active) {
                    <span class="badge">Désactivé</span>
                  }
                </td>
                <td data-label="Catégorie">{{ p.category }}</td>
                <td data-label="Prix" class="num">{{ p.unitPriceMinor | money: p.currency }}</td>
                <td data-label="Seuil" class="num">{{ p.reorderThreshold }}</td>
                <td class="actions">
                  @if (auth.isAdmin()) {
                    <button matButton (click)="edit(p)">Modifier</button>
                    <button matButton (click)="toggle(p)">{{ p.active ? 'Désactiver' : 'Réactiver' }}</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager [data]="page()" [failed]="!!products.error()" [(index)]="index" empty="Aucun produit." />
    </section>
  `,
})
export class Products {
  protected readonly auth = inject(Auth);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);
  private readonly dialog = inject(MatDialog);

  protected readonly search = signal('');
  protected readonly index = linkedSignal<unknown, number>({ source: this.search, computation: () => 0 });
  protected readonly products = httpResource<Page<Product>>(() => ({
    url: '/api/products',
    params: params({ page: this.index(), search: this.search() }),
  }));

  protected page() {
    return this.products.hasValue() ? this.products.value() : undefined;
  }

  protected edit(product: Product | null): void {
    this.dialog
      .open(ProductDialog, { data: product })
      .afterClosed()
      .subscribe((done) => done && this.products.reload());
  }

  protected toggle(product: Product): void {
    this.http.patch(`/api/products/${product.id}`, { active: !product.active }).subscribe({
      next: () => this.products.reload(),
      error: (e) => this.notifier.error(e),
    });
  }
}
