/** Raised when a billing or inventory rule is broken (not enough stock, duplicate code, ...). */
public class BillingException extends Exception {
    private static final long serialVersionUID = 1L;

    public BillingException(String message) {
        super(message);
    }
}
