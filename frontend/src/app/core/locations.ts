import { httpResource } from '@angular/common/http';
import { computed, inject, Service } from '@angular/core';
import { Auth } from './auth';
import { Location, Page } from './models';

/** All locations, loaded once per session and shared by every screen. */
@Service()
export class Locations {
  private readonly auth = inject(Auth);
  private readonly resource = httpResource<Page<Location>>(() =>
    this.auth.user() ? '/api/locations?size=100' : undefined,
  );

  readonly all = computed(() => (this.resource.hasValue() ? this.resource.value().content : []));
  readonly active = computed(() => this.all().filter((l) => l.active));

  /** Locations where the user may act. */
  readonly mine = computed(() => this.active().filter((l) => this.auth.canAccess(l.id)));

  name(id: number | null): string {
    return this.all().find((l) => l.id === id)?.name ?? '—';
  }

  reload(): void {
    this.resource.reload();
  }
}
