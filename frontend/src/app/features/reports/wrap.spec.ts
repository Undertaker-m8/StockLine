import { wrap } from './wrap';

describe('wrap', () => {
  it('cuts between words', () => {
    expect(wrap('Vis à bois 5 x 60 mm, boîte de 200', 16)).toEqual([
      'Vis à bois 5 x',
      '60 mm, boîte de',
      '200',
    ]);
  });

  it('keeps a long word whole', () => {
    expect(wrap('Roulement-extra-long 6205', 10)).toEqual(['Roulement-extra-long', '6205']);
  });
});
