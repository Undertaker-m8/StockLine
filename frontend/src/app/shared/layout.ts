import { BreakpointObserver } from '@angular/cdk/layout';
import { Component, computed, inject } from '@angular/core';
import { toSignal } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatSidenavModule } from '@angular/material/sidenav';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { Auth } from '../core/auth';
import { Locations } from '../core/locations';
import { Role } from '../core/models';
import { LabelPipe } from './labels';

interface MenuItem {
  path: string;
  label: string;
  roles: Role[];
}

/** Grouped by task: what is done every day, what is checked, what is set up once. */
const MENU: { title: string; items: MenuItem[] }[] = [
  {
    title: 'Opérations',
    items: [
      { path: 'ventes', label: 'Ventes', roles: ['ADMIN', 'MANAGER', 'SELLER'] },
      { path: 'transferts', label: 'Transferts', roles: ['ADMIN', 'MANAGER'] },
      { path: 'commandes', label: 'Commandes', roles: ['ADMIN', 'MANAGER'] },
    ],
  },
  {
    title: 'Suivi',
    items: [
      { path: 'stock', label: 'Stock', roles: ['ADMIN', 'MANAGER', 'SELLER'] },
      { path: 'mouvements', label: 'Mouvements', roles: ['ADMIN', 'MANAGER'] },
      { path: 'rapports', label: 'Rapports', roles: ['ADMIN', 'MANAGER'] },
    ],
  },
  {
    title: 'Référentiel',
    items: [
      { path: 'produits', label: 'Produits', roles: ['ADMIN', 'MANAGER', 'SELLER'] },
      { path: 'lieux', label: 'Lieux', roles: ['ADMIN'] },
      { path: 'comptes', label: 'Comptes', roles: ['ADMIN'] },
    ],
  },
];

@Component({
  selector: 'app-layout',
  imports: [LabelPipe, MatButtonModule, MatSidenavModule, RouterLink, RouterLinkActive, RouterOutlet],
  template: `
    @if (narrow()) {
      <header>
        <button matButton (click)="nav.toggle()">Menu</button>
        <span class="brand">StockLine</span>
      </header>
    }
    <mat-sidenav-container>
      <mat-sidenav #nav [mode]="narrow() ? 'over' : 'side'" [opened]="!narrow()">
        <div class="side">
          <span class="brand top">StockLine</span>
          <nav aria-label="Menu principal">
            @for (group of menu(); track group.title) {
              <span class="group">{{ group.title }}</span>
              @for (item of group.items; track item.path) {
                <a
                  [routerLink]="['/', item.path]"
                  routerLinkActive="current"
                  ariaCurrentWhenActive="page"
                  (click)="narrow() && nav.close()"
                  >{{ item.label }}</a
                >
              }
            }
          </nav>
          @if (auth.user(); as user) {
            <div class="user">
              <span>{{ user.email }}</span>
              <span class="muted">
                {{ user.role | label }}{{ user.locationId ? ', ' + locations.name(user.locationId) : '' }}
              </span>
              <button matButton (click)="auth.logout()">Se déconnecter</button>
            </div>
          }
        </div>
      </mat-sidenav>
      <mat-sidenav-content>
        <main><router-outlet /></main>
      </mat-sidenav-content>
    </mat-sidenav-container>
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      height: 100dvh;
    }
    header {
      display: flex;
      align-items: center;
      gap: 8px;
      padding: 6px 8px;
      background: var(--surface);
      border-bottom: 1px solid var(--line);
    }
    .brand {
      font-size: 17px;
      font-weight: 600;
    }
    .top {
      padding: 18px 20px 8px;
    }
    mat-sidenav-container {
      flex: 1;
      background: var(--ground);
    }
    mat-sidenav {
      width: 216px;
      border-right: 1px solid var(--line);
    }
    .side {
      display: flex;
      flex-direction: column;
      min-height: 100%;
    }
    nav {
      flex: 1;
      display: flex;
      flex-direction: column;
      padding: 0 8px;
    }
    .group {
      padding: 14px 12px 4px;
      font-size: 13px;
      color: var(--ink-soft);
    }
    nav,
    .brand,
    .user {
      color: var(--ink);
    }
    a {
      padding: 7px 12px;
      border-radius: 3px;
      color: inherit;
      text-decoration: none;
    }
    a:hover {
      background: var(--ground);
    }
    a.current {
      background: var(--accent-soft);
      font-weight: 600;
    }
    a:focus-visible {
      outline: 2px solid var(--accent);
    }
    .user {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      padding: 12px 20px;
      border-top: 1px solid var(--line);
      font-size: 13px;
      overflow-wrap: anywhere;
    }
    .user button {
      margin: 4px 0 0 -12px;
    }
    main {
      padding: 20px 28px 40px;
      max-width: 1320px;
    }
    @media (max-width: 800px) {
      main {
        padding: 16px 12px 32px;
      }
    }
  `,
})
export class Layout {
  protected readonly auth = inject(Auth);
  protected readonly locations = inject(Locations);
  private readonly breakpoint = toSignal(inject(BreakpointObserver).observe('(max-width: 800px)'));
  protected readonly narrow = computed(() => this.breakpoint()?.matches ?? false);
  protected readonly menu = computed(() =>
    MENU.map((group) => ({
      ...group,
      items: group.items.filter((i) => this.auth.hasRole(...i.roles)),
    })).filter((group) => group.items.length > 0),
  );
}
