import { Component, inject, model } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatSelectModule } from '@angular/material/select';
import { Auth } from '../core/auth';
import { Locations } from '../core/locations';

/** Location filter; hidden for the other roles, who only ever see their own location. */
@Component({
  selector: 'app-location-filter',
  imports: [FormsModule, MatFormFieldModule, MatSelectModule],
  template: `
    @if (auth.isAdmin()) {
      <mat-form-field subscriptSizing="dynamic">
        <mat-label>Lieu</mat-label>
        <mat-select [(ngModel)]="location">
          <mat-option [value]="null">Tous les lieux</mat-option>
          @for (l of locations.all(); track l.id) {
            <mat-option [value]="l.id">{{ l.name }}</mat-option>
          }
        </mat-select>
      </mat-form-field>
    }
  `,
})
export class LocationFilter {
  protected readonly auth = inject(Auth);
  protected readonly locations = inject(Locations);
  readonly location = model<number | null>(null);
}

/** Query parameters without the empty ones. */
export function params(values: Record<string, string | number | boolean | null | undefined>) {
  return Object.fromEntries(
    Object.entries(values).filter((entry): entry is [string, string | number | boolean] => {
      const value = entry[1];
      return value !== null && value !== undefined && value !== '';
    }),
  );
}
