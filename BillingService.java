import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Business logic: inventory rules, the cart, tax and discount, checkout and invoice text. */
public class BillingService {

    public static final double DISCOUNT_THRESHOLD = 1000.0;   // bill value that earns a discount
    public static final double DISCOUNT_RATE = 0.10;          // 10 %
    public static final int LOW_STOCK = 5;
    public static final String SHOP_NAME = "FRESHMART SUPERMARKET";

    /** The numbers shown at the bottom of a bill. */
    public static class Totals {
        public final double subtotal, discount, gst, grandTotal;
        Totals(double subtotal, double discount, double gst) {
            this.subtotal = round(subtotal);
            this.discount = round(discount);
            this.gst = round(gst);
            this.grandTotal = round(subtotal - discount + gst);
        }
    }

    /** Result of a successful checkout. */
    public static class Receipt {
        public final String invoiceNo, text;
        public final Path file;
        Receipt(String invoiceNo, String text, Path file) {
            this.invoiceNo = invoiceNo; this.text = text; this.file = file;
        }
    }

    private final ShopStore store;
    private final List<Product> products = new ArrayList<>();
    private final List<CartItem> cart = new ArrayList<>();
    private final List<String> loadWarnings = new ArrayList<>();

    public BillingService(ShopStore store) throws IOException {
        this.store = store;
        products.addAll(store.loadProducts(loadWarnings));
    }

    public List<Product> getProducts()      { return products; }
    public List<CartItem> getCart()         { return cart; }
    public List<String> getLoadWarnings()   { return loadWarnings; }
    public ShopStore getStore()             { return store; }

    // ------------------------------------------------------------- inventory

    public Product find(String code) {
        for (Product p : products) if (p.getCode().equalsIgnoreCase(code.trim())) return p;
        return null;
    }

    public void addProduct(String code, String name, double price, int stock, double gst)
            throws BillingException, IOException {
        validate(code, name, price, stock, gst);
        if (find(code) != null) throw new BillingException("Product code " + code.toUpperCase() + " already exists.");
        products.add(new Product(code, name, price, stock, gst));
        store.saveProducts(products);
    }

    public void updateProduct(String code, String name, double price, int stock, double gst)
            throws BillingException, IOException {
        validate(code, name, price, stock, gst);
        Product p = find(code);
        if (p == null) throw new BillingException("No product with code " + code.toUpperCase());
        p.setName(name);
        p.setPrice(price);
        p.setStock(stock);
        p.setGstPercent(gst);
        store.saveProducts(products);
    }

    public void deleteProduct(String code) throws BillingException, IOException {
        Product p = find(code);
        if (p == null) throw new BillingException("No product with code " + code);
        products.remove(p);
        cart.removeIf(ci -> ci.getProduct() == p);
        store.saveProducts(products);
    }

    private void validate(String code, String name, double price, int stock, double gst) throws BillingException {
        if (code.trim().isEmpty() || name.trim().isEmpty()) throw new BillingException("Code and name are required.");
        if (price <= 0)                throw new BillingException("Price must be greater than zero.");
        if (stock < 0)                 throw new BillingException("Stock cannot be negative.");
        if (gst < 0 || gst > 28)       throw new BillingException("GST must be between 0 and 28 percent.");
    }

    // ------------------------------------------------------------------ cart

    public void addToCart(Product p, int qty) throws BillingException {
        if (qty <= 0) throw new BillingException("Quantity must be at least 1.");
        CartItem existing = null;
        for (CartItem ci : cart) if (ci.getProduct() == p) existing = ci;
        int already = existing == null ? 0 : existing.getQuantity();
        if (already + qty > p.getStock()) {
            throw new BillingException("Only " + p.getStock() + " of '" + p.getName()
                    + "' in stock (" + already + " already in cart).");
        }
        if (existing == null) cart.add(new CartItem(p, qty));
        else existing.addQuantity(qty);
    }

    public void removeFromCart(int index) { cart.remove(index); }
    public void clearCart()               { cart.clear(); }

    /** Discount is applied to the subtotal; GST is then charged on the discounted price of each line. */
    public Totals totals() {
        double subtotal = 0;
        for (CartItem ci : cart) subtotal += ci.getLineTotal();
        double discount = subtotal >= DISCOUNT_THRESHOLD ? subtotal * DISCOUNT_RATE : 0;
        double gst = 0;
        for (CartItem ci : cart) {
            double net = ci.getLineTotal() * (1 - (subtotal >= DISCOUNT_THRESHOLD ? DISCOUNT_RATE : 0));
            gst += net * ci.getProduct().getGstPercent() / 100.0;
        }
        return new Totals(subtotal, discount, gst);
    }

    // -------------------------------------------------------------- checkout

    public Receipt checkout(String customer, LocalDateTime when) throws BillingException, IOException {
        if (cart.isEmpty()) throw new BillingException("The cart is empty.");
        for (CartItem ci : cart) {                       // re-check stock just before selling
            if (ci.getQuantity() > ci.getProduct().getStock()) {
                throw new BillingException("Not enough stock for " + ci.getProduct().getName());
            }
        }
        String name = customer.trim().isEmpty() ? "Walk-in" : customer.trim();
        Totals t = totals();
        String invoiceNo = store.nextInvoiceNo();
        String text = buildInvoice(invoiceNo, name, when, t);

        int itemCount = 0;
        for (CartItem ci : cart) {
            ci.getProduct().setStock(ci.getProduct().getStock() - ci.getQuantity());
            itemCount += ci.getQuantity();
        }
        store.saveProducts(products);
        Path file = store.writeInvoice(invoiceNo, text);
        store.appendSale(new SaleRecord(invoiceNo, when, name, itemCount, t.grandTotal));
        cart.clear();
        return new Receipt(invoiceNo, text, file);
    }

    private String buildInvoice(String invoiceNo, String customer, LocalDateTime when, Totals t) {
        String line = "=".repeat(46) + "\n";
        String thin = "-".repeat(46) + "\n";
        StringBuilder sb = new StringBuilder();
        sb.append(line);
        sb.append(String.format("%" + (23 + SHOP_NAME.length() / 2) + "s%n", SHOP_NAME));
        sb.append(line);
        sb.append("Invoice  : ").append(invoiceNo).append('\n');
        sb.append("Date     : ").append(when.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))).append('\n');
        sb.append("Customer : ").append(customer).append('\n');
        sb.append(thin);
        sb.append(String.format("%-20s %4s %9s %9s%n", "Item", "Qty", "Price", "Total"));
        sb.append(thin);
        for (CartItem ci : cart) {
            String n = ci.getProduct().getName();
            if (n.length() > 20) n = n.substring(0, 19) + "~";
            sb.append(String.format(Locale.US, "%-20s %4d %9.2f %9.2f%n",
                    n, ci.getQuantity(), ci.getProduct().getPrice(), ci.getLineTotal()));
        }
        sb.append(thin);
        sb.append(String.format(Locale.US, "%-35s %9.2f%n", "Subtotal", t.subtotal));
        if (t.discount > 0) {
            sb.append(String.format(Locale.US, "%-35s %9.2f%n",
                    "Discount (" + (int) (DISCOUNT_RATE * 100) + "%)", -t.discount));
        }
        sb.append(String.format(Locale.US, "%-35s %9.2f%n", "GST", t.gst));
        sb.append(line);
        sb.append(String.format(Locale.US, "%-35s %9.2f%n", "GRAND TOTAL (Rs.)", t.grandTotal));
        sb.append(line);
        sb.append("        Thank you for shopping with us!\n");
        return sb.toString();
    }

    static double round(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
