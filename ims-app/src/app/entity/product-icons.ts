/** Product icon catalog. SVG files live in public/icons/products/<key>.svg */
export interface ProductIconDef {
  key: string;
  label: string;
  /** Lower-case words used to guess an icon from a product name. */
  keywords: string[];
}

export const PRODUCT_ICONS: ProductIconDef[] = [
  { key: 'dishsoap', label: 'Washing-up liquid', keywords: ['vaisselle', 'dish soap', 'dishwashing', 'dishwasher'] },
  { key: 'laundry', label: 'Laundry', keywords: ['lessive', 'lenor', 'adouc', 'adoucissant', 'laundry', 'detergent', 'softener'] },
  { key: 'cleaner', label: 'Cleaner / Bleach', keywords: ['javel', 'bleach', 'cleaner', 'nettoyant', 'disinfectant', 'desinfectant', 'spray'] },
  { key: 'toiletpaper', label: 'Paper & tissues', keywords: ['papier toilette', 'toilet paper', 'toilet roll', 'essuie-tout', 'essuie tout', 'sopalin', 'tissue', 'mouchoir', 'napkin', 'serviette'] },
  { key: 'toothpaste', label: 'Dental care', keywords: ['toothpaste', 'dentifrice', 'toothbrush', 'brosse a dents', 'mouthwash', 'bain de bouche'] },
  { key: 'shampoo', label: 'Shampoo & body care', keywords: ['shampoo', 'shampoing', 'shampooing', 'gel douche', 'shower gel', 'deodorant', 'deo', 'lotion'] },
  { key: 'binbag', label: 'Bin bags', keywords: ['sac poubelle', 'sacs poubelle', 'bin bag', 'trash bag', 'garbage bag', 'poubelle'] },
  { key: 'sponge', label: 'Sponge', keywords: ['sponge', 'eponge'] },
  { key: 'soap', label: 'Cleaning', keywords: ['soap', 'savon', 'wash', 'liquid', 'bag'] },
  { key: 'battery', label: 'Batteries', keywords: ['battery', 'batteries', 'pile', 'piles'] },
  { key: 'bulb', label: 'Light bulb', keywords: ['bulb', 'ampoule', 'lamp', 'lampe'] },
  { key: 'candle', label: 'Candle', keywords: ['candle', 'bougie'] },
  { key: 'medicine', label: 'Medicine', keywords: ['medicine', 'medicament', 'paracetamol', 'doliprane', 'ibuprofen', 'vitamin', 'pansement', 'plaster', 'bandage'] },
  { key: 'diaper', label: 'Baby care', keywords: ['diaper', 'nappy', 'nappies', 'couche'] },
  { key: 'pet', label: 'Pet supplies', keywords: ['cat food', 'dog food', 'pet food', 'croquette', 'litiere'] },
  { key: 'stationery', label: 'Stationery', keywords: ['pen', 'pencil', 'notebook', 'cahier', 'stylo', 'crayon', 'colle', 'glue'] },
  { key: 'toy', label: 'Toys', keywords: ['toy', 'jouet', 'puzzle'] },
  { key: 'wrap', label: 'Foil & wrap', keywords: ['foil', 'aluminium', 'film alimentaire', 'cling film', 'papier cuisson', 'parchment'] },
  { key: 'shorts', label: 'Shorts', keywords: ['short', 'bermuda'] },
  { key: 'tshirt', label: 'Tops', keywords: ['t-shirt', 'tshirt', 'tee shirt', 'shirt', 'chemise', 'pull', 'sweat', 'sweatshirt', 'polo', 'pyjama', 'jacket', 'veste'] },
  { key: 'trousers', label: 'Trousers', keywords: ['trouser', 'pantalon', 'jean', 'legging'] },
  { key: 'socks', label: 'Socks', keywords: ['sock', 'chaussette'] },
  { key: 'underwear', label: 'Underwear', keywords: ['underwear', 'slip', 'boxer', 'culotte', 'soutien-gorge', 'bra'] },
  { key: 'shoes', label: 'Shoes', keywords: ['shoe', 'chaussure', 'chausson', 'slipper', 'sneaker', 'sandal'] },
  { key: 'phoneholder', label: 'Phone / car holder', keywords: ['support tel', 'support telephone', 'phone holder', 'car holder', 'allume-cigare'] },
  { key: 'cable', label: 'Cable & charger', keywords: ['cable', 'charger', 'chargeur', 'adapter', 'adaptateur', 'usb'] },
  { key: 'headphones', label: 'Headphones', keywords: ['headphone', 'earphone', 'earbuds', 'casque audio', 'ecouteurs'] },
  { key: 'ornament', label: 'Decoration', keywords: ['suspension', 'boule de noel', 'christmas', 'noel', 'guirlande', 'garland', 'sapin', 'ornament', 'decoration'] },
  { key: 'juice', label: 'Juice', keywords: ['juice', 'jus', 'squash', 'sirop'] },
  { key: 'softdrink', label: 'Soft drink', keywords: ['soda', 'cola', 'coca', 'pepsi', 'limonade', 'lemonade', 'soft drink', 'drink', 'boisson'] },
  { key: 'tea', label: 'Tea', keywords: ['tea', 'the vert', 'the noir', 'infusion', 'tisane'] },
  { key: 'coffee', label: 'Coffee', keywords: ['coffee', 'cafe', 'espresso'] },
  { key: 'water', label: 'Water', keywords: ['water', 'eau'] },
  { key: 'wine', label: 'Wine', keywords: ['wine', 'vin'] },
  { key: 'beer', label: 'Beer', keywords: ['beer', 'biere', 'cidre'] },
  { key: 'icecream', label: 'Ice cream', keywords: ['ice cream', 'icecream', 'glace', 'sorbet'] },
  { key: 'pizza', label: 'Pizza', keywords: ['pizza', 'quiche'] },
  { key: 'jam', label: 'Jam & spreads', keywords: ['jam', 'confiture', 'nutella', 'pate a tartiner', 'peanut butter', 'spread'] },
  { key: 'honey', label: 'Honey', keywords: ['honey', 'miel'] },
  { key: 'milk', label: 'Milk', keywords: ['milk', 'lait', 'cream', 'creme', 'yogurt', 'yoghurt', 'yaourt', 'curd'] },
  { key: 'butter', label: 'Butter', keywords: ['butter', 'beurre', 'margarine'] },
  { key: 'cheese', label: 'Cheese', keywords: ['cheese', 'fromage', 'paneer', 'mozzarella', 'emmental'] },
  { key: 'egg', label: 'Eggs', keywords: ['egg', 'oeuf'] },
  { key: 'oil', label: 'Oil', keywords: ['oil', 'huile', 'ghee', 'vinegar', 'vinaigre'] },
  { key: 'bread', label: 'Bread', keywords: ['bread', 'pain', 'baguette', 'brioche', 'brioches', 'burger', 'bun', 'toast', 'cake', 'pastry'] },
  { key: 'chips', label: 'Crisps & snacks', keywords: ['chips', 'crisps', 'snack', 'popcorn', 'namkeen'] },
  { key: 'biscuit', label: 'Biscuits', keywords: ['biscuit', 'cookie', 'cracker', 'gateau', 'madeleine'] },
  { key: 'chocolate', label: 'Chocolate & sweets', keywords: ['chocolate', 'chocolat', 'candy', 'bonbon'] },
  { key: 'sauce', label: 'Sauces', keywords: ['sauce', 'ketchup', 'mayonnaise', 'mustard', 'moutarde', 'pesto'] },
  { key: 'flour', label: 'Flour & semolina', keywords: ['flour', 'farine', 'atta', 'semolina', 'semoule', 'rava', 'besan'] },
  { key: 'rice', label: 'Rice', keywords: ['rice', 'riz', 'basmati', 'poha', 'oats', 'cereal'] },
  { key: 'pasta', label: 'Pasta & noodles', keywords: ['pasta', 'pates', 'spaghetti', 'penne', 'fusilli', 'macaroni', 'coquillette', 'tagliatelle', 'noodle', 'nouille', 'vermicelli'] },
  { key: 'baking', label: 'Baking', keywords: ['levure', 'yeast', 'baking powder', 'baking soda', 'bicarbonate', 'vanilla', 'vanille'] },
  { key: 'spice', label: 'Spice', keywords: ['powder', 'poudre', 'moulu', 'moulue', 'spice', 'epice', 'pepper', 'poivre', 'turmeric', 'curcuma', 'chilli', 'chili', 'masala', 'cumin', 'curry', 'paprika', 'cinnamon', 'cannelle'] },
  { key: 'salt', label: 'Salt', keywords: ['salt', 'sel'] },
  { key: 'sugar', label: 'Sugar', keywords: ['sugar', 'sucre', 'jaggery'] },
  { key: 'sausage', label: 'Sausage', keywords: ['sausage', 'saucisse', 'saucisson', 'merguez'] },
  { key: 'ham', label: 'Ham & bacon', keywords: ['ham', 'jambon', 'bacon', 'lardon'] },
  { key: 'chicken', label: 'Chicken / Meat', keywords: ['chicken', 'poulet', 'meat', 'viande', 'mutton', 'beef', 'boeuf', 'steak', 'pork', 'porc', 'lamb', 'agneau', 'dinde', 'turkey'] },
  { key: 'fish', label: 'Fish', keywords: ['fish', 'poisson', 'prawn', 'shrimp', 'crevette', 'salmon', 'saumon', 'tuna', 'thon'] },
  { key: 'potato', label: 'Potato', keywords: ['potato', 'potatoes', 'pomme de terre', 'pommes de terre', 'patate'] },
  { key: 'beans', label: 'Green beans', keywords: ['green bean', 'haricot vert', 'haricots verts', 'haricot plat', 'haricot coco'] },
  { key: 'lentils', label: 'Lentils', keywords: ['dal', 'lentil', 'lentille', 'bean', 'haricot', 'chickpea', 'pois chiche', 'gram', 'pulse'] },
  { key: 'peas', label: 'Peas', keywords: ['pea', 'petits pois'] },
  { key: 'tomato', label: 'Tomato', keywords: ['tomato', 'tomatoes', 'tomate', 'ketchup', 'sauce'] },
  { key: 'carrot', label: 'Carrot', keywords: ['carrot', 'carotte', 'vegetable', 'legume'] },
  { key: 'onion', label: 'Onion', keywords: ['onion', 'oignon', 'shallot', 'echalote'] },
  { key: 'garlic', label: 'Garlic', keywords: ['garlic', 'ail'] },
  { key: 'ginger', label: 'Ginger', keywords: ['ginger', 'gingembre'] },
  { key: 'aubergine', label: 'Aubergine', keywords: ['aubergine', 'eggplant', 'brinjal'] },
  { key: 'capsicum', label: 'Capsicum', keywords: ['capsicum', 'bell pepper', 'poivron'] },
  { key: 'okra', label: 'Okra', keywords: ['okra', 'gombo', 'bhindi', 'ladyfinger'] },
  { key: 'cauliflower', label: 'Cauliflower', keywords: ['cauliflower', 'chou-fleur', 'chou fleur', 'gobi'] },
  { key: 'broccoli', label: 'Broccoli', keywords: ['broccoli', 'brocoli'] },
  { key: 'cabbage', label: 'Cabbage', keywords: ['cabbage', 'chou'] },
  { key: 'spinach', label: 'Leafy greens', keywords: ['spinach', 'epinard', 'palak', 'lettuce', 'salade', 'laitue'] },
  { key: 'cucumber', label: 'Cucumber / Courgette', keywords: ['cucumber', 'concombre', 'courgette', 'zucchini'] },
  { key: 'mushroom', label: 'Mushroom', keywords: ['mushroom', 'champignon'] },
  { key: 'herbs', label: 'Fresh herbs', keywords: ['herb', 'coriander', 'coriandre', 'dill', 'aneth', 'parsley', 'persil', 'mint', 'menthe', 'basil', 'basilic', 'ciboulette'] },
  { key: 'corn', label: 'Corn', keywords: ['corn', 'sweetcorn', 'mais'] },
  { key: 'pumpkin', label: 'Pumpkin', keywords: ['pumpkin', 'potiron', 'potimarron', 'courge', 'butternut'] },
  { key: 'beetroot', label: 'Beetroot / Radish', keywords: ['beetroot', 'betterave', 'radish', 'radis'] },
  { key: 'leek', label: 'Leek', keywords: ['leek', 'poireau'] },
  { key: 'coconut', label: 'Coconut', keywords: ['coconut', 'noix de coco', 'coco'] },
  { key: 'nuts', label: 'Nuts', keywords: ['nut', 'peanut', 'cacahuete', 'almond', 'amande', 'cashew', 'cajou', 'noix', 'pistachio', 'pistache', 'walnut'] },
  { key: 'pineapple', label: 'Pineapple', keywords: ['pineapple', 'ananas'] },
  { key: 'watermelon', label: 'Watermelon', keywords: ['watermelon', 'pasteque'] },
  { key: 'melon', label: 'Melon', keywords: ['melon'] },
  { key: 'apple', label: 'Apple', keywords: ['apple', 'pomme', 'fruit'] },
  { key: 'banana', label: 'Banana', keywords: ['banana', 'banane'] },
  { key: 'orange', label: 'Orange / Mandarin', keywords: ['orange', 'clementine', 'clemenvilla', 'mandarin', 'mandarine', 'tangerine'] },
  { key: 'lemon', label: 'Lemon / Lime', keywords: ['lemon', 'citron', 'lime'] },
  { key: 'pear', label: 'Pear', keywords: ['pear', 'poire'] },
  { key: 'grapes', label: 'Grapes', keywords: ['grape', 'raisin'] },
  { key: 'mango', label: 'Mango', keywords: ['mango', 'mangoes', 'mangue'] },
  { key: 'strawberry', label: 'Strawberry', keywords: ['strawberry', 'strawberries', 'fraise'] },
  { key: 'kiwi', label: 'Kiwi', keywords: ['kiwi'] },
  { key: 'peach', label: 'Peach / Apricot', keywords: ['peach', 'peaches', 'peche', 'apricot', 'abricot', 'nectarine'] },
  { key: 'cherry', label: 'Cherry', keywords: ['cherry', 'cherries', 'cerise'] },
  { key: 'avocado', label: 'Avocado', keywords: ['avocado', 'avocados', 'avocat'] },
  { key: 'fig', label: 'Fig & date', keywords: ['fig', 'figue', 'date', 'datte'] },
];

const KEYS = new Set(PRODUCT_ICONS.map((i) => i.key));

/** Whole words only ("tea" must not match "steak"), with an optional plural. */
const MATCHERS = PRODUCT_ICONS.map((i) => ({
  key: i.key,
  pattern: new RegExp(`(?<![a-z])(?:${i.keywords.join('|')})(?:s|es)?(?![a-z])`),
}));

/** Stored key if valid, else a guess from the name, else null (caller falls back to the category icon). */
export function resolveProductIcon(icon: string | null | undefined, name: string | null | undefined): string | null {
  if (icon && KEYS.has(icon)) return icon;
  const n = (name ?? '')
    .toLowerCase()
    .replace(/œ/g, 'oe')
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '');
  return MATCHERS.find((m) => m.pattern.test(n))?.key ?? null;
}
