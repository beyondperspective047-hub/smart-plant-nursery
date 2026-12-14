import java.time.LocalDate;

public class FruitPlant extends Plant {
    public FruitPlant(int id, String name, double price, int stock, int water, int fert,
                      LocalDate watered, LocalDate fertilized, String season) {
        super(id, name, price, stock, water, fert, watered, fertilized, season);
    }

    @Override public String getType() { return "Fruit"; }
    @Override public String getExtraLabel() { return "Season"; }

    /** Fruit saplings: 5% off when someone buys 10 or more. */
    @Override public double calculatePrice(int quantity) {
        double total = getPrice() * quantity;
        return quantity >= 10 ? total * 0.95 : total;
    }

    @Override public String getCareTips() {
        return "Needs full sun and deep watering. Add compost before the fruit season.";
    }
}
