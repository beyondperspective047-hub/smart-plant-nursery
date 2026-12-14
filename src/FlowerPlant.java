import java.time.LocalDate;

public class FlowerPlant extends Plant {
    public FlowerPlant(int id, String name, double price, int stock, int water, int fert,
                       LocalDate watered, LocalDate fertilized, String colour) {
        super(id, name, price, stock, water, fert, watered, fertilized, colour);
    }

    @Override public String getType() { return "Flower"; }
    @Override public String getExtraLabel() { return "Colour"; }

    /** Flowers: normal price x quantity. */
    @Override public double calculatePrice(int quantity) { return getPrice() * quantity; }

    @Override public String getCareTips() {
        return "Keep in 4-6 hours of sunlight. Remove dead flowers so new buds grow.";
    }
}
