import { MoneyPipe, toMajor, toMinor } from './money';

describe('money', () => {
  it('uses the number of decimals of each currency', () => {
    expect(toMinor(5000, 'JPY')).toBe(5000);
    expect(toMinor(19.99, 'EUR')).toBe(1999);
    expect(toMajor(1999, 'EUR')).toBe(19.99);
  });

  it('formats amounts in French', () => {
    const text = new MoneyPipe().transform(1999, 'EUR').replace(/\s/g, ' ');
    expect(text).toBe('19,99 €');
  });
});
