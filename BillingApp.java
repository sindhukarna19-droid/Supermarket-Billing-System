import javax.swing.*;
import java.nio.file.Paths;

/** The application window. All the real work is done by BillingPanel. */
public class BillingApp extends JFrame {

    public BillingApp() {
        super(BillingService.SHOP_NAME + " - Billing System");
        add(new BillingPanel(Paths.get("shopdata")));
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(980, 600);
        setLocationRelativeTo(null);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { }
            new BillingApp().setVisible(true);
        });
    }
}
