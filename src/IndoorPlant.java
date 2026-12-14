import java.time.LocalDate;

public class IndoorPlant extends Plant {
    public static final double POT_CHARGE = 30;

    public IndoorPlant(int id, String name, double price, int stock, int water, int fert,
                       LocalDate watered, LocalDate fertilized, String light) {
        super(id, name, price, stock, water, fert, watered, fertilized, light);
    }

    @Override public String getType() { return "Indoor"; }
    @Override public String getExtraLabel() { return "Light"; }

    /** Indoor plants are sold in a pot: +30 Tk for each plant. */
    @Override public double calculatePrice(int quantity) { return (getPrice() + POT_CHARGE) * quantity; }

    @Override public String getCareTips() {
        return "Keep away from direct sun. Water only when the top soil is dry.";
    }
}
