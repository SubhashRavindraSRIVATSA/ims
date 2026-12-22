/** Product icon catalog. SVG files live in public/icons/products/<key>.svg */
export interface ProductIconDef {
  key: string;
  label: string;
  /** Lower-case words used to guess an icon from a product name. */
  keywords: string[];
}

export const PRODUCT_ICONS: ProductIconDef[] = [
  { key: 'rice', label: 'Rice', keywords: ['rice', 'riz ', 'basmati', 'poha', 'oats', 'cereal'] },
  { key: 'lentils', label: 'Lentils', keywords: ['dal', 'lentil', 'bean', 'chickpea', 'gram', 'pulse', 'peas'] },
  { key: 'oil', label: 'Oil', keywords: ['oil', 'ghee', 'vinegar'] },
  { key: 'spice', label: 'Spice', keywords: ['powder', 'spice', 'pepper', 'turmeric', 'chilli', 'chili', 'masala', 'cumin', 'salt', 'sugar', 'flour', 'atta'] },
  { key: 'milk', label: 'Milk', keywords: ['milk', 'cream', 'yogurt', 'yoghurt', 'curd'] },
  { key: 'butter', label: 'Butter', keywords: ['butter', 'margarine'] },
  { key: 'cheese', label: 'Cheese', keywords: ['cheese', 'paneer'] },
  { key: 'egg', label: 'Eggs', keywords: ['egg'] },
  { key: 'tea', label: 'Tea', keywords: ['tea'] },
  { key: 'coffee', label: 'Coffee', keywords: ['coffee', 'espresso'] },
  { key: 'juice', label: 'Juice', keywords: ['juice', 'soda', 'cola', 'drink', 'squash'] },
  { key: 'water', label: 'Water', keywords: ['water'] },
  { key: 'bread', label: 'Bread', keywords: ['bread', 'burger', 'bun', 'toast', 'cake', 'pastry'] },
  { key: 'apple', label: 'Apple', keywords: ['apple', 'fruit', 'pear', 'mango', 'grape', 'orange'] },
  { key: 'banana', label: 'Banana', keywords: ['banana'] },
  { key: 'tomato', label: 'Tomato', keywords: ['tomato', 'tomate', 'ketchup', 'sauce'] },
  { key: 'carrot', label: 'Carrot', keywords: ['carrot', 'vegetable', 'potato', 'onion', 'spinach', 'cabbage'] },
  { key: 'chicken', label: 'Chicken / Meat', keywords: ['chicken', 'meat', 'mutton', 'beef', 'pork', 'lamb'] },
  { key: 'fish', label: 'Fish', keywords: ['fish', 'prawn', 'shrimp', 'salmon', 'tuna'] },
  { key: 'biscuit', label: 'Biscuits', keywords: ['biscuit', 'cookie', 'cracker', 'chocolate', 'snack', 'chips'] },
  { key: 'soap', label: 'Cleaning', keywords: ['soap', 'vaisselle', 'wash', 'detergent', 'cleaner', 'shampoo', 'liquid', 'bag', 'tissue'] },
];

const KEYS = new Set(PRODUCT_ICONS.map((i) => i.key));

/** Stored key if valid, else a guess from the name, else null (caller falls back to the category icon). */
export function resolveProductIcon(icon: string | null | undefined, name: string | null | undefined): string | null {
  if (icon && KEYS.has(icon)) return icon;
  const n = (name ?? '').toLowerCase();
  return PRODUCT_ICONS.find((i) => i.keywords.some((k) => n.includes(k)))?.key ?? null;
}
