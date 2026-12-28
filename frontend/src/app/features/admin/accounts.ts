import { HttpClient, httpResource } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { Auth } from '../../core/auth';
import { Locations } from '../../core/locations';
import { Account, Page, Role } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { LabelPipe } from '../../shared/labels';
import { Pager } from '../../shared/pager';

@Component({
  selector: 'app-accounts',
  imports: [
    FormsModule,
    LabelPipe,
    MatButtonModule,
    MatFormFieldModule,
    MatInputModule,
    MatSelectModule,
    Pager,
  ],
  template: `
    <div class="page-head"><h1>Comptes</h1></div>
    <section class="panel">
      <h2>Nouveau compte</h2>
      <form class="row" (ngSubmit)="create()">
        <mat-form-field>
          <mat-label>E-mail</mat-label>
          <input matInput type="email" name="email" autocomplete="off" [(ngModel)]="email" />
        </mat-form-field>
        <mat-form-field>
          <mat-label>Mot de passe</mat-label>
          <input
            matInput
            type="password"
            name="password"
            autocomplete="new-password"
            [(ngModel)]="password"
          />
          <mat-hint>8 caractères minimum</mat-hint>
        </mat-form-field>
        <mat-form-field>
          <mat-label>Rôle</mat-label>
          <mat-select name="role" [(ngModel)]="role">
            @for (r of roles; track r) {
              <mat-option [value]="r">{{ r | label }}</mat-option>
            }
          </mat-select>
        </mat-form-field>
        @if (role() !== 'ADMIN') {
          <mat-form-field>
            <mat-label>Lieu</mat-label>
            <mat-select name="location" [(ngModel)]="location">
              @for (l of locations.active(); track l.id) {
                <mat-option [value]="l.id">{{ l.name }}</mat-option>
              }
            </mat-select>
          </mat-form-field>
        }
        <button matButton="filled" [disabled]="!ready()">Créer</button>
      </form>
    </section>
    <section class="panel">
      <div class="table-box">
        <table class="stack">
          <thead>
            <tr>
              <th>E-mail</th>
              <th>Rôle</th>
              <th>Lieu</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            @for (u of page()?.content; track u.id) {
              <tr>
                <td data-label="E-mail">
                  {{ u.email }}
                  @if (!u.active) {
                    <span class="badge">Désactivé</span>
                  }
                </td>
                <td data-label="Rôle">{{ u.role | label }}</td>
                <td data-label="Lieu">{{ locations.name(u.locationId) }}</td>
                <td class="actions">
                  @if (u.id !== auth.user()?.id) {
                    <button matButton (click)="toggle(u)">{{ u.active ? 'Désactiver' : 'Réactiver' }}</button>
                  }
                </td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <app-pager [data]="page()" [failed]="!!accounts.error()" [(index)]="index" />
    </section>
  `,
})
export class Accounts {
  protected readonly auth = inject(Auth);
  protected readonly locations = inject(Locations);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);

  protected readonly roles: Role[] = ['ADMIN', 'MANAGER', 'SELLER'];
  protected readonly email = signal('');
  protected readonly password = signal('');
  protected readonly role = signal<Role>('SELLER');
  protected readonly location = signal<number | null>(null);
  protected readonly ready = computed(
    () =>
      this.email().includes('@') &&
      this.password().length >= 8 &&
      (this.role() === 'ADMIN' || this.location() !== null),
  );
  protected readonly index = signal(0);
  protected readonly accounts = httpResource<Page<Account>>(() => `/api/users?page=${this.index()}`);

  protected page() {
    return this.accounts.hasValue() ? this.accounts.value() : undefined;
  }

  protected create(): void {
    const role = this.role();
    const body = {
      email: this.email(),
      password: this.password(),
      role,
      locationId: role === 'ADMIN' ? null : this.location(),
    };
    this.http.post('/api/users', body).subscribe({
      next: () => {
        this.email.set('');
        this.password.set('');
        this.accounts.reload();
        this.notifier.success('Compte créé');
      },
      error: (e) => this.notifier.error(e),
    });
  }

  protected toggle(account: Account): void {
    this.http.patch(`/api/users/${account.id}`, { active: !account.active }).subscribe({
      next: () => this.accounts.reload(),
      error: (e) => this.notifier.error(e),
    });
  }
}
