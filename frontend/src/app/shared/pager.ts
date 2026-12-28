import { Component, input, model } from '@angular/core';
import { MatPaginatorIntl, MatPaginatorModule } from '@angular/material/paginator';
import { Page } from '../core/models';

export function frenchPaginator(): MatPaginatorIntl {
  const intl = new MatPaginatorIntl();
  intl.nextPageLabel = 'Page suivante';
  intl.previousPageLabel = 'Page précédente';
  intl.getRangeLabel = (page, size, total) =>
    total === 0 ? '0 sur 0' : `${page * size + 1} – ${Math.min((page + 1) * size, total)} sur ${total}`;
  return intl;
}

/** State shared by every paginated list: loading, empty, error, and page change. */
@Component({
  selector: 'app-pager',
  imports: [MatPaginatorModule],
  template: `
    @if (failed()) {
      <p class="error" role="alert">Impossible de charger la liste.</p>
    } @else if (data(); as page) {
      @if (page.totalElements === 0) {
        <p class="muted">{{ empty() }}</p>
      } @else {
        <mat-paginator
          [length]="page.totalElements"
          [pageSize]="page.size"
          [pageIndex]="page.page"
          [hidePageSize]="true"
          (page)="index.set($event.pageIndex)"
        />
      }
    } @else {
      <p class="muted">Chargement…</p>
    }
  `,
})
export class Pager {
  readonly data = input<Page<unknown>>();
  readonly failed = input(false);
  readonly empty = input('Aucun résultat.');
  readonly index = model(0);
}
