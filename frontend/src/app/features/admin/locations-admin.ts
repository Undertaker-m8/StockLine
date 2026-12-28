import { HttpClient } from '@angular/common/http';
import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Locations } from '../../core/locations';
import { Location } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { LabelPipe } from '../../shared/labels';

@Component({
  selector: 'app-locations-admin',
  imports: [FormsModule, LabelPipe, MatButtonModule, MatFormFieldModule, MatInputModule, MatSelectModule],
  template: `
    <div class="page-head"><h1>Lieux</h1></div>
    <section class="panel">
      <h2>Nouveau lieu</h2>
      <form class="row" (ngSubmit)="create()">
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Code</mat-label>
          <input matInput name="code" maxlength="50" [(ngModel)]="code" />
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Nom</mat-label>
          <input matInput name="name" maxlength="150" [(ngModel)]="name" />
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Type</mat-label>
          <mat-select name="type" [(ngModel)]="type">
            <mat-option value="STORE">Magasin</mat-option>
            <mat-option value="WAREHOUSE">Entrepôt</mat-option>
          </mat-select>
        </mat-form-field>
        <mat-form-field subscriptSizing="dynamic">
          <mat-label>Adresse</mat-label>
          <input matInput name="address" maxlength="500" [(ngModel)]="address" />
        </mat-form-field>
        <button matButton="filled" [disabled]="!code().trim() || !name().trim()">Créer</button>
      </form>
    </section>
    <section class="panel table-box">
      <table class="stack">
        <thead>
          <tr>
            <th>Code</th>
            <th>Nom</th>
            <th>Type</th>
            <th>Adresse</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          @for (l of locations.all(); track l.id) {
            <tr>
              <td data-label="Code">{{ l.code }}</td>
              <td data-label="Nom">
                {{ l.name }}
                @if (!l.active) {
                  <span class="badge">Désactivé</span>
                }
              </td>
              <td data-label="Type">{{ l.type | label }}</td>
              <td data-label="Adresse">{{ l.address }}</td>
              <td class="actions">
                <button matButton (click)="toggle(l)">{{ l.active ? 'Désactiver' : 'Réactiver' }}</button>
              </td>
            </tr>
          }
        </tbody>
      </table>
    </section>
  `,
})
export class LocationsAdmin {
  protected readonly locations = inject(Locations);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);

  protected readonly code = signal('');
  protected readonly name = signal('');
  protected readonly type = signal<Location['type']>('STORE');
  protected readonly address = signal('');

  protected create(): void {
    const body = { code: this.code(), name: this.name(), type: this.type(), address: this.address() || null };
    this.http.post('/api/locations', body).subscribe({
      next: () => {
        this.code.set('');
        this.name.set('');
        this.address.set('');
        this.locations.reload();
        this.notifier.success('Lieu créé');
      },
      error: (e) => this.notifier.error(e),
    });
  }

  protected toggle(location: Location): void {
    this.http.patch(`/api/locations/${location.id}`, { active: !location.active }).subscribe({
      next: () => this.locations.reload(),
      error: (e) => this.notifier.error(e),
    });
  }
}
