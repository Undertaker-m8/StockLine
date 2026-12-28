import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { Product } from '../../core/models';
import { Notifier } from '../../core/notifier';
import { Line } from '../../shared/line-editor';
import { Sales } from './sales';

const SCREWS = {
  id: 7,
  sku: 'VIS-5060-200',
  name: 'Vis à bois 5 x 60 mm',
  unitPriceMinor: 1190,
  currency: 'EUR',
} as Product;
const NOTIFIER = { success: () => undefined, error: () => undefined };
const SESSION = {
  token: 'token',
  expiresAt: '2999-01-01T00:00:00Z',
  user: { id: 1, email: 'vendeur@test.io', role: 'SELLER', locationId: 2 },
};

describe('Sales', () => {
  let fixture: ComponentFixture<Sales>;
  let http: HttpTestingController;
  // Protected members are only used by the template.
  let page: { lines: { set(lines: Line[]): void }; save(): void };

  beforeEach(async () => {
    sessionStorage.setItem('stockline.session', JSON.stringify(SESSION));
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        provideRouter([]),
        { provide: Notifier, useValue: NOTIFIER },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    fixture = TestBed.createComponent(Sales);
    page = fixture.componentInstance as unknown as typeof page;
    fixture.detectChanges();
    http
      .expectOne('/api/locations?size=100')
      .flush({ content: [{ id: 2, name: 'Magasin', active: true }], totalElements: 1 });
    page.lines.set([{ product: SCREWS, quantity: 2, unitCostMinor: 0 }]);
  });

  afterEach(() => sessionStorage.clear());

  function send() {
    page.save();
    return http.expectOne((r) => r.method === 'POST' && r.url === '/api/sales');
  }

  it('keeps the same key after a failure and changes it once the sale is recorded', () => {
    const first = send();
    first.error(new ProgressEvent('error'));
    const retry = send();
    expect(retry.request.headers.get('Idempotency-Key')).toBe(first.request.headers.get('Idempotency-Key'));

    retry.flush({ id: 1 });
    page.lines.set([{ product: SCREWS, quantity: 1, unitCostMinor: 0 }]);
    expect(send().request.headers.get('Idempotency-Key')).not.toBe(
      first.request.headers.get('Idempotency-Key'),
    );
  });

  it('sends the product, the quantity and the location of the seller', () => {
    TestBed.tick();
    expect(send().request.body).toEqual({ locationId: 2, lines: [{ productId: 7, quantity: 2 }] });
  });
});
