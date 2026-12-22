/** Icon catalog. SVG files live in public/icons/categories/<key>.svg */
export interface CategoryIconDef {
  key: string;
  label: string;
  /** Lower-case words used to guess an icon from a category name. */
  keywords: string[];
}

export const CATEGORY_ICONS: CategoryIconDef[] = [
  { key: 'grains', label: 'Grains & Pulses', keywords: ['grain', 'pulse', 'rice', 'dal', 'flour', 'cereal', 'wheat', 'lentil', 'atta'] },
  { key: 'oils', label: 'Oils', keywords: ['oil', 'ghee', 'liquid', 'vinegar'] },
  { key: 'spices', label: 'Spices', keywords: ['spice', 'masala', 'herb', 'seasoning', 'salt'] },
  { key: 'dairy', label: 'Dairy', keywords: ['dairy', 'milk', 'cheese', 'butter', 'yogurt', 'yoghurt', 'egg'] },
  { key: 'beverages', label: 'Beverages', keywords: ['beverage', 'drink', 'juice', 'tea', 'coffee', 'soda', 'water'] },
  { key: 'fruits', label: 'Fruits', keywords: ['fruit', 'apple', 'banana', 'berry'] },
  { key: 'vegetables', label: 'Vegetables', keywords: ['vegetable', 'veggie', 'produce', 'greens'] },
  { key: 'bakery', label: 'Bakery', keywords: ['bakery', 'bread', 'baking', 'cake', 'pastry', 'bun'] },
  { key: 'meat', label: 'Meat & Fish', keywords: ['meat', 'fish', 'chicken', 'seafood', 'poultry', 'mutton'] },
  { key: 'snacks', label: 'Snacks', keywords: ['snack', 'biscuit', 'cookie', 'chip', 'chocolate', 'sweet', 'candy'] },
  { key: 'frozen', label: 'Frozen', keywords: ['frozen', 'ice', 'freezer'] },
  { key: 'household', label: 'Household', keywords: ['household', 'cleaning', 'clean', 'soap', 'detergent', 'home'] },
  { key: 'clothing', label: 'Clothing', keywords: ['cloth', 'apparel', 'garment'] },
  { key: 'electronics', label: 'Electronics', keywords: ['electronic', 'electrical', 'car accessor'] },
  { key: 'decoration', label: 'Decoration', keywords: ['decoration', 'christmas'] },
  { key: 'other', label: 'Other', keywords: [] },
];

const KEYS = new Set(CATEGORY_ICONS.map((i) => i.key));

/** Picks a stored icon if valid, else guesses from the category name, else "other". */
export function resolveIcon(icon: string | null | undefined, name: string | null | undefined): string {
  if (icon && KEYS.has(icon)) return icon;
  const n = (name ?? '').toLowerCase();
  const guess = CATEGORY_ICONS.find((i) => i.keywords.some((k) => n.includes(k)));
  return guess?.key ?? 'other';
}
