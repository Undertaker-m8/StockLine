import { DatePipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Observable } from 'rxjs';
import { Locations } from '../../core/locations';
import { Page, PurchaseOrder, Supplier } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { LabelPipe } from '../../shared/labels';
import { Line, LineEditor, validLines } from '../../shared/line-editor';
import { LocationFilter, params } from '../../shared/location-filter';
import { MoneyPipe } from '../../shared/money';
import { Pager } from '../../shared/pager';
import { QuantityDialog, QuantityDialogData, QuantityDialogResult } from '../../shared/quantity-dialog';

@Component({
  selector: 'app-purchasing',
  imports: [
    DatePipe,
    FormsModule,
    LabelPipe,
    LineEditor,
    LocationFilter,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    MoneyPipe,
    Pager,
  ],
  template: `
    <div class="page-head">
      <h1>Commandes fournisseurs</h1>
      @if (panel() === null) {
        <div class="row">
          <button matButton="outlined" (click)="panel.set('supplier')">Nouveau fournisseur</button>
          <button matButton="filled" (click)="panel.set('order')">Nouvelle commande</button>
        </div>
      }
    </div>
    @if (panel() === 'supplier') {
      <section class="panel">
        <h2>Nouveau fournisseur</h2>
        <form class="row" (ngSubmit)="addSupplier()">
          <mat-form-field subscriptSizing="dynamic">
            <mat-label>Nom</mat-label>
            <input matInput name="name" maxlength="200" [(ngModel)]="supplierName" />
          </mat-form-field>
          <mat-form-field subscriptSizing="dynamic">
            <mat-label>Contact</mat-label>
            <input matInput name="contact" maxlength="500" [(ngModel)]="supplierContact" />
          </mat-form-field>
          <button matButton="filled" [disabled]="!supplierName().trim()">Ajouter</button>
          <button matButton type="button" (click)="panel.set(null)">Fermer</button>
        </form>
      </section>
    }
    @if (panel() === 'order') {
      <section class="panel">
        <h2>Nouvelle commande</h2>
        <div class="row">
          <mat-form-field>
            <mat-label>Fournisseur</mat-label>
            <mat-select [(ngModel)]="supplier">
              @for (s of supplierOptions(); track s.id) {
                <mat-option [value]="s.id">{{ s.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field>
            <mat-label>Livrer à</mat-label>
            <mat-select [(ngModel)]="deliverTo">
              @for (l of locations.mine(); track l.id) {
                <mat-option [value]="l.id">{{ l.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
        </div>
        <app-line-editor mode="purchase" [(lines)]="lines" />
        <div class="row">
          <button matButton="filled" [disabled]="!ready()" (click)="create()">Créer la commande</button>
          <button matButton (click)="panel.set(null)">Fermer</button>
        </div>
      </section>
    }

    <section class="panel">
      <app-location-filter [(location)]="location" />
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>N°</th>
              <th>Fournisseur</th>
              <th>Livraison</th>
              <th>Articles reçus</th>
              <th>État</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (o of page()?.content; track o.id) {
              <tr>
                <td data-label="N°">
                  {{ o.id }}<br /><span class="muted">{{ o.orderedAt | date: 'dd/MM/yy' }}</span>
                </td>
                <td data-label="Fournisseur">{{ o.supplierName }}</td>
                <td data-label="Livraison">{{ locations.name(o.locationId) }}</td>
                <td data-label="Articles reçus">
                  @for (line of o.lines; track line.productId) {
                    <div>
                      {{ line.quantityReceived }} / {{ line.quantityOrdered }} {{ line.productName }}
                      <span class="muted">à {{ line.unitCostMinor | money: line.currency }}</span>
                    </div>
                  }
                </td>
                <td data-label="État">
                  <span class="badge">{{ o.status === 'RECEIVED' ? 'Reçue' : (o.status | label) }}</span>
                </td>
                <td class="actions">
                  @if (o.status === 'DRAFT') {
                    <button matButton (click)="run(o, 'send')">Envoyer</button>
                  }
                  @if (o.status === 'SENT' || o.status === 'PARTIALLY_RECEIVED') {
                    <button matButton (click)="receive(o)">Recevoir</button>
                  }
                  @if (o.status === 'DRAFT' || o.status === 'SENT') {
                    <button matButton (click)="run(o, 'cancel')">Annuler</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager [data]="page()" [failed]="!!orders.error()" [(index)]="index" empty="Aucune commande." />
    </section>
  `,
})
export class Purchasing {
  protected readonly locations = inject(Locations);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);
  private readonly dialog = inject(MatDialog);

  protected readonly panel = signal<'order' | 'supplier' | null>(null);
  protected readonly supplier = signal<number | null>(null);
  protected readonly deliverTo = linkedSignal(() => this.locations.mine()[0]?.id ?? null);
  protected readonly lines = signal<Line[]>([]);
  protected readonly supplierName = signal('');
  protected readonly supplierContact = signal('');
  protected readonly busy = signal(false);
  protected readonly ready = computed(
    () => this.supplier() !== null && this.deliverTo() !== null && validLines(this.lines()) && !this.busy(),
  );

  private readonly suppliers = httpResource<Page<Supplier>>(() => '/api/suppliers?size=100');
  protected readonly location = signal<number | null>(null);
  protected readonly index = linkedSignal<unknown, number>({ source: this.location, computation: () => 0 });
  protected readonly orders = httpResource<Page<PurchaseOrder>>(() => ({
    url: '/api/purchase-orders',
    params: params({ page: this.index(), locationId: this.location() }),
  }));

  protected supplierOptions() {
    return this.suppliers.hasValue() ? this.suppliers.value().content : [];
  }

  protected page() {
    return this.orders.hasValue() ? this.orders.value() : undefined;
  }

  protected create(): void {
    this.busy.set(true);
    const lines = this.lines().map((l) => ({
      productId: l.product.id,
      quantity: l.quantity,
      unitCostMinor: l.unitCostMinor,
    }));
    this.send(
      this.http.post('/api/purchase-orders', {
        supplierId: this.supplier(),
        locationId: this.deliverTo(),
        lines,
      }),
      'Commande créée',
      () => {
        this.lines.set([]);
        this.panel.set(null);
      },
    );
  }

  protected addSupplier(): void {
    this.http
      .post<Supplier>('/api/suppliers', {
        name: this.supplierName(),
        contact: this.supplierContact() || null,
      })
      .subscribe({
        next: (supplier) => {
          this.supplierName.set('');
          this.supplierContact.set('');
          this.suppliers.reload();
          this.supplier.set(supplier.id);
          this.panel.set('order');
          this.notifier.success('Fournisseur ajouté');
        },
        error: (e) => this.notifier.error(e),
      });
  }

  protected run(order: PurchaseOrder, action: 'send' | 'cancel'): void {
    this.send(this.http.post(`/api/purchase-orders/${order.id}/${action}`, null), 'Commande mise à jour');
  }

  protected receive(order: PurchaseOrder): void {
    const data: QuantityDialogData = {
      title: `Recevoir la commande n° ${order.id}`,
      action: 'Recevoir',
      lines: order.lines
        .map((l) => ({
          productId: l.productId,
          name: l.productName,
          max: l.quantityOrdered - l.quantityReceived,
        }))
        .filter((l) => l.max > 0),
    };
    this.dialog
      .open<QuantityDialog, QuantityDialogData, QuantityDialogResult>(QuantityDialog, { data })
      .afterClosed()
      .subscribe((result) => {
        if (result) {
          const lines = result.lines.filter((l) => l.quantity > 0);
          this.send(
            this.http.post(`/api/purchase-orders/${order.id}/receive`, { lines }),
            'Réception enregistrée',
          );
        }
      });
  }

  private send(request: Observable<unknown>, message: string, done?: () => void): void {
    request.subscribe({
      next: () => {
        this.busy.set(false);
        done?.();
        this.notifier.success(message);
        this.orders.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.notifier.error(e);
        this.orders.reload();
      },
    });
  }
}
