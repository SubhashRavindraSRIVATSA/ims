# Grocery IMS: Technical Documentation

Inventory management for household grocery stock: products, categories and sub-categories, supermarkets, a dashboard, supermarket receipt import (OCR), and PDF/CSV export.

*Describes the working tree of branch `ims-server-simplified` on 22 December 2026, including changes not yet committed.*

## Contents

1. [Overview](#1-overview)
2. [Technology stack](#2-technology-stack)
3. [Repository layout](#3-repository-layout)
4. [Setup, run and test](#4-setup-run-and-test)
5. [Configuration](#5-configuration)
6. [Architecture](#6-architecture)
7. [Data model](#7-data-model)
8. [Business rules](#8-business-rules)
9. [Receipt import](#9-receipt-import)
10. [REST API reference](#10-rest-api-reference)
11. [Frontend](#11-frontend)
12. [User interface](#12-user-interface)
13. [Cross-cutting concerns](#13-cross-cutting-concerns)
14. [Extending the application](#14-extending-the-application)
15. [Known limitations and risks](#15-known-limitations-and-risks)

---

## 1. Overview

The system is a single-user web application that runs on one computer. An Angular single-page app talks to a Spring Boot REST API, which stores data in MySQL. Receipts are read locally with Tesseract OCR; receipt files are not sent to any outside service.

![System context](images/01-system-context.png)

| Capability | Summary |
|---|---|
| Products | Create, view, edit, delete; search, filter, sort, paginate |
| Bulk actions | Select several products; delete, export PDF, export CSV |
| Categories | Two-level tree (category and sub-category) with icons |
| Receipt import | PDF or photo, reviewed by the user before saving |
| Automatic top-up | Buying something already in stock increases its quantity |
| Dashboard | Counts, stock value by category, low and out-of-stock items |
| Recipe ideas | Vegetarian home recipes matched against stock (§9.6) |

## 2. Technology stack

| Layer | Technology | Version |
|---|---|---|
| Language (server) | Java | 22 |
| Server framework | Spring Boot (Web, Data JPA, Validation, Security) | 3.3.5 |
| Boilerplate | Lombok | managed by Spring Boot |
| Database | MySQL (`mysql-connector-j`) | connector 9.2.0 |
| OCR | tess4j (Tesseract) | 5.13.0 |
| PDF reading | Apache PDFBox (used by `ReceiptTextExtractor`) | transitive dependency of tess4j |
| Build (server) | Maven | 3.10 on the development machine |
| Frontend | Angular (standalone components, signals), Angular Material | 21 |
| Reactive | RxJS | 7.8 |
| PDF export | jsPDF, jspdf-autotable | 4.2, 5.0 |
| Tests | JUnit 5 and Mockito; Vitest with jsdom | Vitest 4 |
| Language (client) | TypeScript | 5.9 |

`pom.xml` also declares `jjwt`, `modelmapper` and `mapstruct`. No Java source currently uses them.

## 3. Repository layout

```text
ims/
├─ Inventory-Management-System/        Spring Boot backend
│  ├─ pom.xml
│  ├─ sample-data.sql                  schema + sample rows (destructive, see §15)
│  ├─ tessdata/                        OCR language data: eng, fra
│  └─ src/
│     ├─ main/java/com/subhash/ims/
│     │  ├─ config/        CorsConfig, SecurityConfig, SupermarketSeeder
│     │  ├─ controller/    REST endpoints
│     │  ├─ dto/           DashboardStats, ReceiptDtos, UnitOption
│     │  ├─ entity/        Product, Category, Supermarket, Units
│     │  ├─ exception/     custom exceptions + GlobalExceptionHandler
│     │  ├─ repository/    Spring Data JPA interfaces
│     │  └─ service/       business logic; receipt/ = OCR, parser, category guesser
│     ├─ main/resources/application.properties
│     └─ test/java/
├─ ims-app/                            Angular frontend
│  ├─ public/icons/                    SVG category and product icons
│  ├─ public/facture-format/           sample receipts used for development
│  └─ src/app/
│     ├─ dashboard/  product/  receipt/  category/     pages
│     ├─ service/    HTTP clients, PDF and CSV export
│     ├─ shared/     reusable components
│     └─ entity/     TypeScript models and icon catalogues
└─ docs/                               this document, images and diagram sources
```

## 4. Setup, run and test

### Prerequisites

- JDK 22
- Maven
- Node.js with npm (developed with Node 24, npm 11)
- MySQL listening on port 3308, with a database named `gms2`

### Database

```sql
CREATE DATABASE IF NOT EXISTS gms2;
```

Hibernate creates and updates the tables at startup (`ddl-auto=update`), and `SupermarketSeeder` adds any missing supermarket chains. Set your own database user and password in `application.properties`.

`sample-data.sql` is an alternative that loads demo data. **It drops the `products`, `categories` and `supermarkets` tables first**, so never run it against data you want to keep.

### Backend

```bash
cd Inventory-Management-System
mvn spring-boot:run          # http://localhost:8080
```

Run it from this folder so that the relative `tessdata` path resolves.

### Frontend

```bash
cd ims-app
npm install
npm start                    # http://localhost:4200
npm run build                # production build in dist/
```

### Tests

```bash
# backend unit tests (no database needed)
cd Inventory-Management-System
mvn test -Dtest='StockServiceTest,ReceiptParserTest'

# frontend
cd ims-app
npm test
```

A plain `mvn test` also runs `InventoryManagementSystemApplicationTests.contextLoads`, which starts the whole application and therefore needs MySQL.

| Test | Covers |
|---|---|
| `ReceiptParserTest` | Lidl, Action and Grand Frais layouts, sub-category suggestions |
| `StockServiceTest` | name matching (including French/English), unit conversion, incompatible units |
| `ims-app/src/app/**/*.spec.ts` | pages, product service, searchable select, PDF export |

## 5. Configuration

`Inventory-Management-System/src/main/resources/application.properties`:

| Property | Purpose |
|---|---|
| `spring.datasource.url/username/password` | MySQL connection (`localhost:3308/gms2`) |
| `spring.jpa.hibernate.ddl-auto=update` | schema follows the entities |
| `spring.jpa.open-in-view=false` | no database session while the response is written (see §13) |
| `spring.threads.virtual.enabled=true` | virtual thread per request |
| `server.compression.*` | gzip for JSON over 1 KB |
| `spring.jpa.properties.hibernate.*` | batching and batch fetch size |
| `spring.datasource.hikari.*` | connection pool: 10 maximum, 2 idle |
| `spring.servlet.multipart.max-*` | upload ceiling (2 GB; receipt limits are enforced in code) |
| `ims.receipts.tessdata-path` | OCR language folder |

Client side:

| Setting | Location | Value |
|---|---|---|
| API base URL | `ims-app/src/app/service/api.ts` | `http://localhost:8080/api` |
| Low-stock threshold | `ims-app/src/app/entity/product.ts` | 10 |
| Allowed browser origin | `config/CorsConfig.java` | `http://localhost:4200` |

## 6. Architecture

### 6.1 Backend layers

Controllers handle HTTP, services hold the rules, repositories handle persistence. `SupermarketController` reads its repository directly, and `UnitController` serves the `Units` enum.

![Backend layers](images/02-backend-layers.png)

| Class | Responsibility |
|---|---|
| `ProductServiceImpl` | product CRUD, bulk delete, top-up on create |
| `CategoryServiceImpl` | category CRUD and tree rules |
| `ReceiptServiceImpl` | analyze a receipt into a draft; import a reviewed draft |
| `StockService` | the single "already in stock?" rule and unit conversion |
| `ProductNames` | comparable key for French and English names |
| `ReceiptTextExtractor` | PDF text extraction, image preparation, OCR |
| `ReceiptParser` | turns receipt text into product lines |
| `CategoryGuesser` | keyword rules from product name to category |
| `DashboardService` | aggregate queries for the dashboard |

### 6.2 Frontend structure

![Frontend structure](images/05-frontend-structure.png)

## 7. Data model

### 7.1 Entity relationship diagram

![Entity relationship diagram](images/03-er-diagram.png)

### 7.2 Domain classes

![Class diagram](images/04-class-diagram.png)

### 7.3 Notes on the tables

- `products.price` is **per one unit** of `products.unit`. Stock value is `price × quantity`.
- `products.unit` is stored by name, so reordering the enum is safe.
- `categories.name` is unique across the whole tree, not per parent.
- Sub-categories are limited to one level by the service layer, not by the database.
- `updated_at` is maintained by Hibernate (`@UpdateTimestamp`).
- Product names are **not** unique in the database. Duplicates are prevented by `StockService` (§8.1).

| Unit code | Label | Symbol | Dimension |
|---|---|---|---|
| `GRAMS` | Grams | g | mass |
| `KILOGRAMS` | KGs | kg | mass |
| `LITRES` | Litres | L | volume |
| `MILLILITRES` | Millilitres | mL | volume |
| `UNITS` | Units | pcs | count |

## 8. Business rules

### 8.1 Stock matching and top-up

Applies to **new** products from the form and to receipt imports. Editing an existing product never merges it with another.

![Stock matching](images/10-stock-matching.png)

Two names match when `ProductNames.key` gives the same result:

1. lower-case, remove accents and punctuation;
2. translate multi-word expressions (for example *pommes de terre* → *potato*);
3. drop joining words (*de, d', du, des, la, le, l', les, of*);
4. make words singular and translate French to English from a built-in list;
5. sort the words.

So *Riz basmati* = *Basmati Rice* and *Huile d'olive* = *Olive Oil*, while *Rice* ≠ *Basmati Rice*.

Matching is per supermarket. When a match is found:

- g/kg and mL/L are converted, and stock is kept in the larger unit;
- pieces cannot be combined with a weight or volume (HTTP 409);
- the latest price replaces the old one;
- the chosen category is applied;
- an existing description is kept; the form path also keeps an existing icon.

### 8.2 Saving a product

![Product save sequence](images/11-product-save-sequence.png)

### 8.3 Categories

![Category rules](images/12-category-rules.png)

### 8.4 Bulk actions

![Bulk actions](images/13-bulk-actions.png)

Selection survives filtering and paging. The toolbar shows how many selected rows are hidden. The CSV uses `;` separators, decimal commas and a UTF-8 byte order mark, and neutralises text that a spreadsheet would treat as a formula.

### 8.5 Low stock and dashboard

A product is *low* when its quantity is at or below the threshold (10) **in its own unit**, and *out of stock* at exactly 0. So 8 g and 8 kg are both counted as low.

![Dashboard sequence](images/14-dashboard-sequence.png)

## 9. Receipt import

Two steps: **analyze** reads the file and saves nothing; **import** saves what the user confirmed.

![Receipt import sequence](images/07-receipt-import-sequence.png)

### 9.1 Accepted files

| Type | Limit |
|---|---|
| PDF | 20 MB, first 3 pages |
| JPEG, PNG, GIF, BMP | 10 MB |

### 9.2 Text extraction

![OCR pipeline](images/08-ocr-pipeline.png)

The second pass removes shadows by comparing each pixel with the mean of its neighbourhood (radius 30, black when below 85 % of the mean). It helps crumpled or unevenly lit photos.

### 9.3 Parsing

![Parser](images/09-parser.png)

**Lidl layout**

```text
Article                 P.U.EUR  Qté   EUR
Tomate ronde grappe                    1,93 A T
  0,710 kg x 2,72   EUR/kg
     Réduction Lidl Plus              -0,66
Avocat                     0,99   2    1,98 A T
Nombre de lignes: 8
```

**Action layout**

```text
3006035     1,57      1       1     1,57
lab31 support tél. voiture
universel
TOTAL TTC                            7,03
NOMBRE LIGNES: 4
```

**Grand Frais layout** (digital PDF ticket)

```text
   HARICOT ROUGE GRAIN DE         3.99€
   GOMBO                          2.52€
     0.360 kg x 6.99 €/kg
     Tare 0.005 kg x 6.99 €/kg -0.04€
16 TOTAL
```

The `Tare` line is the packaging weight: it is taken off the quantity and the price per kg is unchanged. Origin and packaging words at the end of a name ("Import Pie", "Espagne V") are dropped, and the receipt's wording is kept in the description.

| Parser output | Rule |
|---|---|
| Unit price | price actually paid, after discounts |
| Description | shelf price and discount, and/or article reference |
| Unit | `KILOGRAMS` for weighed lines, otherwise `UNITS` |
| Supermarket | name found in the first 15 lines; "Lidl Plus" or the Action row layout as fallbacks |
| Warning | when the lines read differ from the stated line count |

### 9.4 Category suggestion

1. If the product name contains the name of an existing category (4 characters or more), use it.
2. Otherwise apply the ordered keyword rules in `CategoryGuesser`; the first match wins.
3. Otherwise use `Other`.

The rules cover, among others, Clothing (Men's and Women's), Grains & Pulses › Baking, Electronics › Car Accessories, Decoration › Christmas Decorations, Household, Dairy › Cheese and the main food groups. Missing categories are created at import time.

### 9.5 Matching during review

If a receipt line counts pieces and the same product is stocked in a weight or volume unit, the draft takes the stocked unit and warns you to check quantity and price.

### 9.6 Recipe suggestions

`GET /recipes` matches stock against `src/main/resources/recipes.json`, which holds the ingredient words, the assumed pantry basics and the recipes. `RecipeService` ignores products with no quantity left and non-food categories, then sorts recipes by the fewest missing ingredients. It checks presence only, not quantities. The `/recipes` page filters by cuisine and egg, and picks up to three daily ideas with at most one egg dish. To add or change a recipe, edit the JSON file and restart the backend.

![Recipe ideas](images/ui-recipes.png)

## 10. REST API reference

Base URL: `http://localhost:8080/api`. JSON unless stated. No authentication.

### Products

| Method and path | Body | Success |
|---|---|---|
| `GET /products` | | 200, list |
| `GET /products/{id}` | | 200 |
| `GET /products/category/{categoryId}` | | 200, list |
| `POST /products` | product | 201 created, 200 topped up |
| `PUT /products/{id}` | product | 200 |
| `DELETE /products/{id}` | | 204 |
| `POST /products/bulk-delete` | `[1, 2, 3]` | 200, number deleted |

Product request body:

```json
{
  "name": "Riz basmati",
  "description": "",
  "price": 1.90,
  "quantity": 1,
  "unit": "KILOGRAMS",
  "icon": null,
  "category": { "id": 1 },
  "supermarket": { "id": 12 }
}
```

### Categories

| Method and path | Body | Success |
|---|---|---|
| `GET /categories` | | 200, list |
| `GET /categories/{id}` | | 200 |
| `POST /categories` | `{"name","icon","parent":{"id"}}` | 201 |
| `PUT /categories/{id}` | same | 200 |
| `DELETE /categories/{id}` | | 204 |

### Reference data and dashboard

| Method and path | Notes |
|---|---|
| `GET /supermarkets` | sorted by name |
| `GET /units` | `{code, label, symbol}`; cacheable for 1 hour |
| `GET /dashboard?lowStockThreshold=10` | totals, per-category summary, low-stock items |

### Receipts

`POST /receipts/analyze` takes `multipart/form-data` with a `file` part and returns:

```json
{
  "supermarketName": "Action",
  "supermarketId": 1,
  "items": [{
    "name": "Lenor adouc. 55lav. brise estiv.",
    "quantity": 1.000, "unit": "UNITS", "unitPrice": 3.680,
    "categoryName": "Household", "parentCategoryName": null,
    "newCategory": false, "description": "Ref. 3220977"
  }],
  "warnings": ["..."]
}
```

`POST /receipts/import`:

```json
{
  "supermarketId": 1,
  "items": [{
    "name": "...", "quantity": 1, "unit": "UNITS", "unitPrice": 3.68,
    "categoryName": "Household", "parentCategoryName": null, "description": null
  }]
}
```

Returns `{created, updated, categoriesCreated, createdCategories}`. The whole import is one transaction.

### Errors

Handled errors return `{"message": "..."}`.

| Status | When |
|---|---|
| 400 | validation failure, malformed body, unreadable or unsupported file |
| 404 | product, category or supermarket not found |
| 409 | duplicate name, category tree rule, category in use, incompatible units |
| 422 | no products readable on a receipt |
| 503 | OCR engine or language data unavailable |

Unexpected exceptions fall through to Spring Boot's default error response.

## 11. Frontend

### 11.1 Routes

Every page is lazy-loaded, then preloaded in the background.

| Route | Component |
|---|---|
| `/dashboard` (default) | `Dashboard` |
| `/products` | `ProductList` |
| `/create-product`, `/product-update/:id` | `ProductCreation` |
| `/product-details/:id` | `ProductDetails` |
| `/import-receipt` | `ReceiptImport` |
| `/categories` | `CategoryList`, with `CategoryDialog` |
| `/recipes` | `Recipes` |

![Navigation](images/06-navigation.png)

### 11.2 Conventions

- Standalone components; `OnPush` change detection on pages; state held in signals.
- Reactive forms for product and category editing.
- `CategoryService` and `SupermarketService` cache their lists with `shareReplay`. Category changes and receipt imports invalidate the category cache.
- `Notifier` shows snack bars and displays the server's `message`.
- jsPDF is imported dynamically to keep it out of the initial bundle.

### 11.3 Shared components

| Component | Purpose |
|---|---|
| `SearchableSelect` | type-to-filter drop-down that works with Angular forms; accent-insensitive |
| `ConfirmDialog` | confirmation before destructive actions |
| `CategoryIcon`, `ProductIcon` | SVG icons; guessed from the name when none is stored |

## 12. User interface

Screenshots of the running application.

### Dashboard
![Dashboard](images/ui-dashboard.png)

### Products
![Products](images/ui-products.png)

### Product details
![Product details](images/ui-product-details.png)

### Add product
![Add product](images/ui-create-product.png)

### Import receipt
![Import receipt](images/ui-import-receipt.png)

### Categories
![Categories](images/ui-categories.png)

## 13. Cross-cutting concerns

**Lazy loading.** Because `open-in-view` is off, everything serialised to JSON must be loaded inside the transaction. `ProductRepository.findAll` therefore declares `category`, `category.parent` and `supermarket` in its `@EntityGraph`. Leaving `category.parent` out causes `could not initialize proxy ... no Session` as soon as a product sits in a sub-category.

**Validation.** Bean Validation on entities and DTOs, plus service-level checks. The product form limits names to 150 characters; the column allows 255.

**Transactions.** Product, category and import services write transactionally. Dashboard and draft analysis are read-only.

**Security.** `SecurityConfig` permits every request and disables CSRF. CORS restricts which web pages a browser lets call the API; it does not authenticate anyone.

**Performance.** Lazy routes, cached reference data, gzip, virtual threads, JDBC batching and database-side dashboard aggregates.

## 14. Extending the application

| To add | Change |
|---|---|
| A French/English word | `ENGLISH` or `PHRASES` in `service/ProductNames.java` |
| A category keyword | `RULES` in `service/receipt/CategoryGuesser.java` (order matters) |
| A receipt layout | `ReceiptParser`; add the OCR text of a sample to `ReceiptParserTest` |
| A supermarket | `FRENCH_SUPERMARKETS` in `config/SupermarketSeeder.java` |
| A unit | `Units` (backend), `UnitCode` (`entity/unit.ts`), `StockService` dimension and size; check the database column |
| An icon | SVG in `public/icons/...` and an entry in `category-icons.ts` or `product-icons.ts` |
| A bulk action | `product-list.ts` and `.html`; add a bulk endpoint if it changes data |

## 15. Known limitations and risks

**Security and data**

- No authentication or authorisation. Do not expose port 8080 beyond your own computer. The server listens on all network interfaces by default, so check your firewall, or set `server.address=127.0.0.1`.
- `application.properties` is tracked by git and contains a database password and a JWT secret. Move them to environment variables and change them if the repository is or was shared.
- `sample-data.sql` drops tables.
- No database migration tool; the schema relies on `ddl-auto=update`.

**Functional**

- Receipt parsing is rule-based and was developed against one Lidl, one Action and one Grand Frais sample. Always review the draft. On the Action photo, some characters are misread, including one article reference that cannot be edited on the review screen.
- Name matching knows only the listed words.
- The low-stock threshold ignores units.
- Matching loads all products of a supermarket into memory, which is fine at household scale.

**Project hygiene**

- The repository is mid-migration from Gradle to Maven, and much of the current code is uncommitted.
- The API URL and CORS origin are hard-coded for local use.
- Three declared Maven dependencies are unused (§2).
