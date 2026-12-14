import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.*;

/** Saves data to text files and loads it back. One line = one record, fields split by '|'. */
public class FileManager {
    private final Path folder;

    public FileManager(Path folder) { this.folder = folder; }
    public Path getFolder() { return folder; }
    public boolean hasSavedData() { return Files.exists(folder.resolve("plants.txt")); }

    /** Remove the characters we use as separators, so user text cannot break the files. */
    public static String clean(String text) {
        if (text == null) return "";
        return text.replace("|", "/").replace(";", ",").replace("~", "-").replace("\n", " ").trim();
    }

    public static Plant createPlant(String type, int id, String name, double price, int stock, int water,
                                    int fert, LocalDate watered, LocalDate fertilized, String extra) {
        switch (type) {
            case "Fruit":  return new FruitPlant(id, name, price, stock, water, fert, watered, fertilized, extra);
            case "Indoor": return new IndoorPlant(id, name, price, stock, water, fert, watered, fertilized, extra);
            default:       return new FlowerPlant(id, name, price, stock, water, fert, watered, fertilized, extra);
        }
    }

    // ----- saving -----
    public void savePlants(List<Plant> plants) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Plant p : plants) {
            lines.add(p.getType() + "|" + p.getId() + "|" + clean(p.getName()) + "|" + p.getPrice() + "|"
                    + p.getStock() + "|" + p.getWaterEveryDays() + "|" + p.getFertilizeEveryDays() + "|"
                    + p.getLastWatered() + "|" + p.getLastFertilized() + "|" + clean(p.getExtra()));
        }
        write("plants.txt", lines);
    }

    public void saveCustomers(List<Customer> customers) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Customer c : customers) {
            lines.add(c.getId() + "|" + clean(c.getName()) + "|" + clean(c.getPhone()) + "|" + clean(c.getAddress()));
        }
        write("customers.txt", lines);
    }

    public void saveEmployees(List<Employee> employees) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Employee e : employees) {
            lines.add(e.getId() + "|" + clean(e.getName()) + "|" + clean(e.getPhone()) + "|"
                    + clean(e.getPosition()) + "|" + e.getSalary() + "|" + e.isCoreTeam());
        }
        write("employees.txt", lines);
    }

    public void saveOrders(List<Order> orders) throws IOException {
        List<String> lines = new ArrayList<>();
        for (Order o : orders) {
            StringBuilder items = new StringBuilder();
            for (OrderItem i : o.getItems()) {
                if (items.length() > 0) items.append(";");
                items.append(i.getPlantId()).append("~").append(clean(i.getPlantName()))
                     .append("~").append(i.getQuantity()).append("~").append(i.getAmount());
            }
            lines.add(o.getId() + "|" + o.getCustomerId() + "|" + clean(o.getCustomerName()) + "|"
                    + clean(o.getEmployeeName()) + "|" + o.getDate() + "|" + o.getSource() + "|" + o.isPaid() + "|" + items);
        }
        write("orders.txt", lines);
    }

    // ----- loading -----
    public List<Plant> loadPlants() throws IOException {
        List<Plant> list = new ArrayList<>();
        for (String line : read("plants.txt")) {
            String[] f = line.split("\\|", -1);
            list.add(createPlant(f[0], Integer.parseInt(f[1]), f[2], Double.parseDouble(f[3]),
                    Integer.parseInt(f[4]), Integer.parseInt(f[5]), Integer.parseInt(f[6]),
                    LocalDate.parse(f[7]), LocalDate.parse(f[8]), f[9]));
        }
        return list;
    }

    public List<Customer> loadCustomers() throws IOException {
        List<Customer> list = new ArrayList<>();
        for (String line : read("customers.txt")) {
            String[] f = line.split("\\|", -1);
            list.add(new Customer(Integer.parseInt(f[0]), f[1], f[2], f[3]));
        }
        return list;
    }

    public List<Employee> loadEmployees() throws IOException {
        List<Employee> list = new ArrayList<>();
        for (String line : read("employees.txt")) {
            String[] f = line.split("\\|", -1);
            list.add(new Employee(Integer.parseInt(f[0]), f[1], f[2], f[3], Double.parseDouble(f[4]),
                    Boolean.parseBoolean(f[5])));
        }
        return list;
    }

    public List<Order> loadOrders() throws IOException {
        List<Order> list = new ArrayList<>();
        for (String line : read("orders.txt")) {
            String[] f = line.split("\\|", -1);
            Order o = new Order(Integer.parseInt(f[0]), Integer.parseInt(f[1]), f[2], f[3],
                    LocalDate.parse(f[4]), f[5], Boolean.parseBoolean(f[6]));
            if (!f[7].isEmpty()) {
                for (String item : f[7].split(";")) {
                    String[] p = item.split("~", -1);
                    o.addItem(new OrderItem(Integer.parseInt(p[0]), p[1], Integer.parseInt(p[2]), Double.parseDouble(p[3])));
                }
            }
            list.add(o);
        }
        return list;
    }

    private void write(String fileName, List<String> lines) throws IOException {
        Files.createDirectories(folder);
        Path temp = folder.resolve(fileName + ".tmp");
        Files.write(temp, lines, StandardCharsets.UTF_8);
        Files.move(temp, folder.resolve(fileName), StandardCopyOption.REPLACE_EXISTING);
    }

    private List<String> read(String fileName) throws IOException {
        Path file = folder.resolve(fileName);
        List<String> lines = new ArrayList<>();
        if (!Files.exists(file)) return lines;
        for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            if (!line.isBlank()) lines.add(line);
        }
        return lines;
    }
}
