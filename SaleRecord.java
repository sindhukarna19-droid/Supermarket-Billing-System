import java.time.LocalDateTime;

/** One line of the sales log (one completed bill). */
public class SaleRecord {
    private final String invoiceNo;
    private final LocalDateTime dateTime;
    private final String customer;
    private final int items;
    private final double total;

    public SaleRecord(String invoiceNo, LocalDateTime dateTime, String customer, int items, double total) {
        this.invoiceNo = invoiceNo;
        this.dateTime = dateTime;
        this.customer = customer.replace(",", " ");
        this.items = items;
        this.total = total;
    }

    public String getInvoiceNo()        { return invoiceNo; }
    public LocalDateTime getDateTime()  { return dateTime; }
    public String getCustomer()         { return customer; }
    public int getItems()               { return items; }
    public double getTotal()            { return total; }

    public String toCSV() {
        return String.join(",", invoiceNo, dateTime.toString(), customer,
                String.valueOf(items), String.valueOf(total));
    }

    public static SaleRecord fromCSV(String line) {
        String[] p = line.split(",");
        if (p.length != 5) throw new IllegalArgumentException("bad sale line");
        return new SaleRecord(p[0], LocalDateTime.parse(p[1]), p[2],
                Integer.parseInt(p[3]), Double.parseDouble(p[4]));
    }
}
