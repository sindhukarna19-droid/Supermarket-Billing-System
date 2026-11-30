/** A product in the store inventory. */
public class Product {
    private final String code;
    private String name;
    private double price;
    private int stock;
    private double gstPercent;

    public Product(String code, String name, double price, int stock, double gstPercent) {
        this.code = code.trim().toUpperCase();
        this.name = name.trim().replace(",", " ");
        this.price = price;
        this.stock = stock;
        this.gstPercent = gstPercent;
    }

    public String getCode()        { return code; }
    public String getName()        { return name; }
    public double getPrice()       { return price; }
    public int getStock()          { return stock; }
    public double getGstPercent()  { return gstPercent; }

    public void setName(String n)        { this.name = n.trim().replace(",", " "); }
    public void setPrice(double p)       { this.price = p; }
    public void setStock(int s)          { this.stock = s; }
    public void setGstPercent(double g)  { this.gstPercent = g; }

    public String toCSV() {
        return code + "," + name + "," + price + "," + stock + "," + gstPercent;
    }

    public static Product fromCSV(String line) {
        String[] p = line.split(",");
        if (p.length != 5) throw new IllegalArgumentException("expected 5 fields, found " + p.length);
        try {
            return new Product(p[0], p[1], Double.parseDouble(p[2]),
                    Integer.parseInt(p[3].trim()), Double.parseDouble(p[4]));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("price, stock or GST is not a number");
        }
    }
}
