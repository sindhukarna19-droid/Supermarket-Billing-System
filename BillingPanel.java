import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableRowSorter;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * The whole user interface of the Supermarket Billing & Inventory System.
 * Tabs: Billing | Inventory | Sales Report.
 * It is a JPanel so it can be placed in a window (see BillingApp).
 */
public class BillingPanel extends JPanel {

    private BillingService service;

    // models shared by the tables
    private final ProductTableModel billingProducts = new ProductTableModel();
    private final ProductTableModel inventoryProducts = new ProductTableModel();
    private final CartTableModel cartModel = new CartTableModel();
    private final SalesTableModel salesModel = new SalesTableModel();

    // billing tab
    private final JTable billingTable = new JTable(billingProducts);
    private final TableRowSorter<ProductTableModel> billingSorter = new TableRowSorter<>(billingProducts);
    private final JTextField searchField = new JTextField(14);
    private final JSpinner qtySpinner = new JSpinner(new SpinnerNumberModel(1, 1, 999, 1));
    private final JTable cartTable = new JTable(cartModel);
    private final JTextField customerField = new JTextField(14);
    private final JLabel subtotalLabel = new JLabel();
    private final JLabel discountLabel = new JLabel();
    private final JLabel gstLabel = new JLabel();
    private final JLabel grandLabel = new JLabel();

    // inventory tab
    private final JTable inventoryTable = new JTable(inventoryProducts);
    private final JTextField codeField = new JTextField(6);
    private final JTextField nameField = new JTextField(14);
    private final JTextField priceField = new JTextField(6);
    private final JTextField stockField = new JTextField(5);
    private final JTextField gstField = new JTextField(4);

    // sales tab
    private final JLabel salesSummary = new JLabel(" ");

    private final JTabbedPane tabs = new JTabbedPane();

