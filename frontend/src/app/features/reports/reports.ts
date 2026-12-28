import { DatePipe } from '@angular/common';
import { HttpClient, HttpErrorResponse, httpResource } from '@angular/common/http';
import { Component, computed, inject, linkedSignal, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import {
  BarController,
  BarElement,
  CategoryScale,
  Chart,
  ChartData,
  ChartOptions,
  Legend,
  LinearScale,
  Tooltip,
} from 'chart.js';
import { BaseChartDirective, provideCharts } from 'ng2-charts';
import { Auth } from '../../core/auth';
import { Report } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { LocationFilter, params } from '../../shared/location-filter';
import { MoneyPipe } from '../../shared/money';
import { wrap } from './wrap';
import { periodParam, ReportKind } from './periods';

const styles = getComputedStyle(document.documentElement);
const CURRENT = styles.getPropertyValue('--chart-current').trim() || '#1f5f73';
const PREVIOUS = styles.getPropertyValue('--chart-previous').trim() || '#8db7c4';
const BAR = { borderRadius: 2, borderSkipped: 'start' as const, maxBarThickness: 22 };

Chart.defaults.font.family = "'IBM Plex Sans', sans-serif";
Chart.defaults.font.size = 13;
Chart.defaults.color = '#1e2628';

/** On a phone, a long name takes several lines instead of being cut by the chart. */
function axisLabel(name: string): string | string[] {
  return matchMedia('(max-width: 600px)').matches ? wrap(name, 22) : name;
}

function options(legend: boolean): ChartOptions<'bar'> {
  return {
    indexAxis: 'y',
    maintainAspectRatio: false,
    animation: false,
    interaction: { mode: 'index', axis: 'y', intersect: false },
    plugins: { legend: { display: legend, position: 'bottom', labels: { boxWidth: 12, boxHeight: 12 } } },
    scales: {
      x: {
        beginAtZero: true,
        ticks: { precision: 0 },
        grid: { color: '#e6eaeb' },
        border: { display: false },
      },
      y: { ticks: { autoSkip: false }, grid: { display: false } },
    },
  };
}

@Component({
  selector: 'app-reports',
  imports: [
    BaseChartDirective,
    DatePipe,
    FormsModule,
    LocationFilter,
    MatButtonModule,
    MatButtonToggleModule,
    MoneyPipe,
  ],
  providers: [
    provideCharts({
      registerables: [BarController, BarElement, CategoryScale, LinearScale, Legend, Tooltip],
    }),
  ],
  template: `
    <div class="page-head"><h1>Rapports</h1></div>
    <div class="row filters">
      <mat-button-toggle-group hideSingleSelectionIndicator [(ngModel)]="kind" aria-label="Type de rapport">
        <mat-button-toggle value="weekly">Semaine</mat-button-toggle>
        <mat-button-toggle value="monthly">Mois</mat-button-toggle>
      </mat-button-toggle-group>
      <app-location-filter [(location)]="location" />
      <button matButton (click)="offset.set(offset() - 1)">Précédent</button>
      <button matButton [disabled]="offset() === 0" (click)="offset.set(offset() + 1)">Suivant</button>
    </div>

    @if (report.hasValue()) {
      @let payload = report.value().payload;
      <p>
        Du {{ payload.periodStart | date: 'd MMMM' }} au {{ payload.periodEnd | date: 'd MMMM yyyy' }}
        <span class="muted">(généré le {{ report.value().generatedAt | date: 'dd/MM/yy HH:mm' }})</span>
      </p>

      <section class="panel">
        <h2>Produits phares</h2>
        @if (payload.topProducts.length === 0) {
          <p class="muted">Aucune vente sur la période.</p>
        } @else {
          <div class="chart" [style.height.px]="60 + 38 * payload.topProducts.length">
            <canvas
              baseChart
              type="bar"
              role="img"
              aria-label="Quantités vendues des produits phares, détaillées dans le tableau suivant"
              [data]="topChart()"
              [options]="single"
            ></canvas>
          </div>
          <div class="table-box">
            <table class="stack">
              <thead>
                <tr>
                  <th>Produit</th>
                  <th class="num">Vendus</th>
                  <th class="num">Chiffre d'affaires</th>
                </tr>
              </thead>
              <tbody>
                @for (p of payload.topProducts; track p.sku) {
                  <tr>
                    <td data-label="Produit">{{ p.name }}</td>
                    <td data-label="Vendus" class="num">{{ p.qty }}</td>
                    <td data-label="Chiffre d'affaires" class="num">
                      {{ p.revenueMinor | money: p.currency }}
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>

      @if (payload.previousTopEvolution.length > 0) {
        <section class="panel">
          <h2>
            Évolution des produits phares
            {{ kind() === 'weekly' ? 'de la semaine précédente' : 'du mois précédent' }}
          </h2>
          <div class="chart" [style.height.px]="90 + 56 * payload.previousTopEvolution.length">
            <canvas
              baseChart
              type="bar"
              role="img"
              aria-label="Ventes comparées à la période précédente, détaillées dans le tableau suivant"
              [data]="evolutionChart()"
              [options]="compared"
            ></canvas>
          </div>
          <div class="table-box">
            <table class="stack">
              <thead>
                <tr>
                  <th>Produit</th>
                  <th class="num">Avant</th>
                  <th class="num">Maintenant</th>
                  <th class="num">Évolution</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                @for (e of payload.previousTopEvolution; track e.sku) {
                  <tr>
                    <td data-label="Produit">{{ e.name }}</td>
                    <td data-label="Avant" class="num">{{ e.prevQty }}</td>
                    <td data-label="Maintenant" class="num">{{ e.currentQty }}</td>
                    <td data-label="Évolution" class="num">
                      {{ e.changePct > 0 ? '+' : '' }}{{ e.changePct }} %
                    </td>
                    <td>
                      @if (e.changePct < 0 && e.stockoutDays > 0) {
                        <span class="badge low">
                          Baisse probablement liée à une rupture de {{ e.stockoutDays }}
                          {{ e.stockoutDays > 1 ? 'jours' : 'jour' }}
                        </span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
          <h2 class="entrants">Nouveaux entrants dans le top 5</h2>
          @for (p of payload.newEntrants; track p.sku) {
            <p>
              {{ p.name }} <span class="muted">({{ p.qty }} vendus)</span>
            </p>
          } @empty {
            <p class="muted">Aucun nouveau produit.</p>
          }
        </section>
      }

      <section class="panel">
        <h2>Sous le seuil d'alerte</h2>
        @if (payload.lowStock.length === 0) {
          <p class="muted">Aucun produit sous son seuil au moment du rapport.</p>
        } @else {
          <div class="table-box">
            <table class="stack">
              <thead>
                <tr>
                  <th>Produit</th>
                  <th>Lieu</th>
                  <th class="num">Stock</th>
                  <th class="num">Seuil</th>
                </tr>
              </thead>
              <tbody>
                @for (s of payload.lowStock; track s.sku + s.location) {
                  <tr>
                    <td data-label="Produit">{{ s.name }}</td>
                    <td data-label="Lieu">{{ s.location }}</td>
                    <td data-label="Stock" class="num">{{ s.quantity }}</td>
                    <td data-label="Seuil" class="num">{{ s.threshold }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    } @else if (missing()) {
      <section class="panel">
        <p>Ce rapport n'a pas encore été généré.</p>
        @if (auth.isAdmin()) {
          <button matButton="filled" [disabled]="busy()" (click)="generate()">Générer</button>
        }
      </section>
    } @else if (report.error()) {
      <p class="error" role="alert">Impossible de charger le rapport.</p>
    } @else {
      <p class="muted">Chargement…</p>
    }
  `,
  styles: `
    .filters {
      margin-bottom: 16px;
    }
    .chart {
      position: relative;
      margin-bottom: 12px;
    }
    .entrants {
      margin-top: 20px;
    }
  `,
})
export class Reports {
  protected readonly auth = inject(Auth);
  private readonly http = inject(HttpClient);
  private readonly notifier = inject(Notifier);

  protected readonly single = options(false);
  protected readonly compared = options(true);
  protected readonly kind = signal<ReportKind>('weekly');
  protected readonly location = signal<number | null>(null);
  /** 0 is the last finished period, -1 the one before. */
  protected readonly offset = linkedSignal<unknown, number>({ source: this.kind, computation: () => 0 });
  protected readonly busy = signal(false);

  private readonly query = computed(() =>
    params({ ...periodParam(this.kind(), new Date(), this.offset()), locationId: this.location() }),
  );
  protected readonly report = httpResource<Report>(() => ({
    url: `/api/reports/${this.kind()}`,
    params: this.query(),
  }));
  protected readonly missing = computed(() => {
    const error = this.report.error();
    return error instanceof HttpErrorResponse && error.status === 404;
  });

  protected readonly topChart = computed<ChartData<'bar'>>(() => {
    const top = this.report.hasValue() ? this.report.value().payload.topProducts : [];
    return {
      labels: top.map((p) => axisLabel(p.name)),
      datasets: [{ ...BAR, label: 'Quantité vendue', data: top.map((p) => p.qty), backgroundColor: CURRENT }],
    };
  });
  protected readonly evolutionChart = computed<ChartData<'bar'>>(() => {
    const evolution = this.report.hasValue() ? this.report.value().payload.previousTopEvolution : [];
    return {
      labels: evolution.map((e) => axisLabel(e.name)),
      datasets: [
        {
          ...BAR,
          label: 'Période précédente',
          data: evolution.map((e) => e.prevQty),
          backgroundColor: PREVIOUS,
        },
        {
          ...BAR,
          label: 'Période du rapport',
          data: evolution.map((e) => e.currentQty),
          backgroundColor: CURRENT,
        },
      ],
    };
  });

  protected generate(): void {
    this.busy.set(true);
    this.http.post(`/api/reports/${this.kind()}/generate`, null, { params: this.query() }).subscribe({
      next: () => {
        this.busy.set(false);
        this.report.reload();
      },
      error: (e) => {
        this.busy.set(false);
        this.notifier.error(e);
      },
    });
  }
}
