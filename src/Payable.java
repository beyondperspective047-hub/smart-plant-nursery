/** Interface: something that can be paid for. */
public interface Payable {
    double getPayableAmount();
    boolean isPaid();
    void markPaid();
}
