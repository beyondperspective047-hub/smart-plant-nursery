import java.time.LocalDate;

/** Abstract plant. Every plant type has its own price rule and care tips. */
public abstract class Plant {
    public static final int LOW_STOCK_LIMIT = 5;

    private final int id;
    private String name;
    private double price;
    private int stock;
    private int waterEveryDays;
    private int fertilizeEveryDays;
    private LocalDate lastWatered;
    private LocalDate lastFertilized;
    private String extra;   // colour for flowers, season for fruit, light need for indoor

    protected Plant(int id, String name, double price, int stock, int waterEveryDays,
                    int fertilizeEveryDays, LocalDate lastWatered, LocalDate lastFertilized, String extra) {
        this.id = id;
        this.name = name;
        this.price = price;
        this.stock = stock;
        this.waterEveryDays = Math.max(1, waterEveryDays);
        this.fertilizeEveryDays = Math.max(1, fertilizeEveryDays);
        this.lastWatered = lastWatered;
        this.lastFertilized = lastFertilized;
        this.extra = extra;
    }

    public abstract String getType();
    public abstract String getExtraLabel();
    public abstract double calculatePrice(int quantity);   // polymorphism
    public abstract String getCareTips();                  // polymorphism

    public boolean isLowStock() { return stock <= LOW_STOCK_LIMIT; }

    public void reduceStock(int quantity) {
        if (quantity > stock) throw new IllegalArgumentException("Only " + stock + " left of " + name + ".");
        stock -= quantity;
    }

    public LocalDate nextWatering() { return lastWatered.plusDays(waterEveryDays); }
    public LocalDate nextFertilizing() { return lastFertilized.plusDays(fertilizeEveryDays); }

    public int getId() { return id; }
    public String getName() { return name; }
    public double getPrice() { return price; }
    public int getStock() { return stock; }
    public int getWaterEveryDays() { return waterEveryDays; }
    public int getFertilizeEveryDays() { return fertilizeEveryDays; }
    public LocalDate getLastWatered() { return lastWatered; }
    public LocalDate getLastFertilized() { return lastFertilized; }
    public String getExtra() { return extra; }
    public void setLastWatered(LocalDate date) { this.lastWatered = date; }
    public void setLastFertilized(LocalDate date) { this.lastFertilized = date; }
}
