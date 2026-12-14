public class OrderItem {
    private final int plantId;
    private final String plantName;
    private final int quantity;
    private final double amount;

    public OrderItem(int plantId, String plantName, int quantity, double amount) {
        this.plantId = plantId;
        this.plantName = plantName;
        this.quantity = quantity;
        this.amount = amount;
    }

    public int getPlantId() { return plantId; }
    public String getPlantName() { return plantName; }
    public int getQuantity() { return quantity; }
    public double getAmount() { return amount; }
}
