import java.io.IOException;
import java.time.LocalDate;
import java.util.*;

/** The whole nursery: holds all data and saves it after every change. */
public class Nursery {
    private final FileManager files;
    private final Inventory inventory = new Inventory();
    private final List<Customer> customers = new ArrayList<>();
    private final List<Employee> employees = new ArrayList<>();
    private final List<Order> orders = new ArrayList<>();

    public Nursery(FileManager files) throws IOException {
        this.files = files;
        if (files.hasSavedData()) {
            for (Plant p : files.loadPlants()) inventory.add(p);
            customers.addAll(files.loadCustomers());
            employees.addAll(files.loadEmployees());
            orders.addAll(files.loadOrders());
        } else {
            addSampleData();
            saveAll();
        }
    }

    public Inventory getInventory() { return inventory; }
    public List<Customer> getCustomers() { return customers; }
    public List<Employee> getEmployees() { return employees; }

    /** Orders, newest first. */
    public List<Order> getOrders() {
        List<Order> list = new ArrayList<>(orders);
        list.sort((a, b) -> b.getId() - a.getId());
        return list;
    }

    public Order findOrder(int id) {
        for (Order o : orders) if (o.getId() == id) return o;
        return null;
    }

    public Customer findCustomer(int id) {
        for (Customer c : customers) if (c.getId() == id) return c;
        return null;
    }

    /** Phone numbers are compared by digits only, so "01711-000111" and "01711000111" match. */
    public Customer findCustomerByPhone(String phone) {
        String digits = phone.replaceAll("[^0-9]", "");
        if (digits.isEmpty()) return null;
        for (Customer c : customers) {
            if (c.getPhone().replaceAll("[^0-9]", "").equals(digits)) return c;
        }
        return null;
    }

    /** All orders of one customer (found by phone), newest first. */
    public List<Order> ordersOfPhone(String phone) {
        List<Order> result = new ArrayList<>();
        Customer c = findCustomerByPhone(phone);
        if (c == null) return result;
        for (Order o : getOrders()) if (o.getCustomerId() == c.getId()) result.add(o);
        return result;
    }

    /** Orders that came from the customer shop and are not paid yet. */
    public List<Order> newOnlineOrders() {
        List<Order> result = new ArrayList<>();
        for (Order o : getOrders()) if (o.isOnline() && !o.isPaid()) result.add(o);
        return result;
    }

    // ----- plants -----
    public synchronized Plant addPlant(String type, String name, double price, int stock, int water, int fert, String extra)
            throws IOException {
        LocalDate today = LocalDate.now();
        Plant p = FileManager.createPlant(type, inventory.nextId(), FileManager.clean(name), price, stock,
                water, fert, today, today, FileManager.clean(extra));
        inventory.add(p);
        files.savePlants(inventory.getAll());
        return p;
    }

    public synchronized void updatePlant(int id, String type, String name, double price, int stock, int water,
                                         int fert, String extra) throws IOException {
        Plant old = inventory.find(id);
        if (old == null) throw new IllegalArgumentException("Plant not found.");
        inventory.replace(FileManager.createPlant(type, id, FileManager.clean(name), price, stock, water, fert,
                old.getLastWatered(), old.getLastFertilized(), FileManager.clean(extra)));
        files.savePlants(inventory.getAll());
    }

    public synchronized void deletePlant(int id) throws IOException {
        inventory.delete(id);
        files.savePlants(inventory.getAll());
    }

    public synchronized void water(int id) throws IOException {
        Plant p = inventory.find(id);
        if (p != null) p.setLastWatered(LocalDate.now());
        files.savePlants(inventory.getAll());
    }

    public synchronized void fertilize(int id) throws IOException {
        Plant p = inventory.find(id);
        if (p != null) p.setLastFertilized(LocalDate.now());
        files.savePlants(inventory.getAll());
    }

    // ----- people -----
    public synchronized Customer addCustomer(String name, String phone, String address) throws IOException {
        int id = 1;
        for (Customer c : customers) id = Math.max(id, c.getId() + 1);
        Customer customer = new Customer(id, FileManager.clean(name), FileManager.clean(phone), FileManager.clean(address));
        customers.add(customer);
        files.saveCustomers(customers);
        return customer;
    }

    public synchronized void addEmployee(String name, String phone, String position, double salary) throws IOException {
        int id = 1;
        for (Employee e : employees) id = Math.max(id, e.getId() + 1);
        employees.add(new Employee(id, FileManager.clean(name), FileManager.clean(phone), FileManager.clean(position), salary, false));
        files.saveEmployees(employees);
    }

    public synchronized void removeCustomer(int id) throws IOException {
        customers.removeIf(c -> c.getId() == id);
        files.saveCustomers(customers);
    }

    public synchronized void removeEmployee(int id) throws IOException {
        employees.removeIf(e -> e.getId() == id);
        files.saveEmployees(employees);
    }

    // ----- orders -----
    /** quantities: plant id -> how many. Checks stock, makes the bill, reduces stock. */
    public synchronized Order createOrder(int customerId, String employeeName, Map<Integer, Integer> quantities,
                                          String source, boolean paid) throws IOException {
        Customer customer = null;
        for (Customer c : customers) if (c.getId() == customerId) customer = c;
        if (customer == null) throw new IllegalArgumentException("Please choose a customer.");
        checkStock(quantities);

        int id = 1;
        for (Order o : orders) id = Math.max(id, o.getId() + 1);
        Order order = new Order(id, customer.getId(), customer.getName(), FileManager.clean(employeeName),
                LocalDate.now(), source, paid);
        for (Map.Entry<Integer, Integer> e : quantities.entrySet()) {
            Plant p = inventory.find(e.getKey());
            order.addItem(new OrderItem(p.getId(), p.getName(), e.getValue(), p.calculatePrice(e.getValue())));
            p.reduceStock(e.getValue());
        }
        orders.add(order);
        files.savePlants(inventory.getAll());
        files.saveOrders(orders);
        return order;
    }

