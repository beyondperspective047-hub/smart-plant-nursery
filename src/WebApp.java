import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * The web application: the built-in Java web server and all the pages.
 *  Part 1: CUSTOMER  -> /shop, /shop/receipt, /shop/orders
 *  Part 2: ADMIN     -> /admin/login, /admin, /admin/plants, /admin/orders,
 *                       /admin/care, /admin/people, /admin/reports
 */
public class WebApp {
    private static final String ADMIN_USER = "admin";
    private static final String ADMIN_PASSWORD = "admin1234";

    private final Nursery nursery;
    private final Set<String> adminSessions = new HashSet<>();   // logged-in admin browsers
    private final SecureRandom random = new SecureRandom();

    public WebApp(Nursery nursery) { this.nursery = nursery; }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        server.createContext("/", this::handle);   // every URL comes to handle()
        server.start();
    }

    /** Reads the request, checks the admin login, finds the right page, and sends the answer. */
    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        Map<String, String> params = readParams(exchange);
        boolean isPost = exchange.getRequestMethod().equalsIgnoreCase("POST");
        try {
            // ---- admin pages need a login ----
            boolean adminPage = path.startsWith("/admin") && !path.equals("/admin/login");
            if (adminPage && !isAdminLoggedIn(exchange)) {
                redirect(exchange, "/admin/login");
                return;
            }

            // ---- forms (POST) ----
            if (isPost) {
                if (path.equals("/admin/login")) {
                    login(exchange, params);
                    return;
                }
                String goTo = path.equals("/shop") ? placeOrderFromShop(params) : handleAdminForm(path, params);
                redirect(exchange, goTo);
                return;
            }

            // ---- pages (GET) ----
            switch (path) {
                case "/":              send(exchange, 200, "text/html", homePage(params)); break;
                case "/style.css":     send(exchange, 200, "text/css", CSS); break;
                // customer part
                case "/shop":          send(exchange, 200, "text/html", shopPage(params)); break;
                case "/shop/receipt":  send(exchange, 200, "text/html", receiptPage(params)); break;
                case "/shop/orders":   send(exchange, 200, "text/html", myOrdersPage(params)); break;
                // admin part
                case "/admin/login":   send(exchange, 200, "text/html", loginPage(params)); break;
                case "/admin/logout":  logout(exchange); break;
                case "/admin":         send(exchange, 200, "text/html", dashboardPage(params)); break;
                case "/admin/plants":  send(exchange, 200, "text/html", plantsPage(params)); break;
                case "/admin/orders":  send(exchange, 200, "text/html", ordersPage(params)); break;
                case "/admin/care":    send(exchange, 200, "text/html", carePage(params)); break;
                case "/admin/people":  send(exchange, 200, "text/html", peoplePage(params)); break;
                case "/admin/reports": send(exchange, 200, "text/html", reportsPage(params)); break;
                default:               send(exchange, 404, "text/html", customerLayout("Page not found", "", params,
                                               card("Not found", "<p><a href='/'>Go to the home page</a></p>")));
            }
        } catch (IllegalArgumentException e) {
            // a form had a mistake: go back and show the message in red
            redirect(exchange, path + "?err=" + encode(e.getMessage()));
        } catch (Exception e) {
            e.printStackTrace();
            send(exchange, 500, "text/html", customerLayout("Error", "", params, card("Something went wrong", esc(e.toString()))));
        }
    }

    // =================================================================
    //  ADMIN LOGIN  (a random key is saved in a browser cookie)
    // =================================================================
    private void login(HttpExchange exchange, Map<String, String> p) throws IOException {
        String user = p.getOrDefault("username", "").trim();
        String pass = p.getOrDefault("password", "");
        if (!user.equals(ADMIN_USER) || !pass.equals(ADMIN_PASSWORD)) {
            redirect(exchange, "/admin/login?err=" + encode("Wrong user ID or password."));
            return;
        }
        String key = Long.toHexString(random.nextLong()) + Long.toHexString(random.nextLong());
        synchronized (adminSessions) { adminSessions.add(key); }
        exchange.getResponseHeaders().add("Set-Cookie", "adminKey=" + key + "; Path=/; HttpOnly");
        redirect(exchange, "/admin?msg=" + encode("Welcome, admin!"));
    }

    private void logout(HttpExchange exchange) throws IOException {
        synchronized (adminSessions) { adminSessions.remove(readCookie(exchange, "adminKey")); }
        exchange.getResponseHeaders().add("Set-Cookie", "adminKey=; Path=/; Max-Age=0");
        redirect(exchange, "/?msg=" + encode("You are logged out."));
    }

    private boolean isAdminLoggedIn(HttpExchange exchange) {
        String key = readCookie(exchange, "adminKey");
        synchronized (adminSessions) { return key != null && adminSessions.contains(key); }
    }

    private static String readCookie(HttpExchange exchange, String name) {
        String header = exchange.getRequestHeaders().getFirst("Cookie");
        if (header == null) return null;
        for (String part : header.split(";")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) return kv[1];
        }
        return null;
    }

    // =================================================================
    //  HOME PAGE  -  choose Customer or Admin
    // =================================================================
    private String homePage(Map<String, String> p) {
        String body = "<div class='grid'>"
                + "<section class='card choice'><div class='big'>&#128722;</div><h2>I am a Customer</h2>"
                + "<p class='muted'>Browse our plants, see prices and care tips, and place an order.</p>"
                + "<a class='btn' href='/shop'>Go to the shop</a></section>"
                + "<section class='card choice'><div class='big'>&#128274;</div><h2>I am the Admin</h2>"
                + "<p class='muted'>Manage plants, orders, watering, customers, staff and sales reports.</p>"
                + "<a class='btn' href='/admin'>Admin login</a></section></div>";
        return customerLayout("Welcome to Smart Plant Nursery", "/", p, body);
    }

    // =================================================================
    //  PART 1: CUSTOMER PAGES
    // =================================================================
    private String shopPage(Map<String, String> p) {
        StringBuilder html = new StringBuilder("<form method='post' action='/shop'>");
        html.append("<p class='muted'>Write how many you want under each plant, fill in your details, ")
            .append("and press <b>Place order</b>. Discount: 5% from 2,000 Tk, 10% from 5,000 Tk.</p>");

        html.append("<div class='plants'>");
        for (Plant pl : nursery.getInventory().getAll()) {
            boolean soldOut = pl.getStock() == 0;
            html.append("<div class='plant card'>").append(typeBadge(pl.getType()))
                .append("<h3>").append(esc(pl.getName())).append("</h3>")
                .append("<div class='price'>").append(money(pl.getPrice())).append("</div>")
                .append("<small class='muted'>").append(pl.getExtraLabel()).append(": ").append(esc(pl.getExtra()))
                .append(" &middot; ").append(priceRule(pl)).append("</small>")
                .append("<p class='tip'>").append(esc(pl.getCareTips())).append("</p>");
            if (soldOut) {
                html.append(badge("Sold out", "red"));
            } else {
                html.append("<div class='buy'><span>").append(pl.isLowStock() ? badge("Only " + pl.getStock() + " left", "orange")
                            : badge("In stock", "green"))
                    .append("</span><input class='qty' type='number' min='0' max='").append(pl.getStock())
                    .append("' name='qty_").append(pl.getId()).append("' value='0'></div>");
            }
            html.append("</div>");
        }
        html.append("</div>");

        html.append(card("Your details",
                "<div class='three'>" + input("Your name", "name", "", "text") + input("Phone number", "phone", "", "text")
                + input("Address", "address", "", "text") + "</div>"
                + "<p class='muted'>Payment: cash on delivery or when you pick up from the nursery.</p>"
                + "<button class='btn'>Place order</button>"));
        html.append("</form>");
        return customerLayout("Plant Shop", "/shop", p, html.toString());
    }

    private static String priceRule(Plant pl) {
        switch (pl.getType()) {
            case "Fruit":  return "5% off for 10 or more";
            case "Indoor": return "+30 Tk pot each";
            default:       return "price per plant";
        }
    }

    private String placeOrderFromShop(Map<String, String> p) throws IOException {
        String name = required(p, "name", "Your name");
        String phone = required(p, "phone", "Phone number");
        if (phone.replaceAll("[^0-9]", "").length() < 6) throw new IllegalArgumentException("Please enter a valid phone number.");
        Order order = nursery.placeShopOrder(name, phone, p.getOrDefault("address", ""), readQuantities(p));
        return "/shop/receipt?id=" + order.getId() + "&phone=" + encode(phone)
                + "&msg=" + encode("Thank you! Your order has been sent to the nursery.");
    }

    /** The customer sees the bill only when the phone number matches the order. */
    private String receiptPage(Map<String, String> p) {
        Order order = nursery.findOrder(toInt(p.get("id"), 0));
        Customer owner = nursery.findCustomerByPhone(p.getOrDefault("phone", ""));
        if (order == null || owner == null || order.getCustomerId() != owner.getId()) {
            return customerLayout("Order not found", "/shop/orders", p,
                    card("Order not found", "<p>Please check <a href='/shop/orders'>My Orders</a> with your phone number.</p>"));
        }
        String back = "<a class='btn light' href='/shop/orders?phone=" + encode(owner.getPhone()) + "'>&larr; My orders</a> "
                + "<a class='btn' href='/shop'>Order more plants</a>";
        return customerLayout("Your bill - Order #" + order.getId(), "/shop/orders", p, billCard(order, back));
    }

    private String myOrdersPage(Map<String, String> p) {
        String phone = p.getOrDefault("phone", "").trim();
        StringBuilder html = new StringBuilder("<form method='get' action='/shop/orders' class='toolbar'>")
                .append("<div class='grow'><label>Your phone number</label><input name='phone' value='").append(esc(phone))
                .append("' placeholder='e.g. 01711-000111'></div><button class='btn'>Show my orders</button></form>");

        if (!phone.isEmpty()) {
            List<Order> orders = nursery.ordersOfPhone(phone);
            StringBuilder t = new StringBuilder("<table><tr><th>#</th><th>Date</th><th class='r'>Plants</th>"
                    + "<th class='r'>Total</th><th>Status</th><th></th></tr>");
            for (Order o : orders) {
                t.append("<tr><td>#").append(o.getId()).append("</td><td>").append(o.getDate()).append("</td><td class='r'>")
                 .append(o.getTotalQuantity()).append("</td><td class='r'>").append(money(o.getPayableAmount())).append("</td><td>")
                 .append(o.isPaid() ? badge("Paid", "green") : badge("Payment due", "orange"))
                 .append("</td><td><a class='btn small light' href='/shop/receipt?id=").append(o.getId())
                 .append("&phone=").append(encode(phone)).append("'>View bill</a></td></tr>");
            }
            if (orders.isEmpty()) t.append("<tr><td colspan='6' class='muted'>No orders found for this phone number.</td></tr>");
            html.append(card("Orders for " + esc(phone), t + "</table>"));
        }
        return customerLayout("My Orders", "/shop/orders", p, card("Find your orders", html.toString()));
    }

    // =================================================================
    //  PART 2: ADMIN PAGES
    // =================================================================
    private String loginPage(Map<String, String> p) {
        String form = "<form method='post' action='/admin/login'>"
                + input("User ID", "username", "", "text")
                + "<div><label>Password</label><input type='password' name='password'></div>"
                + "<p><button class='btn'>Log in</button></p></form>";
        return customerLayout("Admin Login", "/admin", p, "<div class='login'>" + card("&#128274; Admin login", form) + "</div>");
    }

    private String dashboardPage(Map<String, String> p) {
        Inventory inv = nursery.getInventory();
        List<Order> orders = nursery.getOrders();
        List<Order> online = nursery.newOnlineOrders();
        List<Plant> lowStock = inv.getLowStock();
        List<CareTask> due = WateringSchedule.dueToday(inv.getAll());
        LocalDate today = LocalDate.now();

        StringBuilder html = new StringBuilder("<div class='stats'>");
        html.append(stat("New online orders", "" + online.size(), "from customers, not paid yet", online.isEmpty() ? "" : "orange"));
        html.append(stat("Plant types", "" + inv.getAll().size(), inv.getTotalStock() + " plants in stock", ""));
        html.append(stat("Low stock", "" + lowStock.size(), "5 or fewer left", lowStock.isEmpty() ? "" : "red"));
        html.append(stat("Care due today", "" + due.size(), "water / fertilize", due.isEmpty() ? "" : "orange"));
        html.append(stat("Today's sales", money(SalesReport.salesOn(orders, today)), SalesReport.ordersOn(orders, today) + " orders", "blue"));
        html.append(stat("This month", money(SalesReport.salesIn(orders, YearMonth.now())), SalesReport.ordersIn(orders, YearMonth.now()) + " orders", "blue"));
        html.append("</div>");

        html.append(card("&#128722; New orders from the customer shop",
                online.isEmpty() ? "<p class='muted'>No new online orders.</p>" : orderTable(online)));

        html.append("<div class='grid'>");
        StringBuilder low = new StringBuilder();
        if (lowStock.isEmpty()) low.append("<p class='muted'>All plants have enough stock.</p>");
        for (Plant pl : lowStock) {
            low.append("<div class='row'><span>").append(typeBadge(pl.getType())).append(" <b>").append(esc(pl.getName()))
               .append("</b></span><span>").append(badge(pl.getStock() + " left", "red"))
               .append(" <a class='btn small light' href='/admin/plants?edit=").append(pl.getId()).append("'>Restock</a></span></div>");
        }
        html.append(card("&#9888; Low stock alert", low.toString()));

        StringBuilder care = new StringBuilder();
        if (due.isEmpty()) care.append("<p class='muted'>Nothing to do today. All plants are cared for.</p>");
        for (CareTask t : due) {
            long late = -t.daysLeft();
            care.append("<div class='row'><span>").append(t.isWater() ? "&#128167; Water " : "&#127793; Fertilize ")
                .append("<b>").append(esc(t.getPlant().getName())).append("</b></span>")
                .append(late > 0 ? badge(late + " day(s) late", "red") : badge("today", "orange")).append("</div>");
        }
        care.append("<p><a class='btn small light' href='/admin/care'>Open care schedule</a></p>");
        html.append(card("&#128167; Care due today", care.toString())).append("</div>");

        html.append(card("Recent orders", orderTable(orders.subList(0, Math.min(5, orders.size())))
                + "<p><a class='btn' href='/admin/orders'>All orders / new order</a></p>"));
        return adminLayout("Admin Dashboard", "/admin", p, html.toString());
    }

    private String plantsPage(Map<String, String> p) {
        String q = p.getOrDefault("q", "").trim();
        String type = p.getOrDefault("type", "");
        Plant editing = nursery.getInventory().find(toInt(p.get("edit"), 0));

        StringBuilder list = new StringBuilder();
        list.append("<form method='get' action='/admin/plants' class='toolbar'>")
            .append("<div class='grow'><label>Search by name, colour, season or light</label>")
            .append("<input name='q' value='").append(esc(q)).append("' placeholder='e.g. rose, summer'></div>")
            .append("<div><label>Type</label>").append(typeSelect(type, true)).append("</div>")
            .append("<button class='btn'>Search</button></form>");

        list.append("<table><tr><th>ID</th><th>Plant</th><th>Type</th><th class='r'>Price</th>")
            .append("<th class='r'>Stock</th><th>Next water</th><th></th></tr>");
        List<Plant> plants = nursery.getInventory().search(q, type);
        for (Plant pl : plants) {
            list.append("<tr").append(pl.isLowStock() ? " class='low'" : "").append("><td>").append(pl.getId())
                .append("</td><td><b>").append(esc(pl.getName())).append("</b><br><small class='muted'>")
                .append(pl.getExtraLabel()).append(": ").append(esc(pl.getExtra())).append("</small></td><td>")
                .append(typeBadge(pl.getType())).append("</td><td class='r'>").append(money(pl.getPrice()))
                .append("</td><td class='r'>").append(pl.getStock()).append(pl.isLowStock() ? " " + badge("Low", "red") : "")
                .append("</td><td>").append(pl.nextWatering()).append("</td><td><a class='btn small light' href='/admin/plants?edit=")
                .append(pl.getId()).append("'>Edit</a></td></tr>");
        }
        if (plants.isEmpty()) list.append("<tr><td colspan='7' class='muted'>No plants found.</td></tr>");
        list.append("</table>");

        StringBuilder side = new StringBuilder(plantForm(editing));
        if (editing != null) {
            side.append(card("Care tips", "<p>" + esc(editing.getCareTips()) + "</p>"));
            side.append(card("Delete plant", button("/admin/plants", "delete", editing.getId(), "Delete " + editing.getName(), "danger")));
        } else {
            side.append(card("Price rules", "<div class='row'>" + typeBadge("Flower") + "<span>price x quantity</span></div>"
                    + "<div class='row'>" + typeBadge("Fruit") + "<span>5% off for 10 or more</span></div>"
                    + "<div class='row'>" + typeBadge("Indoor") + "<span>+30 Tk pot per plant</span></div>"));
        }
        return adminLayout("Plant Inventory", "/admin/plants", p,
                "<div class='grid wide'>" + card("All plants", list.toString()) + "<div>" + side + "</div></div>");
    }

    private String plantForm(Plant pl) {
        boolean edit = pl != null;
        String html = "<form method='post' action='/admin/plants'>"
                + "<input type='hidden' name='action' value='" + (edit ? "update" : "add") + "'>"
                + (edit ? "<input type='hidden' name='id' value='" + pl.getId() + "'>" : "")
                + input("Plant name", "name", edit ? pl.getName() : "", "text")
                + "<label>Type</label>" + typeSelect(edit ? pl.getType() : "Flower", false)
                + input("Colour / season / light", "extra", edit ? pl.getExtra() : "", "text")
                + "<div class='two'>"
                + input("Price (Tk)", "price", edit ? plain(pl.getPrice()) : "", "number")
                + input("Stock", "stock", edit ? "" + pl.getStock() : "", "number")
                + input("Water every (days)", "water", edit ? "" + pl.getWaterEveryDays() : "2", "number")
                + input("Fertilize every (days)", "fert", edit ? "" + pl.getFertilizeEveryDays() : "30", "number")
                + "</div><button class='btn'>" + (edit ? "Save changes" : "Add plant") + "</button>"
                + (edit ? " <a class='btn light' href='/admin/plants'>Cancel</a>" : "") + "</form>";
        return card(edit ? "Edit plant #" + pl.getId() : "Add a new plant", html);
    }

    private String ordersPage(Map<String, String> p) {
        Order view = nursery.findOrder(toInt(p.get("view"), 0));
        if (view != null) {
            String actions = "<a class='btn light' href='/admin/orders'>&larr; Back to orders</a> "
                    + (view.isPaid() ? "" : button("/admin/orders", "pay", view.getId(), "Mark as paid", ""));
            return adminLayout("Bill - Order #" + view.getId(), "/admin/orders", p, billCard(view, actions));
        }

        StringBuilder form = new StringBuilder("<form method='post' action='/admin/orders'>")
                .append("<input type='hidden' name='action' value='create'><div class='two'><div><label>Customer</label>")
                .append("<select name='customer'><option value=''>Choose customer...</option>");
        for (Customer c : nursery.getCustomers()) {
            form.append("<option value='").append(c.getId()).append("'>").append(esc(c.getName())).append("</option>");
        }
        form.append("</select><small><a href='/admin/people'>+ add new customer</a></small></div>")
            .append("<div><label>Served by</label><select name='employee'>");
        for (Employee e : nursery.getEmployees()) form.append("<option>").append(esc(e.getName())).append("</option>");
        form.append("</select></div></div><table><tr><th>Plant</th><th class='r'>Price</th><th class='r'>In stock</th><th>Qty</th></tr>");
        for (Plant pl : nursery.getInventory().getAll()) {
            if (pl.getStock() == 0) continue;
            form.append("<tr><td>").append(typeBadge(pl.getType())).append(" ").append(esc(pl.getName()))
                .append("</td><td class='r'>").append(money(pl.getPrice())).append("</td><td class='r'>").append(pl.getStock())
                .append("</td><td><input class='qty' type='number' min='0' max='").append(pl.getStock())
                .append("' name='qty_").append(pl.getId()).append("' value='0'></td></tr>");
        }
        form.append("</table><p><label class='check'><input type='checkbox' name='paid' checked> Paid now</label></p>")
            .append("<p class='muted'>Discount is automatic: 5% from 2,000 Tk, 10% from 5,000 Tk.</p>")
            .append("<button class='btn'>Create order &amp; bill</button></form>");

        return adminLayout("Orders & Billing", "/admin/orders", p,
                card("All orders (online + counter)", orderTable(nursery.getOrders()))
                + card("New counter order (customer at the nursery)", form.toString()));
    }

    private String carePage(Map<String, String> p) {
        List<Plant> plants = nursery.getInventory().getAll();
        StringBuilder due = new StringBuilder("<table><tr><th>Task</th><th>Plant</th><th>Due</th><th></th></tr>");
        StringBuilder soon = new StringBuilder("<table><tr><th>Task</th><th>Plant</th><th>Date</th><th>In</th></tr>");
        int dueCount = 0, soonCount = 0;

        for (CareTask t : WateringSchedule.allTasks(plants)) {
            String task = t.isWater() ? "&#128167; Water" : "&#127793; Fertilize";
            long left = t.daysLeft();
            if (t.isDue()) {
                dueCount++;
                due.append("<tr><td>").append(task).append("</td><td><b>").append(esc(t.getPlant().getName()))
                   .append("</b></td><td>").append(left < 0 ? badge(-left + " day(s) late", "red") : badge("Today", "orange"))
                   .append("</td><td>").append(button("/admin/care", t.isWater() ? "water" : "fertilize", t.getPlant().getId(),
                           t.isWater() ? "Mark watered" : "Mark fertilized", "small")).append("</td></tr>");
            } else if (left <= 7) {
                soonCount++;
                soon.append("<tr><td>").append(task).append("</td><td>").append(esc(t.getPlant().getName()))
                    .append("</td><td>").append(t.getDueDate()).append("</td><td>").append(left).append(" day(s)</td></tr>");
            }
        }
        if (dueCount == 0) due.append("<tr><td colspan='4' class='muted'>Nothing due. Great job!</td></tr>");
        if (soonCount == 0) soon.append("<tr><td colspan='4' class='muted'>Nothing in the next 7 days.</td></tr>");
        due.append("</table>");
        soon.append("</table>");

        StringBuilder plan = new StringBuilder("<table><tr><th>Plant</th><th>Water every</th><th>Last watered</th>"
                + "<th>Fertilize every</th><th>Last fertilized</th><th>Care tips</th></tr>");
        for (Plant pl : plants) {
            plan.append("<tr><td>").append(typeBadge(pl.getType())).append(" ").append(esc(pl.getName()))
                .append("</td><td>").append(pl.getWaterEveryDays()).append(" day(s)</td><td>").append(pl.getLastWatered())
                .append("</td><td>").append(pl.getFertilizeEveryDays()).append(" day(s)</td><td>").append(pl.getLastFertilized())
                .append("</td><td class='muted'>").append(esc(pl.getCareTips())).append("</td></tr>");
        }
        plan.append("</table>");

        return adminLayout("Smart Watering Schedule", "/admin/care", p, "<div class='grid'>"
                + card("Due now (" + dueCount + ")", due.toString())
                + card("Coming up this week (" + soonCount + ")", soon.toString()) + "</div>"
                + card("Care plan for every plant", plan.toString()));
    }

    private String peoplePage(Map<String, String> p) {
        List<Order> orders = nursery.getOrders();

        // ---- customers (shop customers are added here automatically) ----
        StringBuilder c = new StringBuilder("<table><tr><th>ID</th><th>Name</th><th>Phone</th><th>Address</th>"
                + "<th class='r'>Orders</th><th class='r'>Spent</th><th></th></tr>");
        for (Customer cu : nursery.getCustomers()) {
            int count = 0;
            double spent = 0;
            for (Order o : orders) if (o.getCustomerId() == cu.getId()) { count++; spent += o.getPayableAmount(); }
            c.append("<tr><td>").append(cu.getId()).append("</td><td><b>").append(esc(cu.getName())).append("</b></td><td>")
             .append(esc(cu.getPhone())).append("</td><td>").append(esc(cu.getAddress())).append("</td><td class='r'>")
             .append(count).append("</td><td class='r'>").append(money(spent)).append("</td><td>")
             .append(count == 0 ? button("/admin/people", "removeCustomer", cu.getId(), "Remove", "small danger") : "")
             .append("</td></tr>");
        }
        c.append("</table>");

        // ---- employees: core team box and other employees box ----
        StringBuilder core = new StringBuilder(employeeTableHead());
        StringBuilder others = new StringBuilder(employeeTableHead());
        for (Employee em : nursery.getEmployees()) {
            String row = "<tr><td>" + em.getId() + "</td><td><b>" + esc(em.getName()) + "</b></td><td>" + esc(em.getPhone())
                    + "</td><td>" + badge(em.getPosition(), em.isCoreTeam() ? "green" : "blue") + "</td><td class='r'>"
                    + money(em.getSalary()) + "</td><td>"
                    + (em.isCoreTeam() ? "" : button("/admin/people", "removeEmployee", em.getId(), "Remove", "small danger"))
                    + "</td></tr>";
            if (em.isCoreTeam()) core.append(row); else others.append(row);
        }
        core.append("</table>");
        others.append("</table>");

        String addCustomer = "<form method='post' action='/admin/people'><input type='hidden' name='action' value='addCustomer'>"
                + input("Name", "name", "", "text") + input("Phone", "phone", "", "text")
                + input("Address", "address", "", "text") + "<p><button class='btn'>Add customer</button></p></form>";
        String addEmployee = "<form method='post' action='/admin/people'><input type='hidden' name='action' value='addEmployee'>"
                + input("Name", "name", "", "text") + input("Phone", "phone", "", "text")
                + input("Position", "position", "", "text") + input("Salary (Tk)", "salary", "", "number")
                + "<p><button class='btn'>Add employee</button></p></form>";

        return adminLayout("Customers & Staff", "/admin/people", p,
                card("Customers (shop customers are added automatically)", c.toString())
                + card("&#11088; Management team", core.toString())
                + card("&#128101; Other employees", others.toString())
                + "<div class='grid'>" + card("Add customer", addCustomer) + card("Add employee", addEmployee) + "</div>");
    }

    private static String employeeTableHead() {
        return "<table><tr><th>ID</th><th>Name</th><th>Phone</th><th>Position</th><th class='r'>Salary</th><th></th></tr>";
    }

    private String reportsPage(Map<String, String> p) {
        List<Order> orders = nursery.getOrders();
        YearMonth month;
        try {
            month = YearMonth.parse(p.getOrDefault("month", YearMonth.now().toString()));
        } catch (DateTimeParseException e) {
            month = YearMonth.now();
        }
        LocalDate today = LocalDate.now();

        StringBuilder html = new StringBuilder("<form method='get' action='/admin/reports' class='toolbar'><div><label>Month</label>")
                .append("<input type='month' name='month' value='").append(month).append("'></div><button class='btn'>Show</button></form>")
                .append("<div class='stats'>")
                .append(stat("Today", money(SalesReport.salesOn(orders, today)), SalesReport.ordersOn(orders, today) + " orders", ""))
                .append(stat("Month " + month, money(SalesReport.salesIn(orders, month)), SalesReport.ordersIn(orders, month) + " orders", "blue"))
                .append("</div><div class='grid'>");

        StringBuilder daily = new StringBuilder("<table><tr><th>Date</th><th class='r'>Orders</th><th class='r'>Sales</th></tr>");
        boolean any = false;
        for (int d = month.lengthOfMonth(); d >= 1; d--) {
            LocalDate day = month.atDay(d);
            int count = SalesReport.ordersOn(orders, day);
            if (count == 0) continue;
            any = true;
            daily.append("<tr><td>").append(day).append("</td><td class='r'>").append(count)
                 .append("</td><td class='r'>").append(money(SalesReport.salesOn(orders, day))).append("</td></tr>");
        }
        if (!any) daily.append("<tr><td colspan='3' class='muted'>No sales in this month.</td></tr>");
        html.append(card("Daily sales", daily + "</table>"));

        StringBuilder monthly = new StringBuilder("<table><tr><th>Month</th><th class='r'>Orders</th><th class='r'>Sales</th></tr>");
        for (int i = 0; i < 6; i++) {
            YearMonth m = month.minusMonths(i);
            monthly.append("<tr><td>").append(m).append("</td><td class='r'>").append(SalesReport.ordersIn(orders, m))
                   .append("</td><td class='r'>").append(money(SalesReport.salesIn(orders, m))).append("</td></tr>");
        }
        html.append(card("Monthly sales (last 6 months)", monthly + "</table>")).append("</div>");

        StringBuilder best = new StringBuilder();
        for (Map.Entry<String, Integer> e : SalesReport.bestSellers(orders, month)) {
            best.append("<div class='row'><span>").append(esc(e.getKey())).append("</span><b>").append(e.getValue()).append(" sold</b></div>");
        }
        if (best.length() == 0) best.append("<p class='muted'>No sales yet.</p>");
        html.append(card("Best sellers", best.toString()));
        return adminLayout("Sales Report", "/admin/reports", p, html.toString());
    }

    // =================================================================
    //  ADMIN FORM ACTIONS (POST)
    // =================================================================
    private String handleAdminForm(String path, Map<String, String> p) throws IOException {
        String action = p.getOrDefault("action", "");
        int id = toInt(p.get("id"), 0);

        switch (path) {
            case "/admin/plants": {
                if (action.equals("delete")) {
                    nursery.deletePlant(id);
                    return "/admin/plants?msg=" + encode("Plant deleted.");
                }
                String name = required(p, "name", "Plant name");
                String type = p.getOrDefault("type", "Flower");
                double price = number(p, "price", "Price");
                int stock = whole(p, "stock", "Stock", 0);
                int water = whole(p, "water", "Water every", 1);
                int fert = whole(p, "fert", "Fertilize every", 1);
                String extra = p.getOrDefault("extra", "");
                if (action.equals("update")) {
                    nursery.updatePlant(id, type, name, price, stock, water, fert, extra);
                    return "/admin/plants?edit=" + id + "&msg=" + encode(name + " updated.");
                }
                Plant plant = nursery.addPlant(type, name, price, stock, water, fert, extra);
                return "/admin/plants?msg=" + encode(plant.getName() + " added.");
            }
            case "/admin/orders": {
                if (action.equals("pay")) {
                    nursery.markPaid(id);
                    return "/admin/orders?view=" + id + "&msg=" + encode("Order marked as paid.");
                }
                Order order = nursery.createOrder(toInt(p.get("customer"), 0), p.getOrDefault("employee", ""),
                        readQuantities(p), "Counter", p.containsKey("paid"));
                return "/admin/orders?view=" + order.getId() + "&msg=" + encode("Order #" + order.getId() + " created.");
            }
            case "/admin/care": {
                Plant plant = nursery.getInventory().find(id);
                if (plant == null) throw new IllegalArgumentException("Plant not found.");
                if (action.equals("fertilize")) {
                    nursery.fertilize(id);
                    return "/admin/care?msg=" + encode(plant.getName() + " fertilized today.");
                }
                nursery.water(id);
                return "/admin/care?msg=" + encode(plant.getName() + " watered today.");
            }
            case "/admin/people": {
                switch (action) {
                    case "addCustomer":
                        nursery.addCustomer(required(p, "name", "Name"), required(p, "phone", "Phone"), p.getOrDefault("address", ""));
                        return "/admin/people?msg=" + encode("Customer added.");
                    case "addEmployee":
                        nursery.addEmployee(required(p, "name", "Name"), required(p, "phone", "Phone"),
                                required(p, "position", "Position"), number(p, "salary", "Salary"));
                        return "/admin/people?msg=" + encode("Employee added.");
                    case "removeCustomer":
                        nursery.removeCustomer(id);
                        return "/admin/people?msg=" + encode("Customer removed.");
                    case "removeEmployee":
                        nursery.removeEmployee(id);
                        return "/admin/people?msg=" + encode("Employee removed.");
                }
                return "/admin/people";
            }
            default:
                return "/admin";
        }
    }

    /** Reads every "qty_<plantId>" box of an order form. Result: plant id -> quantity. */
    private Map<Integer, Integer> readQuantities(Map<String, String> p) {
        Map<Integer, Integer> quantities = new LinkedHashMap<>();
        for (Plant plant : nursery.getInventory().getAll()) {
            int qty = toInt(p.get("qty_" + plant.getId()), 0);
            if (qty < 0) throw new IllegalArgumentException("Quantity cannot be negative.");
            if (qty > 0) quantities.put(plant.getId(), qty);
        }
        return quantities;
    }

    // =================================================================
    //  SHARED PIECES (used by both parts)
    // =================================================================
    private String billCard(Order o, String buttons) {
        Customer c = nursery.findCustomer(o.getCustomerId());
        StringBuilder b = new StringBuilder("<div class='bill'><div class='row'><div><h2>&#127807; Smart Plant Nursery</h2>")
                .append("<small class='muted'>Bill for order #").append(o.getId()).append(" &middot; ")
                .append(o.isOnline() ? "Online order" : "Counter order").append("</small></div><div class='r'>")
                .append("Date: <b>").append(o.getDate()).append("</b><br>Customer: <b>").append(esc(o.getCustomerName())).append("</b>");
        if (c != null) {
            b.append("<br>Phone: ").append(esc(c.getPhone()));
            if (!c.getAddress().isEmpty()) b.append("<br>Address: ").append(esc(c.getAddress()));
        }
        b.append("<br>Served by: ").append(esc(o.getEmployeeName())).append("</div></div>")
         .append("<table><tr><th>Plant</th><th class='r'>Qty</th><th class='r'>Amount</th></tr>");
        for (OrderItem i : o.getItems()) {
            b.append("<tr><td>").append(esc(i.getPlantName())).append("</td><td class='r'>").append(i.getQuantity())
             .append("</td><td class='r'>").append(money(i.getAmount())).append("</td></tr>");
        }
        b.append("<tr><td colspan='2' class='r'>Subtotal</td><td class='r'>").append(money(o.getSubtotal())).append("</td></tr>")
         .append("<tr><td colspan='2' class='r'>Discount (").append(o.getDiscountPercent()).append("%)</td><td class='r'>- ")
         .append(money(o.getDiscount())).append("</td></tr><tr class='total'><td colspan='2' class='r'>Total to pay</td><td class='r'>")
         .append(money(o.getPayableAmount())).append("</td></tr></table><p>Status: ")
         .append(o.isPaid() ? badge("Paid", "green") : badge("Payment due", "orange")).append("</p>")
         .append("<p>").append(buttons).append("</p></div>");
        return card("Bill", b.toString());
    }

    private String orderTable(List<Order> orders) {
        StringBuilder t = new StringBuilder("<table><tr><th>#</th><th>Date</th><th>Customer</th><th>Phone</th><th>From</th>"
                + "<th class='r'>Total</th><th>Status</th></tr>");
        for (Order o : orders) {
            Customer c = nursery.findCustomer(o.getCustomerId());
            t.append("<tr><td><a href='/admin/orders?view=").append(o.getId()).append("'>#").append(o.getId()).append("</a></td><td>")
             .append(o.getDate()).append("</td><td>").append(esc(o.getCustomerName())).append("</td><td>")
             .append(c == null ? "" : esc(c.getPhone())).append("</td><td>")
             .append(o.isOnline() ? badge("Online", "blue") : badge("Counter", "green")).append("</td><td class='r'>")
             .append(money(o.getPayableAmount())).append("</td><td>")
             .append(o.isPaid() ? badge("Paid", "green") : badge("Due", "orange")).append("</td></tr>");
        }
        if (orders.isEmpty()) t.append("<tr><td colspan='7' class='muted'>No orders yet.</td></tr>");
        return t.append("</table>").toString();
    }

    /** Page frame for the customer side (and home / login). */
    private String customerLayout(String title, String active, Map<String, String> p, String body) {
        String[][] menu = {{"/", "Home"}, {"/shop", "Shop"}, {"/shop/orders", "My Orders"}, {"/admin", "Admin"}};
        return layout(title, active, p, body, menu, "Plant Shop");
    }

    /** Page frame for the admin side. */
    private String adminLayout(String title, String active, Map<String, String> p, String body) {
        String[][] menu = {{"/admin", "Dashboard"}, {"/admin/plants", "Plants"}, {"/admin/orders", "Orders"},
                {"/admin/care", "Watering"}, {"/admin/people", "Customers & Staff"}, {"/admin/reports", "Reports"},
                {"/admin/logout", "Logout"}};
        return layout(title, active, p, body, menu, "Admin Panel");
    }

    private String layout(String title, String active, Map<String, String> p, String body, String[][] menu, String part) {
        StringBuilder nav = new StringBuilder();
        for (String[] item : menu) {
            nav.append("<a href='").append(item[0]).append("'").append(item[0].equals(active) ? " class='on'" : "")
               .append(">").append(item[1]).append("</a>");
        }
        String msg = p.containsKey("msg") ? "<div class='msg ok'>" + esc(p.get("msg")) + "</div>" : "";
        String err = p.containsKey("err") ? "<div class='msg err'>" + esc(p.get("err")) + "</div>" : "";
        return "<!DOCTYPE html><html><head><meta charset='UTF-8'><meta name='viewport' content='width=device-width, initial-scale=1'>"
                + "<title>" + esc(title) + " - Smart Plant Nursery</title><link rel='stylesheet' href='/style.css'></head><body>"
                + "<header class='" + (part.equals("Admin Panel") ? "admin" : "") + "'><div class='wrap top'>"
                + "<a class='brand' href='/'>&#127807; <span><b>Smart Plant Nursery</b><small>" + part + "</small></span></a>"
                + "<nav>" + nav + "</nav></div></header>"
                + "<main class='wrap'><h1>" + title + "</h1>" + msg + err + body + "</main>"
                + "<footer class='wrap'>Smart Plant Nursery Management System &middot; made with 100% Java</footer></body></html>";
    }

    private static String card(String title, String body) {
        return "<section class='card'><h2>" + title + "</h2>" + body + "</section>";
    }

    private static String stat(String label, String value, String note, String colour) {
        return "<div class='stat " + colour + "'><small>" + label + "</small><b>" + value + "</b><small>" + note + "</small></div>";
    }

    private static String badge(String text, String colour) {
        return "<span class='badge " + colour + "'>" + esc(text) + "</span>";
    }

    private static String typeBadge(String type) {
        return badge(type, type.toLowerCase());
    }

    /** A small form with one button, used for delete / mark paid / mark watered. */
    private static String button(String url, String action, int id, String label, String style) {
        return "<form method='post' action='" + url + "' class='inline'><input type='hidden' name='action' value='" + action
                + "'><input type='hidden' name='id' value='" + id + "'><button class='btn " + style + "'>" + esc(label) + "</button></form>";
    }

    private static String input(String label, String name, String value, String type) {
        String extra = type.equals("number") ? " step='any' min='0'" : "";
        return "<div><label>" + label + "</label><input type='" + type + "' name='" + name + "' value='" + esc(value) + "'" + extra + "></div>";
    }

    private static String typeSelect(String selected, boolean withAll) {
        StringBuilder s = new StringBuilder("<select name='type'>");
        if (withAll) s.append("<option value=''>All types</option>");
        for (String t : new String[]{"Flower", "Fruit", "Indoor"}) {
            s.append("<option").append(t.equals(selected) ? " selected" : "").append(">").append(t).append("</option>");
        }
        return s.append("</select>").toString();
    }

    /** Makes user text safe to show inside HTML. */
    private static String esc(String text) {
        if (text == null) return "";
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                   .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static String money(double amount) { return String.format(Locale.US, "%,.2f Tk", amount); }

    private static String plain(double number) {
        return number == Math.floor(number) ? String.valueOf((long) number) : String.valueOf(number);
    }

    // =================================================================
    //  READING INPUT AND SENDING OUTPUT
    // =================================================================
    /** Reads parameters from the URL (?a=1&b=2) and from a submitted form. */
    private static Map<String, String> readParams(HttpExchange exchange) throws IOException {
        Map<String, String> params = new HashMap<>();
        parse(exchange.getRequestURI().getRawQuery(), params);
        if (exchange.getRequestMethod().equalsIgnoreCase("POST")) {
            parse(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8), params);
        }
        return params;
    }

    private static void parse(String data, Map<String, String> params) {
        if (data == null || data.isEmpty()) return;
        for (String pair : data.split("&")) {
            String[] kv = pair.split("=", 2);
            String key = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String value = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            params.put(key, value);
        }
    }

    private static void send(HttpExchange exchange, int status, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=UTF-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void redirect(HttpExchange exchange, String location) throws IOException {
        exchange.getResponseHeaders().set("Location", location);
        exchange.sendResponseHeaders(303, -1);
        exchange.close();
    }

    private static String encode(String text) { return URLEncoder.encode(text, StandardCharsets.UTF_8); }

    private static int toInt(String text, int defaultValue) {
        try { return Integer.parseInt(text.trim()); } catch (Exception e) { return defaultValue; }
    }

    private static String required(Map<String, String> p, String name, String label) {
        String value = p.getOrDefault(name, "").trim();
        if (value.isEmpty()) throw new IllegalArgumentException(label + " is required.");
        return value;
    }

    private static double number(Map<String, String> p, String name, String label) {
        double value;
        try {
            value = Double.parseDouble(p.getOrDefault(name, "").trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(label + " must be a number.");
        }
        if (value < 0) throw new IllegalArgumentException(label + " cannot be negative.");
        return value;
    }

    private static int whole(Map<String, String> p, String name, String label, int min) {
        int value = toInt(p.get(name), Integer.MIN_VALUE);
        if (value == Integer.MIN_VALUE) throw new IllegalArgumentException(label + " must be a whole number.");
        if (value < min) throw new IllegalArgumentException(label + " must be at least " + min + ".");
        return value;
    }

    // =================================================================
    //  PAGE DESIGN (CSS)
    // =================================================================
    private static final String CSS = """
        * { box-sizing: border-box; }
        body { margin: 0; font-family: 'Segoe UI', Arial, sans-serif; background: #f4f7f4; color: #1f2d24; font-size: 15px; }
        a { color: #2f7d4f; }
        .wrap { max-width: 1180px; margin: 0 auto; padding: 0 20px; }
        header { background: linear-gradient(90deg, #1f5c39, #2f7d4f); }
        header.admin { background: linear-gradient(90deg, #17324d, #245a7e); }
        .top { display: flex; justify-content: space-between; align-items: center; flex-wrap: wrap; gap: 12px; min-height: 64px; }
        .brand { display: flex; gap: 10px; align-items: center; color: #fff; text-decoration: none; font-size: 26px; }
        .brand b { display: block; font-size: 17px; } .brand small { font-size: 12px; opacity: .8; }
        nav a { color: #e6f2ea; text-decoration: none; padding: 8px 12px; border-radius: 8px; font-size: 14px; }
        nav a:hover { background: rgba(255,255,255,.15); }
        nav a.on { background: #fff; color: #1f5c39; font-weight: 600; }
        h1 { font-size: 24px; margin: 26px 0 16px; }
        h2 { font-size: 16px; margin: 0 0 12px; color: #1f5c39; }
        h3 { margin: 8px 0 4px; font-size: 17px; }
        .card { background: #fff; border: 1px solid #dde6df; border-radius: 12px; padding: 18px; margin-bottom: 18px; }
        .grid { display: grid; grid-template-columns: 1fr 1fr; gap: 18px; }
        .grid.wide { grid-template-columns: 2fr 1fr; }
        @media (max-width: 860px) { .grid, .grid.wide, .three { grid-template-columns: 1fr; } }
        .choice { text-align: center; padding: 34px 24px; } .choice h2 { font-size: 20px; }
        .big { font-size: 46px; }
        .login { max-width: 420px; }
        .plants { display: grid; grid-template-columns: repeat(auto-fill, minmax(250px, 1fr)); gap: 16px; }
        .plant { margin: 0; display: flex; flex-direction: column; align-items: flex-start; }
        .plant .tip, .plant .buy { align-self: stretch; }
        .price { font-size: 20px; font-weight: 700; color: #1f5c39; margin-bottom: 4px; }
        .tip { font-size: 13px; color: #4a5a50; flex: 1; }
        .buy { display: flex; justify-content: space-between; align-items: center; gap: 10px; }
        .stats { display: grid; grid-template-columns: repeat(auto-fit, minmax(170px, 1fr)); gap: 14px; margin-bottom: 18px; }
        .stat { background: #fff; border: 1px solid #dde6df; border-left: 5px solid #2f7d4f; border-radius: 12px; padding: 14px 16px; }
        .stat b { display: block; font-size: 22px; margin: 4px 0; } .stat small { color: #66756c; font-size: 13px; }
        .stat.red { border-left-color: #c0392b; } .stat.orange { border-left-color: #c47f17; } .stat.blue { border-left-color: #2b6cb0; }
        table { width: 100%; border-collapse: collapse; }
        th, td { text-align: left; padding: 9px 10px; border-bottom: 1px solid #e5ece6; }
        th { font-size: 12px; text-transform: uppercase; color: #66756c; background: #fafcfa; }
        .r { text-align: right; } tr.low td { background: #fff8ef; } tr.total td { font-weight: 700; font-size: 16px; }
        .row { display: flex; justify-content: space-between; align-items: center; gap: 10px; padding: 9px 0; border-bottom: 1px solid #e5ece6; }
        .badge { display: inline-block; padding: 2px 9px; border-radius: 99px; font-size: 12px; font-weight: 600; white-space: nowrap; }
        .green { background: #e6f3eb; color: #1f5c39; } .red { background: #fbeaea; color: #c0392b; }
        .orange { background: #fdf2e0; color: #a86812; } .blue { background: #e8f0fa; color: #2b6cb0; }
        .flower { background: #fde8f1; color: #a3245c; } .fruit { background: #fdf2e0; color: #8a5a12; } .indoor { background: #e8f0fa; color: #2b6cb0; }
        .btn { display: inline-block; border: 0; border-radius: 8px; padding: 8px 14px; font-size: 14px; cursor: pointer;
               background: #2f7d4f; color: #fff; text-decoration: none; font-family: inherit; }
        .btn:hover { background: #1f5c39; } .btn.small { padding: 5px 10px; font-size: 13px; }
        .btn.light { background: #e6f3eb; color: #1f5c39; } .btn.danger { background: #fbeaea; color: #c0392b; }
        form.inline { display: inline; }
        label { display: block; font-size: 13px; color: #66756c; margin: 10px 0 4px; }
        input, select { width: 100%; padding: 8px 10px; border: 1px solid #d3ddd5; border-radius: 8px; font-size: 14px; font-family: inherit; }
        input.qty { width: 80px; } .check input { width: auto; }
        .two { display: grid; grid-template-columns: 1fr 1fr; gap: 0 12px; margin-bottom: 14px; }
        .three { display: grid; grid-template-columns: 1fr 1fr 2fr; gap: 0 12px; }
        .toolbar { display: flex; gap: 10px; align-items: end; flex-wrap: wrap; margin-bottom: 14px; }
        .toolbar label { margin-top: 0; } .grow { flex: 1; min-width: 200px; }
        .msg { padding: 11px 14px; border-radius: 10px; margin-bottom: 16px; }
        .msg.ok { background: #e6f3eb; color: #1f5c39; } .msg.err { background: #fbeaea; color: #c0392b; }
        .muted { color: #66756c; } .bill { max-width: 680px; }
        footer { color: #66756c; font-size: 12px; padding: 24px 20px 30px; }
        """;
}
