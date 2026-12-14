import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

/** Daily and monthly sales numbers. */
public class SalesReport {
    public static double salesOn(List<Order> orders, LocalDate day) {
        double sum = 0;
        for (Order o : orders) if (o.getDate().equals(day)) sum += o.getPayableAmount();
        return sum;
    }

    public static int ordersOn(List<Order> orders, LocalDate day) {
        int count = 0;
        for (Order o : orders) if (o.getDate().equals(day)) count++;
        return count;
    }

    public static double salesIn(List<Order> orders, YearMonth month) {
        double sum = 0;
        for (Order o : orders) if (YearMonth.from(o.getDate()).equals(month)) sum += o.getPayableAmount();
        return sum;
    }

    public static int ordersIn(List<Order> orders, YearMonth month) {
        int count = 0;
        for (Order o : orders) if (YearMonth.from(o.getDate()).equals(month)) count++;
        return count;
    }

    /** Plant name -> quantity sold in that month, best sellers first. */
    public static List<Map.Entry<String, Integer>> bestSellers(List<Order> orders, YearMonth month) {
        Map<String, Integer> sold = new HashMap<>();
        for (Order o : orders) {
            if (!YearMonth.from(o.getDate()).equals(month)) continue;
            for (OrderItem item : o.getItems()) sold.merge(item.getPlantName(), item.getQuantity(), Integer::sum);
        }
        List<Map.Entry<String, Integer>> list = new ArrayList<>(sold.entrySet());
        list.sort((a, b) -> b.getValue() - a.getValue());
        return list;
    }
}
