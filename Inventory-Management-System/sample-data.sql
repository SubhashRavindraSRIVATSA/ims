-- IMS schema + sample data (MySQL)
-- WARNING: drops and recreates the supermarkets/categories/products tables (all existing data in them is lost).
-- Run this BEFORE starting the backend; it matches the JPA entities exactly.
--   mysql -u root -P 3308 -p < sample-data.sql

CREATE DATABASE IF NOT EXISTS gms2;
USE gms2;

DROP TABLE IF EXISTS products;
DROP TABLE IF EXISTS categories;
DROP TABLE IF EXISTS supermarkets;

CREATE TABLE supermarkets (
  id   BIGINT       NOT NULL AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_supermarkets_name (name)
);

CREATE TABLE categories (
  id   BIGINT       NOT NULL AUTO_INCREMENT,
  name VARCHAR(100) NOT NULL,
  icon VARCHAR(50)  NULL,                -- UI icon key: grains, oils, spices, dairy, beverages, fruits, vegetables, bakery, meat, snacks, frozen, household, other
  parent_id BIGINT    NULL,                -- set for sub-categories (one level under a top-level category)
  PRIMARY KEY (id),
  UNIQUE KEY uk_categories_name (name),
  CONSTRAINT fk_categories_parent FOREIGN KEY (parent_id) REFERENCES categories (id)
);

CREATE TABLE products (
  id             BIGINT        NOT NULL AUTO_INCREMENT,
  name           VARCHAR(255)  NOT NULL,
  description    VARCHAR(255)  NULL,
  price          DECIMAL(12,3) NOT NULL,              -- price per one unit
  quantity       DECIMAL(12,3) NOT NULL,              -- stock in the chosen unit
  unit           VARCHAR(20)   NOT NULL DEFAULT 'UNITS',  -- GRAMS | KILOGRAMS | LITRES | MILLILITRES | UNITS
  icon           VARCHAR(50)   NULL,                  -- UI icon key (rice, lentils, oil, spice, milk, butter, cheese, egg, tea, coffee, juice, water, bread, apple, banana, tomato, carrot, chicken, fish, biscuit, soap); NULL = auto
  category_id    BIGINT        NOT NULL,
  supermarket_id BIGINT        NOT NULL,              -- where the product is stocked / bought
  updated_at     DATETIME(6)   NULL,
  PRIMARY KEY (id),
  CONSTRAINT fk_products_category    FOREIGN KEY (category_id)    REFERENCES categories (id),
  CONSTRAINT fk_products_supermarket FOREIGN KEY (supermarket_id) REFERENCES supermarkets (id),
  CONSTRAINT chk_products_unit CHECK (unit IN ('GRAMS','KILOGRAMS','LITRES','MILLILITRES','UNITS'))
);

-- Supermarkets in France (also auto-added by the backend at startup if any are missing)
INSERT INTO supermarkets (name) VALUES
  ('Action'), ('Aldi'), ('Auchan'), ('Biocoop'), ('Carrefour'), ('Casino'), ('Cora'), ('Franprix'),
  ('Grand Frais'), ('Intermarché'), ('Leclerc'), ('Lidl'), ('Match'), ('Monoprix'), ('Naturalia'),
  ('Netto'), ('Picard'), ('Super U');

INSERT INTO categories (name, icon) VALUES
  ('Grains & Pulses', 'grains'),
  ('Oils & Liquids', 'oils'),
  ('Spices', 'spices'),
  ('Dairy', 'dairy'),
  ('Beverages', 'beverages'),
  ('Household', 'household');

-- Sub-categories (shown as "Dairy › Cheese" in the app)
INSERT INTO categories (name, icon, parent_id) VALUES
  ('Cheese', 'dairy', (SELECT id FROM (SELECT id FROM categories WHERE name = 'Dairy') d)),
  ('Cooking Oils', 'oils', (SELECT id FROM (SELECT id FROM categories WHERE name = 'Oils & Liquids') o));

