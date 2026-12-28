import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';

export interface QuantityDialogData {
  title: string;
  action: string;
  lines: { productId: number; name: string; max: number }[];
  withNote?: boolean;
}

export interface QuantityDialogResult {
  lines: { productId: number; quantity: number }[];
  note?: string;
}

/** Asks how much was really shipped or received, line by line. */
@Component({
  selector: 'app-quantity-dialog',
  imports: [FormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>{{ data.title }}</h2>
    <mat-dialog-content>
      @for (line of data.lines; track line.productId; let i = $index) {
        <mat-form-field class="full">
          <mat-label>{{ line.name }}</mat-label>
          <input
            matInput
            type="number"
            min="0"
            step="1"
            [max]="line.max"
            [ngModel]="quantities()[i]"
            (ngModelChange)="set(i, $event)"
          />
          <mat-hint>Maximum {{ line.max }}</mat-hint>
        </mat-form-field>
      }
      @if (data.withNote && hasGap()) {
        <mat-form-field class="full">
          <mat-label>Explication de l'écart</mat-label>
          <input matInput maxlength="500" [(ngModel)]="note" />
          <mat-hint>La différence sera enregistrée comme une perte</mat-hint>
        </mat-form-field>
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button matButton mat-dialog-close>Fermer</button>
      <button matButton="filled" [disabled]="!valid()" (click)="confirm()">{{ data.action }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .full {
      width: 100%;
      margin: 8px 0;
    }
  `,
})
export class QuantityDialog {
  protected readonly data = inject<QuantityDialogData>(MAT_DIALOG_DATA);
  private readonly dialog = inject<MatDialogRef<QuantityDialog, QuantityDialogResult>>(MatDialogRef);

  protected readonly quantities = signal(this.data.lines.map((l) => l.max));
  protected readonly note = signal('');
  protected readonly hasGap = computed(() => this.quantities().some((q, i) => q < this.data.lines[i].max));
  protected readonly valid = computed(() => {
    const quantities = this.quantities();
    const inRange = quantities.every((q, i) => Number.isInteger(q) && q >= 0 && q <= this.data.lines[i].max);
    // Everything may be lost on the way, but something must have been shipped or delivered.
    return inRange && (this.data.withNote || quantities.some((q) => q > 0));
  });

  protected set(index: number, value: number): void {
    this.quantities.update((all) => all.map((q, i) => (i === index ? value : q)));
  }

  protected confirm(): void {
    this.dialog.close({
      lines: this.data.lines.map((l, i) => ({ productId: l.productId, quantity: this.quantities()[i] })),
      note: this.note() || undefined,
    });
  }
}
