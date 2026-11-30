# Supermarket Billing & Inventory System (Core Java)

A desktop billing application built with **only the JDK** (Swing + java.io / java.nio.file).
No JavaFX, no database, no external libraries.

## Requirements
JDK 17 or higher (`java -version`, `javac -version`).

## Run
```
cd SuperBilling
javac *.java
java BillingApp
```
In IntelliJ / Eclipse / VS Code: create a plain Java project, copy the `.java` files into `src`,
and run `BillingApp`. No VM options are needed.

A `shopdata/` folder is created next to where you run the program, containing:
`products.csv` (inventory, 12 sample products on first run), `sales.csv` (one line per bill),
`invoice_counter.txt`, and `invoices/INV-0001.txt`, ... (a printable invoice for every bill).

## Files
| File | Role |
|---|---|
| `Product.java`, `CartItem.java`, `SaleRecord.java` | Model classes |
| `BillingException.java` | Custom exception for rule violations (not enough stock, duplicate code ...) |
| `ShopStore.java` | All file handling: products, sales log, invoice counter, invoice files |
| `BillingService.java` | Business logic: cart, stock checks, discount, GST, checkout, invoice text |
| `BillingPanel.java` | The Swing user interface: three tabs (Billing, Inventory, Sales Report) |
| `BillingApp.java` | The window (JFrame) that holds the panel; contains `main()` |

## Features
**Billing tab**
- Live search by product name or code; double-click a row (or use *Add to Cart*) to add items
- Stock is checked as you add, including quantities already in the cart
- Bill totals update instantly: subtotal, 10% discount on bills of Rs. 1000 or more, GST per product, grand total
- *Checkout* reduces stock, saves inventory, writes an invoice file, logs the sale and shows the invoice

**Inventory tab**
- Add, update and delete products (click a row to edit it)
- Rows with 5 or fewer items in stock are shown in red; all columns are sortable

**Sales Report tab**
- Every bill with invoice number, time, customer, items and total
- Today's and all-time revenue

## How the bill is calculated
```
subtotal  = sum(price x quantity)
discount  = 10% of subtotal if subtotal >= 1000, else 0
GST       = sum( discounted line amount x product GST % )
total     = subtotal - discount + GST
```
Example: 2 x Rice (95, GST 5%) + 4 x Flour (230, GST 5%) -> subtotal 1110.00,
discount 111.00, GST 49.95, **total 1048.95**.

## Screenshots
| Billing | Live search |
|---|---|
| ![Billing](screenshots/01_billing.png) | ![Search](screenshots/02_search.png) |

| Invoice | Inventory | Sales report |
|---|---|---|
| ![Invoice](screenshots/03_invoice.png) | ![Inventory](screenshots/04_inventory.png) | ![Sales](screenshots/05_sales.png) |

## Concepts demonstrated
Swing with `JTabbedPane`, `JTable` + `AbstractTableModel`, `TableRowSorter` / `RowFilter`, custom cell
renderers, event handling with lambdas, nested classes, custom checked exception, CSV and text file
handling (`Files`, `BufferedWriter`, `Path`), `java.time`, `String.format`, and separation of GUI,
business logic and storage.
