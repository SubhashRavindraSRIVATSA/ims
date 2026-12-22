export interface Category {
  id: number;
  name: string;
  icon?: string | null;
  /** Set when this is a sub-category (one level only). */
  parent?: { id: number; name: string; icon?: string | null } | null;
}

/** "Dairy › Cheese" for sub-categories, plain name otherwise. */
export function categoryLabel(c: Pick<Category, 'name' | 'parent'>): string {
  return c.parent ? `${c.parent.name} › ${c.name}` : c.name;
}