    public BillingPanel(java.nio.file.Path dataDir) {
        super(new BorderLayout());
        try {
            service = new BillingService(new ShopStore(dataDir));
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Cannot open data files:\n" + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }

        tabs.addTab("Billing", buildBillingTab());
        tabs.addTab("Inventory", buildInventoryTab());
        tabs.addTab("Sales Report", buildSalesTab());
        tabs.addChangeListener(e -> { if (tabs.getSelectedIndex() == 2) loadSales(); });
        add(tabs);

        refreshAll();
        if (!service.getLoadWarnings().isEmpty()) {
            warn("Some lines in products.csv were ignored:\n" + String.join("\n", service.getLoadWarnings()));
        }
    }

    /** Lets the tabs be switched from outside (used by the window and by the screenshot tool). */
    public JTabbedPane getTabs() { return tabs; }

    // ================================================================ BILLING

    private JPanel buildBillingTab() {
        // --- left: product list
        billingTable.setRowSorter(billingSorter);
        billingTable.setRowHeight(22);
        billingTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        installStockRenderer(billingTable);
        setWidths(billingTable, 55, 210, 80, 55, 55);
        billingTable.addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) addSelectedToCart();
            }
        });
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e)  { applySearch(); }
            public void removeUpdate(DocumentEvent e)  { applySearch(); }
            public void changedUpdate(DocumentEvent e) { applySearch(); }
        });

        JButton add = new JButton("Add to Cart");
        add.addActionListener(e -> addSelectedToCart());
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        top.add(new JLabel("Search:"));
        top.add(searchField);
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        bottom.add(new JLabel("Quantity:"));
        bottom.add(qtySpinner);
        bottom.add(add);
        bottom.add(new JLabel("(or double-click a row)"));

        JPanel left = new JPanel(new BorderLayout(4, 4));
        left.setBorder(BorderFactory.createTitledBorder("Products"));
        left.add(top, BorderLayout.NORTH);
        left.add(new JScrollPane(billingTable), BorderLayout.CENTER);
        left.add(bottom, BorderLayout.SOUTH);

        // --- right: cart + totals
        cartTable.setRowHeight(22);
        setWidths(cartTable, 190, 40, 70, 80);
        JButton remove = new JButton("Remove Selected");
        remove.addActionListener(e -> {
            int r = cartTable.getSelectedRow();
            if (r < 0) { warn("Select a cart row first."); return; }
            service.removeFromCart(r);
            refreshAll();
        });
        JButton clear = new JButton("Clear Cart");
        clear.addActionListener(e -> { service.clearCart(); refreshAll(); });
        JPanel cartButtons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cartButtons.add(remove);
        cartButtons.add(clear);

        Font bold = new Font(Font.SANS_SERIF, Font.BOLD, 14);
        grandLabel.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        subtotalLabel.setFont(bold);
        discountLabel.setFont(bold);
        gstLabel.setFont(bold);
        JPanel totals = new JPanel(new GridLayout(4, 1, 0, 2));
        totals.add(subtotalLabel);
        totals.add(discountLabel);
        totals.add(gstLabel);
        totals.add(grandLabel);

        JButton checkout = new JButton("Checkout & Print Invoice");
        checkout.setFont(bold);
        checkout.addActionListener(e -> checkout());
        JPanel cust = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        cust.add(new JLabel("Customer:"));
        cust.add(customerField);

        JPanel south = new JPanel(new BorderLayout(4, 6));
        south.add(totals, BorderLayout.NORTH);
        south.add(cust, BorderLayout.CENTER);
        south.add(checkout, BorderLayout.SOUTH);

        JPanel right = new JPanel(new BorderLayout(4, 4));
        right.setBorder(BorderFactory.createTitledBorder("Current Bill"));
        right.add(cartButtons, BorderLayout.NORTH);
        right.add(new JScrollPane(cartTable), BorderLayout.CENTER);
        right.add(south, BorderLayout.SOUTH);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.55);
        JPanel p = new JPanel(new BorderLayout());
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        p.add(split, BorderLayout.CENTER);
        return p;
    }

    /** Gives the columns sensible widths so long product names are not cut off. */
    private static void setWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    /** Numeric columns have their own default renderers, so register for each of them. */
    private void installStockRenderer(JTable table) {
        StockRenderer r = new StockRenderer(table);
        table.setDefaultRenderer(Object.class, r);
        table.setDefaultRenderer(Number.class, r);
        table.setDefaultRenderer(Double.class, r);
        table.setDefaultRenderer(Integer.class, r);
    }

    private void applySearch() {
        String s = searchField.getText().trim();
        if (s.isEmpty()) {
            billingSorter.setRowFilter(null);
        } else {
            billingSorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(s), 0, 1));
        }
    }

    private void addSelectedToCart() {
        int row = billingTable.getSelectedRow();
        if (row < 0) { warn("Select a product first."); return; }
        Product p = service.getProducts().get(billingTable.convertRowIndexToModel(row));
        try {
            service.addToCart(p, (Integer) qtySpinner.getValue());
            qtySpinner.setValue(1);
            refreshAll();
        } catch (BillingException ex) {
            warn(ex.getMessage());
        }
    }

    private void checkout() {
        try {
            BillingService.Receipt r = service.checkout(customerField.getText(), LocalDateTime.now());
            customerField.setText("");
            refreshAll();
            JTextArea area = new JTextArea(r.text);
            area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
            area.setEditable(false);
            JScrollPane sp = new JScrollPane(area);
            sp.setPreferredSize(new Dimension(520, 420));
            JOptionPane.showMessageDialog(this, new Object[]{sp, "Saved to: " + r.file.toAbsolutePath()},
                    "Invoice " + r.invoiceNo, JOptionPane.INFORMATION_MESSAGE);
        } catch (BillingException ex) {
            warn(ex.getMessage());
        } catch (IOException ex) {
            error("File error:\n" + ex.getMessage());
        }
    }

    // =============================================================== INVENTORY

    private JPanel buildInventoryTab() {
        inventoryTable.setRowHeight(22);
        inventoryTable.setAutoCreateRowSorter(true);
        inventoryTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        installStockRenderer(inventoryTable);
        setWidths(inventoryTable, 70, 300, 100, 80, 80);
        inventoryTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) fillFormFromSelection();
        });

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        form.setBorder(BorderFactory.createTitledBorder("Product details"));
        form.add(new JLabel("Code:"));   form.add(codeField);
        form.add(new JLabel("Name:"));   form.add(nameField);
        form.add(new JLabel("Price:"));  form.add(priceField);
        form.add(new JLabel("Stock:"));  form.add(stockField);
        form.add(new JLabel("GST %:"));  form.add(gstField);

        JButton add = new JButton("Add");
        add.addActionListener(e -> saveProduct(true));
        JButton update = new JButton("Update");
        update.addActionListener(e -> saveProduct(false));
        JButton delete = new JButton("Delete");
        delete.addActionListener(e -> deleteProduct());
        JButton clear = new JButton("Clear Form");
        clear.addActionListener(e -> clearForm());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
        buttons.add(add); buttons.add(update); buttons.add(delete); buttons.add(clear);
        buttons.add(new JLabel("   Red rows = low stock (" + BillingService.LOW_STOCK + " or fewer)"));

        JPanel south = new JPanel(new BorderLayout());
        south.add(form, BorderLayout.NORTH);
        south.add(buttons, BorderLayout.SOUTH);

        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        p.add(new JScrollPane(inventoryTable), BorderLayout.CENTER);
        p.add(south, BorderLayout.SOUTH);
        return p;
    }

    private void fillFormFromSelection() {
        int row = inventoryTable.getSelectedRow();
        if (row < 0) return;
        Product p = service.getProducts().get(inventoryTable.convertRowIndexToModel(row));
        codeField.setText(p.getCode());
        nameField.setText(p.getName());
        priceField.setText(String.valueOf(p.getPrice()));
        stockField.setText(String.valueOf(p.getStock()));
        gstField.setText(String.valueOf(p.getGstPercent()));
    }

    private void saveProduct(boolean isNew) {
        double price, gst;
        int stock;
        try {
            price = Double.parseDouble(priceField.getText().trim());
            stock = Integer.parseInt(stockField.getText().trim());
            gst = Double.parseDouble(gstField.getText().trim());
        } catch (NumberFormatException e) {
            warn("Price, stock and GST must be numbers (stock must be a whole number).");
            return;
        }
        try {
            if (isNew) service.addProduct(codeField.getText(), nameField.getText(), price, stock, gst);
            else       service.updateProduct(codeField.getText(), nameField.getText(), price, stock, gst);
            refreshAll();
            if (isNew) clearForm();
        } catch (BillingException e) {
            warn(e.getMessage());
        } catch (IOException e) {
            error("File error:\n" + e.getMessage());
        }
    }

    private void deleteProduct() {
        int row = inventoryTable.getSelectedRow();
        if (row < 0) { warn("Select a product to delete."); return; }
        Product p = service.getProducts().get(inventoryTable.convertRowIndexToModel(row));
        if (JOptionPane.showConfirmDialog(this, "Delete '" + p.getName() + "'?", "Confirm",
                JOptionPane.YES_NO_OPTION) != JOptionPane.YES_OPTION) return;
        try {
            service.deleteProduct(p.getCode());
            clearForm();
            refreshAll();
        } catch (BillingException e) {
            warn(e.getMessage());
        } catch (IOException e) {
            error("File error:\n" + e.getMessage());
        }
    }

    private void clearForm() {
        codeField.setText(""); nameField.setText(""); priceField.setText("");
        stockField.setText(""); gstField.setText("");
        inventoryTable.clearSelection();
    }

    // ============================================================ SALES REPORT

    private JPanel buildSalesTab() {
        JTable table = new JTable(salesModel);
        table.setRowHeight(22);
        table.setDefaultRenderer(Double.class, new DefaultTableCellRenderer() {
            @Override protected void setValue(Object v) {
                setText(v instanceof Double ? String.format(Locale.US, "%.2f", (Double) v) : "");
                setHorizontalAlignment(RIGHT);
            }
        });
        table.setAutoCreateRowSorter(true);
        JButton refresh = new JButton("Refresh");
        refresh.addActionListener(e -> loadSales());
        salesSummary.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));

        JPanel south = new JPanel(new BorderLayout());
        south.add(salesSummary, BorderLayout.CENTER);
        south.add(refresh, BorderLayout.EAST);

        JPanel p = new JPanel(new BorderLayout(6, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        p.add(new JScrollPane(table), BorderLayout.CENTER);
        p.add(south, BorderLayout.SOUTH);
        return p;
    }

    private void loadSales() {
        try {
            List<SaleRecord> list = service.getStore().loadSales();
            salesModel.setData(list);
            double all = 0, today = 0;
            int todayBills = 0;
            for (SaleRecord s : list) {
                all += s.getTotal();
                if (s.getDateTime().toLocalDate().equals(LocalDate.now())) {
                    today += s.getTotal();
                    todayBills++;
                }
            }
            salesSummary.setText(String.format(Locale.US,
                    "Today: %d bill(s), Rs.%.2f     |     All time: %d bill(s), Rs.%.2f",
                    todayBills, today, list.size(), all));
        } catch (IOException e) {
            error("Could not read sales:\n" + e.getMessage());
        }
    }

    // ================================================================ COMMON

    private void refreshAll() {
        billingProducts.fireTableDataChanged();
        inventoryProducts.fireTableDataChanged();
        cartModel.fireTableDataChanged();
        BillingService.Totals t = service.totals();
        subtotalLabel.setText(money("Subtotal", t.subtotal));
        discountLabel.setText(t.discount > 0
                ? money("Discount (10%)", -t.discount)
                : "Discount: spend Rs." + (int) BillingService.DISCOUNT_THRESHOLD + "+ for 10% off");
        gstLabel.setText(money("GST", t.gst));
        grandLabel.setText(money("TOTAL", t.grandTotal));
    }

    private static String money(String label, double v) {
        return String.format(Locale.US, "%s: Rs.%.2f", label, v);
    }

    private void warn(String m)  { JOptionPane.showMessageDialog(this, m, "Notice", JOptionPane.WARNING_MESSAGE); }
    private void error(String m) { JOptionPane.showMessageDialog(this, m, "Error", JOptionPane.ERROR_MESSAGE); }

    // ============================================================ TABLE MODELS

    private class ProductTableModel extends AbstractTableModel {
        private final String[] cols = {"Code", "Name", "Price (Rs.)", "Stock", "GST %"};
        @Override public int getRowCount()    { return service == null ? 0 : service.getProducts().size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Class<?> getColumnClass(int c) {
            return c == 2 || c == 4 ? Double.class : c == 3 ? Integer.class : String.class;
        }
        @Override public Object getValueAt(int r, int c) {
            Product p = service.getProducts().get(r);
            switch (c) {
                case 0:  return p.getCode();
                case 1:  return p.getName();
                case 2:  return p.getPrice();
                case 3:  return p.getStock();
                default: return p.getGstPercent();
            }
        }
    }

    private class CartTableModel extends AbstractTableModel {
        private final String[] cols = {"Item", "Qty", "Price", "Total"};
        @Override public int getRowCount()    { return service == null ? 0 : service.getCart().size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Object getValueAt(int r, int c) {
            CartItem ci = service.getCart().get(r);
            switch (c) {
                case 0:  return ci.getProduct().getName();
                case 1:  return ci.getQuantity();
                case 2:  return String.format(Locale.US, "%.2f", ci.getProduct().getPrice());
                default: return String.format(Locale.US, "%.2f", ci.getLineTotal());
            }
        }
    }

    private static class SalesTableModel extends AbstractTableModel {
        private final String[] cols = {"Invoice", "Date & Time", "Customer", "Items", "Total (Rs.)"};
        private List<SaleRecord> data = new ArrayList<>();
        private final DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
        void setData(List<SaleRecord> d) { data = d; fireTableDataChanged(); }
        @Override public int getRowCount()    { return data.size(); }
        @Override public int getColumnCount() { return cols.length; }
        @Override public String getColumnName(int c) { return cols[c]; }
        @Override public Class<?> getColumnClass(int c) {
            return c == 3 ? Integer.class : c == 4 ? Double.class : String.class;
        }
        @Override public Object getValueAt(int r, int c) {
            SaleRecord s = data.get(r);
            switch (c) {
                case 0:  return s.getInvoiceNo();
                case 1:  return s.getDateTime().format(fmt);
                case 2:  return s.getCustomer();
                case 3:  return s.getItems();
                default: return s.getTotal();
            }
        }
    }

    /** Colours rows with low stock red. Works with sorted/filtered tables. */
    private class StockRenderer extends DefaultTableCellRenderer {
        private final JTable owner;
        StockRenderer(JTable owner) { this.owner = owner; }
        @Override
        public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean focus, int row, int col) {
            Component c = super.getTableCellRendererComponent(t, v, sel, focus, row, col);
            Product p = service.getProducts().get(owner.convertRowIndexToModel(row));
            if (!sel) c.setForeground(p.getStock() <= BillingService.LOW_STOCK ? new Color(200, 30, 30) : Color.BLACK);
            if (v instanceof Double && t.getColumnName(col).startsWith("Price")) {
                setText(String.format(Locale.US, "%.2f", (Double) v));
            }
            setHorizontalAlignment(v instanceof Number ? RIGHT : LEFT);
            return c;
        }
    }
}
