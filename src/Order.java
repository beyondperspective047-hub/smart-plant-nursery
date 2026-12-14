import java.time.LocalDate;
import java.util.*;

/** A customer order. Bill and discount are calculated automatically. */
public class Order implements Payable {
    private final int id;
    private final int customerId;
    private final String customerName;
    private final String employeeName;
    private final LocalDate date;
    private final String source;      // "Online" = customer ordered from the shop, "Counter" = made by admin
    private final List<OrderItem> items = new ArrayList<>();
    private boolean paid;

    public Order(int id, int customerId, String customerName, String employeeName, LocalDate date,
                 String source, boolean paid) {
        this.id = id;
        this.customerId = customerId;
        this.customerName = customerName;
        this.employeeName = employeeName;
        this.date = date;
        this.source = source;
        this.paid = paid;
    }

    public String getSource() { return source; }
    public boolean isOnline() { return source.equals("Online"); }

    public void addItem(OrderItem item) { items.add(item); }

    public double getSubtotal() {
        double sum = 0;
        for (OrderItem item : items) sum += item.getAmount();
        return sum;
    }

    /** 10% discount from 5000 Tk, 5% from 2000 Tk. */
    public int getDiscountPercent() {
        if (getSubtotal() >= 5000) return 10;
        if (getSubtotal() >= 2000) return 5;
        return 0;
    }

    public double getDiscount() { return getSubtotal() * getDiscountPercent() / 100.0; }

    public int getTotalQuantity() {
        int count = 0;
        for (OrderItem item : items) count += item.getQuantity();
        return count;
    }

    @Override public double getPayableAmount() { return getSubtotal() - getDiscount(); }
    @Override public boolean isPaid() { return paid; }
    @Override public void markPaid() { paid = true; }

    public int getId() { return id; }
    public int getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getEmployeeName() { return employeeName; }
    public LocalDate getDate() { return date; }
    public List<OrderItem> getItems() { return items; }
}
