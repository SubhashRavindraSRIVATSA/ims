import { resolveProductIcon } from './product-icons';

describe('resolveProductIcon', () => {
  const guess = (name: string) => resolveProductIcon(null, name);

  it('picks a specific icon for fruit and vegetables, in French or English', () => {
    const cases: Record<string, string> = {
      Banane: 'banana', 'Pomme Gala': 'apple', 'Pommes de terre': 'potato', Clemenvilla: 'orange', Avocat: 'avocado',
      'Tomate ronde grappe': 'tomato', Gombo: 'okra', 'Aubergine Graffiti': 'aubergine', 'Poivron Vert': 'capsicum',
      'Chou Pointu': 'cabbage', 'Chou-fleur': 'cauliflower', 'Haricot Coco Plat': 'beans',
      'Haricot Rouge Grain': 'lentils', 'Coriandre Bouquet': 'herbs', 'Aneth Bouquet': 'herbs', Eggplant: 'aubergine',
    };
    for (const [name, key] of Object.entries(cases)) expect(guess(name), name).toBe(key);
  });

  it('covers household, clothing and pantry goods', () => {
    const cases: Record<string, string> = {
      'Liquide vaisselle': 'dishsoap', 'Lenor adouc. 55lav.': 'laundry', 'Ladik javel épaisse': 'cleaner',
      'Short H Vert': 'shorts', '14b31 support tél. voiture': 'phoneholder', 'Père noël suspension 18cm': 'ornament',
      'Gros sel de l\'île': 'salt', 'Levure chimique': 'baking', 'Riz basmati': 'rice', '4 burgers briochés': 'bread',
      'Rice flour': 'flour', 'Ice cream': 'icecream', 'Peanut butter': 'jam', 'Coconut milk': 'milk', Penne: 'pasta',
    };
    for (const [name, key] of Object.entries(cases)) expect(guess(name), name).toBe(key);
  });

  it('does not mistake processed goods for produce or match inside words', () => {
    expect(guess('Apple juice')).toBe('juice');
    expect(guess('Coriander powder')).toBe('spice');
    expect(guess('Savon citron')).toBe('soap');
    expect(guess('Steak')).toBe('chicken');
    expect(guess('Teapot')).toBeNull();
  });
});
