import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { Product } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { toMajor, toMinor } from '../../shared/money';

@Component({
  selector: 'app-product-dialog',
  imports: [MatButtonModule, MatDialogModule, MatFormFieldModule, MatInputModule, ReactiveFormsModule],
  template: `
    <h2 mat-dialog-title>{{ product ? 'Modifier ' + product.sku : 'Nouveau produit' }}</h2>
    <form [formGroup]="form" (ngSubmit)="save()">
      <mat-dialog-content>
        @if (!product) {
          <mat-form-field>
            <mat-label>SKU</mat-label>
            <input matInput formControlName="sku" />
          </mat-form-field>
        }
        <mat-form-field>
          <mat-label>Nom</mat-label>
          <input matInput formControlName="name" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Catégorie</mat-label>
          <input matInput formControlName="category" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Prix de vente (€)</mat-label>
          <input matInput type="number" min="0" step="any" formControlName="price" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Seuil d'alerte</mat-label>
          <input matInput type="number" min="0" step="1" formControlName="reorderThreshold" />
        </mat-form-field>
      </mat-dialog-content>
      <mat-dialog-actions align="end">
        <button matButton type="button" mat-dialog-close>Fermer</button>
        <button matButton="filled" [disabled]="form.invalid || busy()">Enregistrer</button>
      </mat-dialog-actions>
    </form>
  `,
  styles: `
    mat-form-field {
      width: 100%;
    }
  `,
})
export class ProductDialog {
  protected readonly product = inject<Product | null>(MAT_DIALOG_DATA);
  private readonly dialog = inject(MatDialogRef);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);
  protected readonly busy = signal(false);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    sku: [this.product?.sku ?? '', [Validators.required, Validators.maxLength(100)]],
    name: [this.product?.name ?? '', [Validators.required, Validators.maxLength(200)]],
    category: [this.product?.category ?? '', Validators.maxLength(100)],
    price: [
      this.product ? toMajor(this.product.unitPriceMinor, this.product.currency) : 0,
      [Validators.required, Validators.min(0)],
    ],
    reorderThreshold: [
      this.product?.reorderThreshold ?? 0,
      [Validators.required, Validators.pattern(/^\d+$/)],
    ],
  });

  protected save(): void {
    const currency = this.product?.currency ?? 'EUR';
    const { sku, price, ...common } = this.form.getRawValue();
    const body = { ...common, unitPriceMinor: toMinor(price, currency) };
    this.busy.set(true);
    const request = this.product
      ? this.http.patch(`/api/products/${this.product.id}`, body)
      : this.http.post('/api/products', { ...body, sku, currency });
    request.subscribe({
      next: () => {
        this.notifier.success('Produit enregistré');
        this.dialog.close(true);
      },
      error: (e) => {
        this.notifier.error(e);
        this.busy.set(false);
      },
    });
  }
}
