/*
 * =====================================================================
 *  Smart Plant Nursery Management System  -  Web Application
 * =====================================================================
 *  Team:  Abdul Al Noman      (252-15-766)
 *         Shimun Hasan Shawon (252-15-047)
 *         Abydur Rahman Nafees (252-15-405)
 *
 *  100% Java. No Tomcat, no Maven, no extra library.
 *  It uses the small web server that comes inside the JDK
 *  (com.sun.net.httpserver.HttpServer).
 *
 *  The code is split into one file per class (all 18 files go in the same src folder):
 *   Main            - starts the program
 *   Model           - Payable, Person, Customer, Employee, Plant, FlowerPlant,
 *                     FruitPlant, IndoorPlant, OrderItem, Order
 *   Logic           - Inventory, CareTask, WateringSchedule, SalesReport,
 *                     FileManager, Nursery
 *   Web             - WebApp (web server, admin login, all pages)
 *
 *  HOW TO RUN (IntelliJ IDEA):
 *   1. New Project -> Java -> Build system: IntelliJ -> Create
 *   2. Put all 18 .java files into the src folder (replace the old Main.java)
 *   3. Open Main.java and click the green Run button next to main()
 *   4. Open http://localhost:8080 in your browser
 *  Needs Java 17 or newer. Keep the program running while you use the site.
 *
 *  TWO PARTS:
 *   CUSTOMER  (http://localhost:8080/shop)
 *     - see all plants with price and care tips
 *     - place an order (name, phone, address + quantities)
 *     - see the bill and track "My Orders" with the phone number
 *   ADMIN     (http://localhost:8080/admin)   user: admin   password: admin1234
 *     - every customer order and customer info arrives here automatically
 *     - plant inventory (add / update / delete / search), low stock alert
 *     - orders with automatic bill and discount, mark as paid
 *     - smart watering & fertilizer reminders
 *     - customers and staff, daily / monthly sales report
 *  All data is saved to text files.
 *
 *  OOP CONCEPTS USED:
 *   Class & Object  -> Plant, Customer, Order ...
 *   Inheritance     -> Person -> Customer, Employee
 *                      Plant  -> FlowerPlant, FruitPlant, IndoorPlant
 *   Abstraction     -> abstract classes Person and Plant
 *   Polymorphism    -> calculatePrice() and getCareTips() are overridden
 *   Encapsulation   -> private fields with getters and setters
 *   Interface       -> Payable (implemented by Order)
 * =====================================================================
 */

import java.io.IOException;
import java.nio.file.Paths;

public class Main {
    public static void main(String[] args) throws IOException {
        int port = 8080;
        FileManager fileManager = new FileManager(Paths.get(System.getProperty("user.home"), "SmartNurseryAppData"));
        Nursery nursery = new Nursery(fileManager);
        WebApp app = new WebApp(nursery);
        app.start(port);

        System.out.println("=============================================");
        System.out.println("  Smart Plant Nursery is running!");
        System.out.println("  Open in browser:  http://localhost:" + port);
        System.out.println("  Customer shop:    http://localhost:" + port + "/shop");
        System.out.println("  Admin panel:      http://localhost:" + port + "/admin");
        System.out.println("  Admin login:      admin / admin1234");
        System.out.println("  Data folder:      " + fileManager.getFolder());
        System.out.println("=============================================");
    }
}
