import { monthOf, weekStart } from './periods';

describe('report periods', () => {
  it('finds the Monday of the last finished week', () => {
    expect(weekStart(new Date(2026, 10, 16), 0)).toBe('2026-11-09');
    expect(weekStart(new Date(2026, 10, 22), 0)).toBe('2026-11-09');
    expect(weekStart(new Date(2026, 0, 1), -1)).toBe('2025-12-15');
  });

  it('finds the last finished month, even on the 31st', () => {
    expect(monthOf(new Date(2026, 2, 31), 0)).toBe('2026-02');
    expect(monthOf(new Date(2026, 0, 15), -1)).toBe('2025-11');
  });
});