-- price is in EUR per ONE unit (e.g. per kg, per litre, per g, per piece)
-- category_id and supermarket_id are looked up by name
INSERT INTO products (name, description, price, quantity, unit, icon, category_id, supermarket_id, updated_at) VALUES
  ('Basmati Rice',      'Premium aged basmati',      3.20,   45.500, 'KILOGRAMS',  'rice',    (SELECT id FROM categories WHERE name = 'Grains & Pulses'), (SELECT id FROM supermarkets WHERE name = 'Lidl'),        NOW()),
  ('Toor Dal',          'Split pigeon peas',         4.10,    8.000, 'KILOGRAMS',  'lentils', (SELECT id FROM categories WHERE name = 'Grains & Pulses'), (SELECT id FROM supermarkets WHERE name = 'Grand Frais'), NOW()),
  ('Wheat Flour',       'Whole wheat atta',          1.10,    0.000, 'KILOGRAMS',  'spice',   (SELECT id FROM categories WHERE name = 'Grains & Pulses'), (SELECT id FROM supermarkets WHERE name = 'Intermarché'), NOW()),
  ('Sunflower Oil',     'Refined sunflower oil',     2.60,   30.000, 'LITRES',     'oil',     (SELECT id FROM categories WHERE name = 'Oils & Liquids'),  (SELECT id FROM supermarkets WHERE name = 'Leclerc'),     NOW()),
  ('Olive Oil',         'Extra virgin',              0.011, 2500.000,'MILLILITRES','oil',     (SELECT id FROM categories WHERE name = 'Oils & Liquids'),  (SELECT id FROM supermarkets WHERE name = 'Carrefour'),   NOW()),
  ('Turmeric Powder',   'Ground turmeric',           0.012, 1200.000,'GRAMS',      'spice',   (SELECT id FROM categories WHERE name = 'Spices'),          (SELECT id FROM supermarkets WHERE name = 'Biocoop'),     NOW()),
  ('Black Pepper',      'Whole peppercorns',         0.025,  350.000,'GRAMS',      'spice',   (SELECT id FROM categories WHERE name = 'Spices'),          (SELECT id FROM supermarkets WHERE name = 'Grand Frais'), NOW()),
  ('Red Chilli Powder', 'Hot variety',               0.015,    8.000,'GRAMS',      'spice',   (SELECT id FROM categories WHERE name = 'Spices'),          (SELECT id FROM supermarkets WHERE name = 'Auchan'),      NOW()),
  ('Full Cream Milk',   'Pasteurised, 1L packs',     1.15,   40.000, 'LITRES',     'milk',    (SELECT id FROM categories WHERE name = 'Dairy'),           (SELECT id FROM supermarkets WHERE name = 'Leclerc'),     NOW()),
  ('Butter',            'Salted butter, 500g block', 3.99,    6.000, 'UNITS',      'butter',  (SELECT id FROM categories WHERE name = 'Dairy'),           (SELECT id FROM supermarkets WHERE name = 'Intermarché'), NOW()),
  ('Paneer',            'Fresh cottage cheese',     11.50,    4.500, 'KILOGRAMS',  'cheese',  (SELECT id FROM categories WHERE name = 'Cheese'),           (SELECT id FROM supermarkets WHERE name = 'Grand Frais'), NOW()),
  ('Green Tea',         'Box of 100 tea bags',       4.49,   25.000, 'UNITS',      'tea',     (SELECT id FROM categories WHERE name = 'Beverages'),       (SELECT id FROM supermarkets WHERE name = 'Monoprix'),    NOW()),
  ('Orange Juice',      'No added sugar',            2.29,   18.500, 'LITRES',     'juice',   (SELECT id FROM categories WHERE name = 'Beverages'),       (SELECT id FROM supermarkets WHERE name = 'Lidl'),        NOW()),
  ('Dish Wash Liquid',  'Lemon fragrance',           0.004,  900.000,'MILLILITRES','soap',    (SELECT id FROM categories WHERE name = 'Household'),       (SELECT id FROM supermarkets WHERE name = 'Action'),      NOW()),
  ('Garbage Bags',      'Pack of 30',                2.49,    3.000, 'UNITS',      'soap',    (SELECT id FROM categories WHERE name = 'Household'),       (SELECT id FROM supermarkets WHERE name = 'Action'),      NOW());
