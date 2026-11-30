import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

/**
 * All file handling:
 *   products.csv         - inventory
 *   sales.csv            - one line per completed bill
 *   invoice_counter.txt  - last invoice number used
 *   invoices/INV-xxxx.txt- printable invoice for every bill
 */
public class ShopStore {

    private static final String PRODUCT_HEADER = "code,name,price,stock,gst";

    private final Path dir;
    private final Path productsFile;
    private final Path salesFile;
    private final Path counterFile;
    private final Path invoiceDir;

    public ShopStore(Path dir) throws IOException {
        this.dir = dir;
        Files.createDirectories(dir);
        this.productsFile = dir.resolve("products.csv");
        this.salesFile = dir.resolve("sales.csv");
        this.counterFile = dir.resolve("invoice_counter.txt");
        this.invoiceDir = dir.resolve("invoices");
        Files.createDirectories(invoiceDir);
    }

    public Path getDir() { return dir.toAbsolutePath(); }

    // ---------------------------------------------------------------- products

    public List<Product> loadProducts(List<String> warnings) throws IOException {
        if (!Files.exists(productsFile)) {
            List<Product> samples = sampleProducts();
            saveProducts(samples);
            return samples;
        }
        List<Product> list = new ArrayList<>();
        List<String> lines = Files.readAllLines(productsFile, StandardCharsets.UTF_8);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i).trim();
            if (line.isEmpty() || line.equals(PRODUCT_HEADER)) continue;
            try {
                list.add(Product.fromCSV(line));
            } catch (IllegalArgumentException e) {
                warnings.add("products.csv line " + (i + 1) + " skipped: " + e.getMessage());
            }
        }
        return list;
    }

    public void saveProducts(List<Product> products) throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(productsFile, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING)) {
            bw.write(PRODUCT_HEADER);
            bw.newLine();
            for (Product p : products) {
                bw.write(p.toCSV());
                bw.newLine();
            }
        }
    }

    private List<Product> sampleProducts() {
        List<Product> l = new ArrayList<>();
        l.add(new Product("P001", "Basmati Rice 1kg", 95, 40, 5));
        l.add(new Product("P002", "Wheat Flour 5kg", 230, 25, 5));
        l.add(new Product("P003", "Sunflower Oil 1L", 140, 30, 5));
        l.add(new Product("P004", "Sugar 1kg", 46, 50, 5));
        l.add(new Product("P005", "Tea Powder 250g", 120, 20, 5));
        l.add(new Product("P006", "Milk 500ml", 28, 60, 0));
        l.add(new Product("P007", "Brown Bread", 40, 15, 0));
        l.add(new Product("P008", "Chocolate Bar", 50, 35, 18));
        l.add(new Product("P009", "Potato Chips", 20, 45, 12));
        l.add(new Product("P010", "Shampoo 180ml", 165, 12, 18));
        l.add(new Product("P011", "Toothpaste 150g", 89, 4, 18));
        l.add(new Product("P012", "Notebook 200pg", 55, 3, 12));
        return l;
    }

    // ---------------------------------------------------------------- invoices

    /** Returns the next invoice number such as INV-0007 and remembers it on disk. */
    public String nextInvoiceNo() throws IOException {
        int last = 0;
        if (Files.exists(counterFile)) {
            try {
                last = Integer.parseInt(Files.readString(counterFile).trim());
            } catch (NumberFormatException ignored) { }
        }
        last++;
        Files.writeString(counterFile, String.valueOf(last));
        return String.format("INV-%04d", last);
    }

    public Path writeInvoice(String invoiceNo, String text) throws IOException {
        Path p = invoiceDir.resolve(invoiceNo + ".txt");
        Files.writeString(p, text, StandardCharsets.UTF_8);
        return p;
    }

    // ------------------------------------------------------------------- sales

    public void appendSale(SaleRecord s) throws IOException {
        try (BufferedWriter bw = Files.newBufferedWriter(salesFile, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND)) {
            bw.write(s.toCSV());
            bw.newLine();
        }
    }

    public List<SaleRecord> loadSales() throws IOException {
        List<SaleRecord> list = new ArrayList<>();
        if (!Files.exists(salesFile)) return list;
        for (String line : Files.readAllLines(salesFile, StandardCharsets.UTF_8)) {
            if (line.isBlank()) continue;
            try {
                list.add(SaleRecord.fromCSV(line));
            } catch (RuntimeException ignored) { /* skip damaged line */ }
        }
        return list;
    }
}
