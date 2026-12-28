import { DatePipe } from '@angular/common';
import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { ActivatedRoute } from '@angular/router';
import { Auth } from '../../core/auth';
import { Locations } from '../../core/locations';
import { Page, Product, StockLine, Transfer, TransferLine, TransferStatus } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { LabelPipe } from '../../shared/labels';
import { Line, LineEditor, toRequestLines, validLines } from '../../shared/line-editor';
import { LocationFilter, params } from '../../shared/location-filter';
import { Pager } from '../../shared/pager';
import { findSources } from './sources';
import { QuantityDialog, QuantityDialogData, QuantityDialogResult } from '../../shared/quantity-dialog';

type Action = 'approve' | 'reject' | 'ship' | 'receive' | 'cancel';

const STATUSES: TransferStatus[] = ['REQUESTED', 'APPROVED', 'SHIPPED', 'RECEIVED', 'REJECTED', 'CANCELLED'];

@Component({
  selector: 'app-transfers',
  imports: [
    DatePipe,
    FormsModule,
    LabelPipe,
    LineEditor,
    LocationFilter,
    MatButtonModule,
    MatFormFieldModule,
    MatSelectModule,
    Pager,
  ],
  template: `
    <div class="page-head">
      <h1>Transferts</h1>
      @if (!creating()) {
        <button matButton="filled" (click)="creating.set(true)">Demander un transfert</button>
      }
    </div>
    @if (creating()) {
      <section class="panel">
        <h2>Nouvelle demande</h2>
        <div class="row">
          <mat-form-field>
            <mat-label>Depuis</mat-label>
            <mat-select [(ngModel)]="from">
              @for (l of locations.active(); track l.id) {
                <mat-option [value]="l.id" [disabled]="l.id === to()">{{ l.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
          <mat-form-field>
            <mat-label>Vers</mat-label>
            <mat-select [(ngModel)]="to">
              @for (l of locations.active(); track l.id) {
                <mat-option [value]="l.id" [disabled]="l.id === from()">{{ l.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
        </div>
        <app-line-editor [(lines)]="lines" />
        @if (lines().length > 0 && to() !== null) {
          <h2 class="sources">Où trouver ces articles</h2>
          @if (sources().length > 0) {
            <div class="table-box">
              <table class="stack">
                <thead>
                  <tr>
                    <th>Lieu</th>
                    <th>Disponible</th>
                    <th>Couverture</th>
                    <th></th>
                  </tr>
                </thead>
                <tbody>
                  @for (s of sources(); track s.id) {
                    <tr>
                      <td data-label="Lieu" class="nowrap">{{ s.name }}</td>
                      <td data-label="Disponible">{{ s.stock }}</td>
                      <td data-label="Couverture">
                        <span class="badge" [class.low]="!s.complete">{{
                          s.complete ? 'Complète' : 'Partielle'
                        }}</span>
                      </td>
                      <td class="actions">
                        @if (from() === s.id) {
                          <span class="muted">Origine choisie</span>
                        } @else {
                          <button matButton (click)="from.set(s.id)">Demander à ce lieu</button>
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          } @else if (availability.hasValue()) {
            <p class="muted">Aucun autre lieu n'a ces articles : passez une commande fournisseur.</p>
          }
        }
        <div class="row">
          <button matButton="filled" [disabled]="!ready() || busy()" (click)="create()">
            Envoyer la demande
          </button>
          <button matButton (click)="creating.set(false)">Fermer</button>
        </div>
      </section>
    }

    <section class="panel">
      <div class="row">
        <app-location-filter [(location)]="location" />
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>État</mat-label>
          <mat-select [(ngModel)]="status">
            <mat-option [value]="null">Tous</mat-option>
            @for (s of statuses; track s) {
              <mat-option [value]="s">{{ s | label }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
      </div>
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>N°</th>
              <th>Depuis</th>
              <th>Vers</th>
              <th>Articles</th>
              <th>État</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (t of page()?.content; track t.id) {
              <tr>
                <td data-label="N°">
                  {{ t.id }}<br /><span class="muted">{{ t.createdAt | date: 'dd/MM/yy' }}</span>
                </td>
                <td data-label="Depuis">{{ locations.name(t.fromLocationId) }}</td>
                <td data-label="Vers">{{ locations.name(t.toLocationId) }}</td>
                <td data-label="Articles">
                  @for (line of t.lines; track line.productId) {
                    <div>
                      {{ quantity(t, line) }} {{ line.productName }}
                      @if (t.status === 'RECEIVED' && line.quantityReceived < line.quantityShipped) {
                        <span class="badge low">
                          Manquant : {{ line.quantityShipped - line.quantityReceived }}
                        </span>
                      }
                    </div>
                  }
                </td>
                <td data-label="État">
                  <span class="badge">{{ t.status | label }}</span>
                </td>
                <td class="actions">
                  @let origin = auth.canAccess(t.fromLocationId);
                  @let destination = auth.canAccess(t.toLocationId);
                  @if (t.status === 'REQUESTED' && origin) {
                    <button matButton (click)="run(t, 'approve')">Approuver</button>
                    <button matButton (click)="run(t, 'reject')">Rejeter</button>
                  }
                  @if (t.status === 'APPROVED' && origin) {
                    <button matButton (click)="ship(t)">Expédier</button>
                  }
                  @if (t.status === 'SHIPPED' && destination) {
                    <button matButton (click)="receive(t)">Recevoir</button>
                  }
                  @if (t.status === 'REQUESTED' || t.status === 'APPROVED') {
                    <button matButton (click)="run(t, 'cancel')">Annuler</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager [data]="page()" [failed]="!!transfers.error()" [(index)]="index" empty="Aucun transfert." />
    </section>
  `,
  styles: `
    .sources {
      margin-top: 20px;
    }
  `,
})
export class Transfers {
  protected readonly auth = inject(Auth);
  protected readonly locations = inject(Locations);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);
  private readonly dialog = inject(MatDialog);

  protected readonly statuses = STATUSES;
  protected readonly creating = signal(false);
  protected readonly from = signal<number | null>(null);
  /** A manager usually asks for their own location. */
  protected readonly to = signal<number | null>(this.auth.user()?.locationId ?? null);
  protected readonly lines = signal<Line[]>([]);
  protected readonly busy = signal(false);
  protected readonly ready = computed(() => {
    const from = this.from();
    const to = this.to();
    return (
      from !== null &&
      to !== null &&
      (this.auth.canAccess(from) || this.auth.canAccess(to)) &&
      validLines(this.lines())
    );
  });

  /** Reloaded only when the products change, not at each quantity typed. */
  private readonly productIds = computed(() => this.lines().map((l) => l.product.id), {
    equal: (a, b) => a.join() === b.join(),
  });
  protected readonly availability = httpResource<StockLine[]>(() =>
    this.productIds().length > 0
      ? { url: '/api/stock/availability', params: { productId: this.productIds() } }
      : undefined,
  );
  protected readonly sources = computed(() =>
    findSources(this.availability.hasValue() ? this.availability.value() : [], this.lines(), this.to()),
  );

  protected readonly location = signal<number | null>(null);
  protected readonly status = signal<TransferStatus | null>(null);
  protected readonly index = linkedSignal<unknown, number>({
    source: () => [this.location(), this.status()],
    computation: () => 0,
  });
  protected readonly transfers = httpResource<Page<Transfer>>(() => ({
    url: '/api/transfers',
    params: params({ page: this.index(), locationId: this.location(), status: this.status() }),
  }));

  constructor() {
    // Opened from a product that is running low: the request is already filled in.
    const query = inject(ActivatedRoute).snapshot.queryParamMap;
    const sku = query.get('sku');
    if (sku) {
      this.creating.set(true);
      this.to.set(Number(query.get('vers')));
      this.http
        .get<Page<Product>>('/api/products', { params: { search: sku, active: true } })
        .subscribe((found) => {
          const product = found.content.find((p) => p.sku === sku);
          if (product) {
            this.lines.set([{ product, quantity: Math.max(product.reorderThreshold, 1), unitCostMinor: 0 }]);
          }
        });
    }
  }

  protected page() {
    return this.transfers.hasValue() ? this.transfers.value() : undefined;
  }

  /** Most recent known quantity for the current step. */
  protected quantity(transfer: Transfer, line: TransferLine): number {
    switch (transfer.status) {
      case 'SHIPPED':
        return line.quantityShipped;
      case 'RECEIVED':
        return line.quantityReceived;
      default:
        return line.quantityRequested;
    }
  }

  protected create(): void {
    this.busy.set(true);
    this.http
      .post<Transfer>('/api/transfers', {
        fromLocationId: this.from(),
        toLocationId: this.to(),
        lines: toRequestLines(this.lines()),
      })
      .subscribe({
        next: () => {
          this.lines.set([]);
          this.creating.set(false);
          this.busy.set(false);
          this.notifier.success('Transfert demandé');
          this.transfers.reload();
        },
        error: (e) => {
          this.busy.set(false);
          this.notifier.error(e);
        },
      });
  }

  protected ship(transfer: Transfer): void {
    this.ask(transfer, 'ship', {
      title: `Expédier le transfert n° ${transfer.id}`,
      action: 'Expédier',
      lines: transfer.lines.map((l) => ({
        productId: l.productId,
        name: l.productName,
        max: l.quantityRequested,
      })),
    });
  }

  protected receive(transfer: Transfer): void {
    this.ask(transfer, 'receive', {
      title: `Recevoir le transfert n° ${transfer.id}`,
      action: 'Recevoir',
      withNote: true,
      lines: transfer.lines.map((l) => ({
        productId: l.productId,
        name: l.productName,
        max: l.quantityShipped,
      })),
    });
  }

  private ask(transfer: Transfer, action: Action, data: QuantityDialogData): void {
    this.dialog
      .open<QuantityDialog, QuantityDialogData, QuantityDialogResult>(QuantityDialog, { data })
      .afterClosed()
      .subscribe((result) => result && this.run(transfer, action, result));
  }

  protected run(transfer: Transfer, action: Action, body: QuantityDialogResult | null = null): void {
    this.http.patch(`/api/transfers/${transfer.id}/${action}`, body).subscribe({
      next: () => {
        this.notifier.success('Transfert mis à jour');
        this.transfers.reload();
      },
      error: (e) => {
        this.notifier.error(e);
        this.transfers.reload();
      },
    });
  }
}
