import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { StockLine } from '../../core/models';
import { Notifier } from '../../core/notifier';

type AdjustmentType = 'ADJUSTMENT' | 'LOSS' | 'RETURN';

/** Signed variation sent to the API: a loss is typed as a positive number but leaves the stock. */
export function signedDelta(type: AdjustmentType, quantity: number): number {
  return type === 'LOSS' ? -quantity : quantity;
}

@Component({
  selector: 'app-adjustment-dialog',
  imports: [
    FormsModule,
    MatButtonModule,
    MatDialogModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
  ],
  template: `
    <h2 mat-dialog-title>Corriger le stock</h2>
    <mat-dialog-content>
      <p>{{ line.productName }}, {{ line.locationName }} : {{ line.quantity }} en stock</p>
      <mat-form-field class="full">
        <mat-label>Type</mat-label>
        <mat-select [(ngModel)]="type">
          <mat-option value="ADJUSTMENT">Écart d'inventaire</mat-option>
          <mat-option value="LOSS">Perte ou casse</mat-option>
          <mat-option value="RETURN">Retour client</mat-option>
        </mat-select>
      </mat-form-field>
      <mat-form-field class="full">
        <mat-label>{{ type() === 'ADJUSTMENT' ? 'Différence (+ ou -)' : 'Quantité' }}</mat-label>
        <input matInput type="number" step="1" [(ngModel)]="quantity" />
        <mat-hint>Nouveau stock : {{ result() }}</mat-hint>
      </mat-form-field>
      <mat-form-field class="full">
        <mat-label>Motif</mat-label>
        <input matInput maxlength="500" required [(ngModel)]="reason" />
      </mat-form-field>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button matButton mat-dialog-close>Fermer</button>
      <button matButton="filled" [disabled]="!valid() || busy()" (click)="save()">Enregistrer</button>
    </mat-dialog-actions>
  `,
  styles: `
    .full {
      width: 100%;
      margin-bottom: 8px;
    }
  `,
})
export class AdjustmentDialog {
  protected readonly line = inject<StockLine>(MAT_DIALOG_DATA);
  private readonly dialog = inject(MatDialogRef);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);

  protected readonly type = signal<AdjustmentType>('ADJUSTMENT');
  protected readonly quantity = signal<number | null>(null);
  protected readonly reason = signal('');
  protected readonly busy = signal(false);
  private readonly delta = computed(() => signedDelta(this.type(), this.quantity() ?? 0));
  protected readonly result = computed(() => this.line.quantity + this.delta());
  protected readonly valid = computed(() => {
    const quantity = this.quantity() ?? 0;
    return (
      Number.isInteger(quantity) &&
      (this.type() === 'ADJUSTMENT' ? quantity !== 0 : quantity > 0) &&
      this.result() >= 0 &&
      this.reason().trim() !== ''
    );
  });

  protected save(): void {
    this.busy.set(true);
    this.http
      .post('/api/adjustments', {
        locationId: this.line.locationId,
        productId: this.line.productId,
        type: this.type(),
        quantityDelta: this.delta(),
        reason: this.reason(),
      })
      .subscribe({
        next: () => {
          this.notifier.success('Stock corrigé');
          this.dialog.close(true);
        },
        error: (e) => {
          this.notifier.error(e);
          this.busy.set(false);
        },
      });
  }
}