    /** Stops the order if nothing was chosen or if there is not enough stock. */
    private void checkStock(Map<Integer, Integer> quantities) {
        if (quantities.isEmpty()) throw new IllegalArgumentException("Please enter a quantity for at least one plant.");
        for (Map.Entry<Integer, Integer> e : quantities.entrySet()) {
            Plant p = inventory.find(e.getKey());
            if (p == null) throw new IllegalArgumentException("Plant not found.");
            if (e.getValue() > p.getStock()) throw new IllegalArgumentException("Only " + p.getStock() + " left of " + p.getName() + ".");
        }
    }

    /**
     * Order placed by a customer from the shop. If the phone number is new, the customer
     * is added to the customer list, so the admin sees all the customer's info.
     */
    public synchronized Order placeShopOrder(String name, String phone, String address, Map<Integer, Integer> quantities)
            throws IOException {
        checkStock(quantities);                                   // check first, so a failed order adds nobody
        Customer customer = findCustomerByPhone(phone);
        if (customer == null) {
            customer = addCustomer(name, phone, address);
        } else {
            customer.setName(FileManager.clean(name));           // keep the latest details
            if (!address.isBlank()) customer.setAddress(FileManager.clean(address));
            files.saveCustomers(customers);
        }
        return createOrder(customer.getId(), "Online Shop", quantities, "Online", false);
    }

    public synchronized void markPaid(int orderId) throws IOException {
        Order o = findOrder(orderId);
        if (o != null) o.markPaid();
        files.saveOrders(orders);
    }

    private void saveAll() throws IOException {
        files.savePlants(inventory.getAll());
        files.saveCustomers(customers);
        files.saveEmployees(employees);
        files.saveOrders(orders);
    }

    /** Some starting data so the pages are not empty on the first run. */
    private void addSampleData() {
        LocalDate t = LocalDate.now();
        inventory.add(new FlowerPlant(1, "Rose", 150, 40, 1, 15, t.minusDays(1), t.minusDays(10), "Red"));
        inventory.add(new FlowerPlant(2, "Marigold", 60, 4, 1, 20, t, t.minusDays(21), "Orange"));
        inventory.add(new FlowerPlant(3, "Hibiscus", 120, 18, 2, 30, t.minusDays(3), t.minusDays(5), "Pink"));
        inventory.add(new FruitPlant(4, "Mango Sapling", 350, 25, 3, 30, t.minusDays(1), t.minusDays(12), "Summer"));
        inventory.add(new FruitPlant(5, "Lemon Sapling", 220, 3, 2, 25, t.minusDays(2), t.minusDays(26), "All year"));
        inventory.add(new FruitPlant(6, "Guava Sapling", 250, 14, 3, 30, t, t.minusDays(3), "Monsoon"));
        inventory.add(new IndoorPlant(7, "Money Plant", 180, 30, 5, 30, t.minusDays(6), t.minusDays(8), "Low"));
        inventory.add(new IndoorPlant(8, "Snake Plant", 300, 5, 10, 45, t.minusDays(4), t.minusDays(40), "Low"));
        inventory.add(new IndoorPlant(9, "Peace Lily", 450, 9, 4, 30, t.minusDays(2), t.minusDays(15), "Medium"));

        customers.add(new Customer(1, "Rahim Uddin", "01711-000111", "Dhanmondi, Dhaka"));
        customers.add(new Customer(2, "Nusrat Jahan", "01822-000222", "Mirpur, Dhaka"));
        customers.add(new Customer(3, "Karim Ahmed", "01933-000333", "Savar, Dhaka"));

        // core team (project members)
        employees.add(new Employee(1, "Shimun Hasan Shawon", "01600-000001", "Manager", 30000, true));
        employees.add(new Employee(2, "Abdul Al Noman", "01600-000002", "Sales", 20000, true));
        employees.add(new Employee(3, "Abydur Rahman Nafees", "01600-000003", "Gardener", 18000, true));
        // other employees
        employees.add(new Employee(4, "Rafiq Islam", "01700-100004", "Delivery Man", 12000, false));
        employees.add(new Employee(5, "Sumaiya Akter", "01700-100005", "Cashier", 15000, false));
        employees.add(new Employee(6, "Jamal Hossain", "01700-100006", "Assistant Gardener", 13000, false));
        employees.add(new Employee(7, "Farhana Yasmin", "01700-100007", "Plant Care Helper", 12500, false));
        employees.add(new Employee(8, "Tanvir Ahmed", "01700-100008", "Security Guard", 11000, false));

        Order o1 = new Order(1, 1, "Rahim Uddin", "Abdul Al Noman", t.minusDays(2), "Counter", true);
        o1.addItem(new OrderItem(1, "Rose", 5, inventory.find(1).calculatePrice(5)));
        o1.addItem(new OrderItem(7, "Money Plant", 2, inventory.find(7).calculatePrice(2)));
        Order o2 = new Order(2, 2, "Nusrat Jahan", "Abdul Al Noman", t.minusDays(1), "Counter", true);
        o2.addItem(new OrderItem(4, "Mango Sapling", 12, inventory.find(4).calculatePrice(12)));
        Order o3 = new Order(3, 3, "Karim Ahmed", "Online Shop", t, "Online", false);
        o3.addItem(new OrderItem(9, "Peace Lily", 2, inventory.find(9).calculatePrice(2)));
        orders.add(o1);
        orders.add(o2);
        orders.add(o3);
    }
}
