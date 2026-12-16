import java.math.BigDecimal;
import java.sql.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Scanner;

/**
 * Azani Internet Service Provider Information System.
 * Console application; requires MySQL Connector/J at runtime.
 */
public class AzaniISP implements AutoCloseable {
    // Keep official project rates in one place so all charges use the same figures.
    private static final BigDecimal REGISTRATION_FEE = new BigDecimal("8500.00");
    private static final BigDecimal INSTALLATION_FEE = new BigDecimal("10000.00");
    private static final BigDecimal PC_PRICE = new BigDecimal("40000.00");
    private static final BigDecimal FINE_RATE = new BigDecimal("0.15");
    private static final BigDecimal UPGRADE_DISCOUNT = new BigDecimal("0.10");
    private static final BigDecimal RECONNECTION_FEE = new BigDecimal("1000.00");
    private static final int[] SPEEDS = {4, 10, 20, 25, 50};
    private static final int[] SPEED_PRICES = {1200, 2000, 3500, 4000, 7000};

    private final Scanner input = new Scanner(System.in);
    private final Connection connection;

    private AzaniISP() throws SQLException {
        String url = System.getenv().getOrDefault(
                "AZANI_DB_URL", "jdbc:mysql://localhost:3306/azani_isp");
        String user = System.getenv().getOrDefault("AZANI_DB_USER", "root");
        String password = System.getenv().getOrDefault("AZANI_DB_PASSWORD", "");
        connection = DriverManager.getConnection(url, user, password);
    }

    public static void main(String[] args) {
        try (AzaniISP app = new AzaniISP()) {
            app.run();
        } catch (SQLException e) {
            System.err.println("Could not connect to MySQL: " + e.getMessage());
            System.err.println("Create the database using the SQL section and check your connection settings.");
        }
    }

    private void run() throws SQLException {
        boolean running = true;
        while (running) {
            refreshAccountStatuses();
            System.out.println("\n=== AZANI ISP INFORMATION SYSTEM ===");
            System.out.println("1. Register institution");
            System.out.println("2. Site assessment and installation");
            System.out.println("3. Capture a payment");
            System.out.println("4. Generate monthly bills");
            System.out.println("5. Upgrade internet service");
            System.out.println("6. View institutions");
            System.out.println("7. View defaulters");
            System.out.println("8. View disconnection issues");
            System.out.println("9. View infrastructure requirements");
            System.out.println("10. Financial and service reports");
            System.out.println("0. Exit");
            int choice = readInt("Choose an option: ", 0, 10);
            switch (choice) {
                case 1: registerInstitution(); break;
                case 2: assessSite(); break;
                case 3: capturePayment(); break;
                case 4: generateMonthlyBills(); break;
                case 5: upgradeService(); break;
                case 6: showInstitutions(); break;
                case 7: showDefaulters(); break;
                case 8: showDisconnections(); break;
                case 9: showInfrastructure(); break;
                case 10: showFinancialReports(); break;
                case 0: running = false; break;
                default: throw new IllegalStateException("Unexpected menu choice");
            }
        }
        System.out.println("Goodbye.");
    }

    private void registerInstitution() throws SQLException {
        System.out.println("\nInstitution details");
        String name = readText("Institution name: ");
        String category = readCategory();
        String contact = readText("Contact person's full name: ");
        String phone = readText("Contact phone: ");
        String email = readText("Contact email: ");
        int users = readInt("Number of users: ", 1, 100000);
        int requiredComputers = readInt("Computers required: ", 0, 100000);
        int availableComputers = readInt("Computers currently available: ", 0, 100000);
        int requiredNodes = readInt("LAN nodes required: ", 0, 100000);
        int availableNodes = readInt("LAN nodes currently available: ", 0, 100000);
        int bandwidth = readBandwidth();

        // Save the institution first, then create its registration-fee charge.
        String sql = "INSERT INTO institutions "
                + "(name, category, contact_name, phone, email, user_count, computers_required, "
                + "computers_available, lan_nodes_required, lan_nodes_available, bandwidth_mbps) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, name);
            ps.setString(2, category);
            ps.setString(3, contact);
            ps.setString(4, phone);
            ps.setString(5, email);
            ps.setInt(6, users);
            ps.setInt(7, requiredComputers);
            ps.setInt(8, availableComputers);
            ps.setInt(9, requiredNodes);
            ps.setInt(10, availableNodes);
            ps.setInt(11, bandwidth);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                int id = keys.getInt(1);
                addCharge(id, "REGISTRATION", "Institution registration fee", REGISTRATION_FEE, null, null);
                System.out.println("Institution registered with ID " + id + ".");
                System.out.println("Registration fee of KSh " + REGISTRATION_FEE + " recorded as due.");
            }
        }
    }

    private void assessSite() throws SQLException {
        showInstitutions();
        int id = readInt("Institution ID to assess: ", 1, Integer.MAX_VALUE);
        Institution institution = findInstitution(id);
        if (institution == null) {
            System.out.println("Institution not found.");
            return;
        }

        int requiredComputers = readInt("Computers required after site visit: ", 0, 100000);
        int availableComputers = readInt("Computers already available: ", 0, 100000);
        int requiredNodes = readInt("LAN nodes required after site visit: ", 0, 100000);
        int availableNodes = readInt("LAN nodes already available: ", 0, 100000);
        int missingComputers = Math.max(0, requiredComputers - availableComputers);
        int missingNodes = Math.max(0, requiredNodes - availableNodes);

        // LAN charges use the flat amount for the tier containing the missing-node count.
        BigDecimal lanCost = lanPrice(missingNodes);
        if (lanCost == null) {
            System.out.println("The assignment gives LAN prices only for 2–100 nodes. "
                    + "Change the missing-node count or consult your instructor for a price.");
            return;
        }

        // Assessment updates and the related purchase charges must succeed together.
        connection.setAutoCommit(false);
        try {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE institutions SET user_count=?, computers_required=?, computers_available=?, "
                            + "lan_nodes_required=?, lan_nodes_available=? WHERE id=?")) {
                ps.setInt(1, readInt("Number of users at the site: ", 1, 100000));
                ps.setInt(2, requiredComputers);
                ps.setInt(3, availableComputers);
                ps.setInt(4, requiredNodes);
                ps.setInt(5, availableNodes);
                ps.setInt(6, id);
                ps.executeUpdate();
            }
            if (missingComputers > 0 && !chargeExists(id, "PC_PURCHASE", null)) {
                addCharge(id, "PC_PURCHASE", missingComputers + " personal computer(s)",
                        PC_PRICE.multiply(BigDecimal.valueOf(missingComputers)), null, null);
            }
            if (missingNodes > 0 && !chargeExists(id, "LAN_PURCHASE", null)) {
                addCharge(id, "LAN_PURCHASE", missingNodes + " LAN node(s)", lanCost, null, null);
            }
            if (missingComputers == 0 && missingNodes == 0) {
                setInstallationReady(id);
                System.out.println("Site is ready. Installation fee recorded.");
            } else {
                System.out.println("Infrastructure purchase charges recorded. "
                        + "After purchase, repeat the assessment with updated available quantities.");
            }
            connection.commit();
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void setInstallationReady(int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE institutions SET installation_ready=TRUE WHERE id=?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        }
        if (!chargeExists(id, "INSTALLATION", null)) {
            addCharge(id, "INSTALLATION", "Internet installation fee", INSTALLATION_FEE, null, null);
        }
    }

    private void capturePayment() throws SQLException {
        int id = readInt("Institution ID: ", 1, Integer.MAX_VALUE);
        Institution institution = findInstitution(id);
        if (institution == null) {
            System.out.println("Institution not found.");
            return;
        }
        System.out.printf("%-6s %-18s %-44s %-12s%n", "ID", "TYPE", "DESCRIPTION", "AMOUNT");
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, charge_type, description, amount FROM charges "
                        + "WHERE institution_id=? AND paid=FALSE ORDER BY id")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                boolean found = false;
                while (rs.next()) {
                    found = true;
                    System.out.printf("%-6d %-18s %-44s KSh %-10.2f%n",
                            rs.getInt("id"), rs.getString("charge_type"),
                            rs.getString("description"), rs.getBigDecimal("amount"));
                }
                if (!found) {
                    System.out.println("No outstanding charges.");
                    return;
                }
            }
        }
        int chargeId = readInt("Charge ID being paid: ", 1, Integer.MAX_VALUE);
        // Store the payment and mark its charge paid atomically to prevent mismatched records.
        connection.setAutoCommit(false);
        try {
            BigDecimal amount;
            String type;
            try (PreparedStatement ps = connection.prepareStatement(
                    "SELECT amount, charge_type FROM charges WHERE id=? AND institution_id=? AND paid=FALSE "
                            + "FOR UPDATE")) {
                ps.setInt(1, chargeId);
                ps.setInt(2, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        System.out.println("That charge is not outstanding for this institution.");
                        connection.rollback();
                        return;
                    }
                    amount = rs.getBigDecimal("amount");
                    type = rs.getString("charge_type");
                }
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO payments (institution_id, charge_id, amount, paid_at) VALUES (?, ?, ?, NOW())")) {
                ps.setInt(1, id);
                ps.setInt(2, chargeId);
                ps.setBigDecimal(3, amount);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE charges SET paid=TRUE, paid_at=NOW() WHERE id=?")) {
                ps.setInt(1, chargeId);
                ps.executeUpdate();
            }
            if ("INSTALLATION".equals(type) || "RECONNECTION".equals(type)) {
                setConnectionStatus(id, "CONNECTED");
            }
            createReconnectionChargeIfEligible(id);
            connection.commit();
            System.out.println("Payment of KSh " + amount + " captured.");
        } catch (SQLException | RuntimeException e) {
            connection.rollback();
            throw e;
        } finally {
            connection.setAutoCommit(true);
        }
    }

    private void generateMonthlyBills() throws SQLException {
        YearMonth month;
        try {
            month = YearMonth.parse(readText("Billing month (YYYY-MM): "));
        } catch (DateTimeParseException e) {
            System.out.println("Use YYYY-MM, for example 2026-10.");
            return;
        }
        // The unique monthly key and this check prevent duplicate bills for the same month.
        String select = "SELECT id, bandwidth_mbps, upgrade_discount FROM institutions "
                + "WHERE installation_ready=TRUE AND connection_status<>'PENDING_INSTALLATION'";
        int count = 0;
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery(select)) {
            while (rs.next()) {
                int id = rs.getInt("id");
                int speed = rs.getInt("bandwidth_mbps");
                if (!chargeExists(id, "MONTHLY", month.atDay(1))) {
                    BigDecimal monthlyCost = priceFor(speed);
                    // The upgrade discount applies to each future monthly bill on the upgraded plan.
                    if (rs.getBoolean("upgrade_discount")) {
                        monthlyCost = monthlyCost.multiply(BigDecimal.ONE.subtract(UPGRADE_DISCOUNT))
                                .setScale(2, java.math.RoundingMode.HALF_UP);
                    }
                    addCharge(id, "MONTHLY", speed + " Mbps internet service - " + month,
                            monthlyCost, month.atDay(1), month.atEndOfMonth());
                    count++;
                }
            }
        }
        System.out.println(count + " monthly bill(s) generated for " + month + ".");
    }

    private void upgradeService() throws SQLException {
        int id = readInt("Institution ID: ", 1, Integer.MAX_VALUE);
        Institution institution = findInstitution(id);
        if (institution == null) {
            System.out.println("Institution not found.");
            return;
        }
        int newSpeed = readBandwidth();
        if (newSpeed <= institution.bandwidth) {
            System.out.println("An upgrade must use a higher bandwidth than the current plan.");
            return;
        }
        BigDecimal discountedMonthlyCost = priceFor(newSpeed)
                .multiply(BigDecimal.ONE.subtract(UPGRADE_DISCOUNT))
                .setScale(2, java.math.RoundingMode.HALF_UP);
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE institutions SET bandwidth_mbps=?, upgrade_discount=TRUE WHERE id=?")) {
            ps.setInt(1, newSpeed);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
        System.out.println("Plan updated to " + newSpeed + " Mbps. "
                + "Future monthly bills will be KSh " + discountedMonthlyCost
                + " (10% discount applied to the new bandwidth price).");
    }

    private void showInstitutions() throws SQLException {
        System.out.println("\nRegistered institutions");
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id, name, category, contact_name, phone, email, "
                     + "bandwidth_mbps, connection_status FROM institutions ORDER BY name")) {
            System.out.printf("%-5s %-25s %-14s %-22s %-15s %-30s %-10s %-18s%n",
                    "ID", "INSTITUTION", "CATEGORY", "CONTACT", "PHONE", "EMAIL", "MBPS", "STATUS");
            while (rs.next()) {
                System.out.printf("%-5d %-25s %-14s %-22s %-15s %-30s %-10d %-18s%n",
                        rs.getInt("id"), rs.getString("name"), rs.getString("category"),
                        rs.getString("contact_name"), rs.getString("phone"), rs.getString("email"),
                        rs.getInt("bandwidth_mbps"), rs.getString("connection_status"));
            }
        }
    }

    private void showDefaulters() throws SQLException {
        System.out.println("\nDefaulters (unpaid charges past their due date)");
        String sql = "SELECT i.id, i.name, c.charge_type, c.description, c.amount, c.due_date "
                + "FROM institutions i JOIN charges c ON c.institution_id=i.id "
                + "WHERE c.paid=FALSE AND c.due_date<CURDATE() ORDER BY c.due_date, i.name";
        printChargeReport(sql);
    }

    private void showDisconnections() throws SQLException {
        System.out.println("\nInstitutions with disconnection issues");
        String sql = "SELECT i.id, i.name, c.charge_type, c.description, c.amount, c.due_date "
                + "FROM institutions i LEFT JOIN charges c ON c.institution_id=i.id AND c.paid=FALSE "
                + "WHERE i.connection_status='DISCONNECTED' ORDER BY i.name, c.due_date";
        printChargeReport(sql);
    }

    private void printChargeReport(String sql) throws SQLException {
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            System.out.printf("%-5s %-25s %-18s %-42s %-13s %-12s%n",
                    "ID", "INSTITUTION", "CHARGE", "DESCRIPTION", "AMOUNT", "DUE DATE");
            while (rs.next()) {
                System.out.printf("%-5d %-25s %-18s %-42s KSh %-9s %-12s%n",
                        rs.getInt("id"), rs.getString("name"), rs.getString("charge_type"),
                        rs.getString("description"), rs.getBigDecimal("amount"),
                        rs.getDate("due_date") == null ? "-" : rs.getDate("due_date"));
            }
        }
    }

    private void showInfrastructure() throws SQLException {
        String sql = "SELECT id, name, user_count, computers_required, computers_available, "
                + "lan_nodes_required, lan_nodes_available, installation_ready FROM institutions ORDER BY name";
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            System.out.printf("%-5s %-25s %-8s %-12s %-12s %-12s %-12s %-10s%n",
                    "ID", "INSTITUTION", "USERS", "PC REQUIRED", "PC AVAILABLE",
                    "LAN REQUIRED", "LAN AVAILABLE", "READY");
            while (rs.next()) {
                System.out.printf("%-5d %-25s %-8d %-12d %-12d %-12d %-12d %-10s%n",
                        rs.getInt("id"), rs.getString("name"), rs.getInt("user_count"),
                        rs.getInt("computers_required"), rs.getInt("computers_available"),
                        rs.getInt("lan_nodes_required"), rs.getInt("lan_nodes_available"),
                        rs.getBoolean("installation_ready") ? "YES" : "NO");
            }
        }
        System.out.println("\nRecorded installation and infrastructure costs");
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT i.name, "
                     + "COALESCE(SUM(CASE WHEN c.charge_type IN "
                     + "('INSTALLATION','PC_PURCHASE','LAN_PURCHASE') THEN c.amount ELSE 0 END),0) AS total "
                     + "FROM institutions i LEFT JOIN charges c ON c.institution_id=i.id "
                     + "GROUP BY i.id, i.name ORDER BY i.name")) {
            while (rs.next()) {
                System.out.printf("%s: KSh %s%n", rs.getString("name"), rs.getBigDecimal("total"));
            }
        }
    }

    private void showFinancialReports() throws SQLException {
        System.out.println("\nAggregate paid amount by institution and service");
        String sql = "SELECT i.category, i.name, c.charge_type, SUM(p.amount) AS total "
                + "FROM payments p JOIN institutions i ON p.institution_id=i.id "
                + "JOIN charges c ON p.charge_id=c.id "
                + "GROUP BY i.category, i.id, i.name, c.charge_type "
                + "ORDER BY i.category, i.name, c.charge_type";
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            System.out.printf("%-16s %-25s %-20s %-15s%n", "CATEGORY", "INSTITUTION", "SERVICE", "PAID (KSh)");
            while (rs.next()) {
                System.out.printf("%-16s %-25s %-20s %-15s%n",
                        rs.getString("category"), rs.getString("name"), rs.getString("charge_type"),
                        rs.getBigDecimal("total"));
            }
        }
        System.out.println("\nPaid totals by institution category and service");
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT i.category, c.charge_type, SUM(p.amount) AS total "
                     + "FROM payments p JOIN institutions i ON p.institution_id=i.id "
                     + "JOIN charges c ON p.charge_id=c.id "
                     + "GROUP BY i.category, c.charge_type ORDER BY i.category, c.charge_type")) {
            while (rs.next()) {
                System.out.printf("%-16s %-20s KSh %s%n",
                        rs.getString("category"), rs.getString("charge_type"), rs.getBigDecimal("total"));
            }
        }
        System.out.println("\nOutstanding charges by institution");
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT i.name, c.charge_type, SUM(c.amount) AS total "
                     + "FROM charges c JOIN institutions i ON c.institution_id=i.id "
                     + "WHERE c.paid=FALSE GROUP BY i.id, i.name, c.charge_type ORDER BY i.name")) {
            while (rs.next()) {
                System.out.printf("%-25s %-20s KSh %s%n",
                        rs.getString("name"), rs.getString("charge_type"), rs.getBigDecimal("total"));
            }
        }
    }

    private void refreshAccountStatuses() throws SQLException {
        LocalDate today = LocalDate.now();
        String sql = "SELECT id, amount, billing_month, paid FROM charges "
                + "WHERE charge_type='MONTHLY' AND due_date<CURDATE()";
        try (Statement st = connection.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("id");
                LocalDate month = rs.getDate("billing_month").toLocalDate();
                boolean monthlyPaid = rs.getBoolean("paid");
                // Add one 15% fine for an unpaid bill after its month-end due date.
                if (!monthlyPaid && !chargeExists(id, "OVERDUE_FINE", month)) {
                    BigDecimal fine = rs.getBigDecimal("amount").multiply(FINE_RATE)
                            .setScale(2, java.math.RoundingMode.HALF_UP);
                    addCharge(id, "OVERDUE_FINE", "15% overdue fine for " + YearMonth.from(month),
                            fine, month, month.plusMonths(1).withDayOfMonth(10));
                }
                LocalDate disconnectionDate = month.plusMonths(1).withDayOfMonth(10);
                // Give the institution through the 10th; disconnect on the following day if still overdue.
                if (today.isAfter(disconnectionDate)
                        && (!monthlyPaid || isChargeUnpaid(id, "OVERDUE_FINE", month))) {
                    setConnectionStatus(id, "DISCONNECTED");
                }
            }
        }
        try (Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT id FROM institutions WHERE connection_status='DISCONNECTED'")) {
            while (rs.next()) {
                createReconnectionChargeIfEligible(rs.getInt("id"));
            }
        }
    }

    private void createReconnectionChargeIfEligible(int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT COUNT(*) FROM charges WHERE institution_id=? AND paid=FALSE "
                        + "AND charge_type IN ('MONTHLY','OVERDUE_FINE')")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                if (rs.getInt(1) != 0) return;
            }
        }
        if (!"DISCONNECTED".equals(connectionStatus(id))) return;
        if (!unpaidChargeExists(id, "RECONNECTION")) {
            addCharge(id, "RECONNECTION", "Internet service reconnection fee",
                    RECONNECTION_FEE, null, null);
        }
    }

    private boolean unpaidChargeExists(int institutionId, String type) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? "
                        + "AND paid=FALSE LIMIT 1")) {
            ps.setInt(1, institutionId);
            ps.setString(2, type);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private boolean isChargeUnpaid(int institutionId, String type, LocalDate billingMonth)
            throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? "
                        + "AND billing_month=? AND paid=FALSE LIMIT 1")) {
            ps.setInt(1, institutionId);
            ps.setString(2, type);
            ps.setDate(3, Date.valueOf(billingMonth));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private Institution findInstitution(int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT id, bandwidth_mbps FROM institutions WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new Institution(rs.getInt("id"), rs.getInt("bandwidth_mbps")) : null;
            }
        }
    }

    private String connectionStatus(int id) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT connection_status FROM institutions WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "";
            }
        }
    }

    private void setConnectionStatus(int id, String status) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE institutions SET connection_status=? WHERE id=?")) {
            ps.setString(1, status);
            ps.setInt(2, id);
            ps.executeUpdate();
        }
    }

    private boolean chargeExists(int institutionId, String type, LocalDate billingMonth) throws SQLException {
        String sql = billingMonth == null
                ? "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? LIMIT 1"
                : "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? AND billing_month=? LIMIT 1";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, institutionId);
            ps.setString(2, type);
            if (billingMonth != null) ps.setDate(3, Date.valueOf(billingMonth));
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    private void addCharge(int institutionId, String type, String description, BigDecimal amount,
                           LocalDate billingMonth, LocalDate dueDate) throws SQLException {
        String sql = "INSERT INTO charges "
                + "(institution_id, charge_type, description, amount, billing_month, due_date) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, institutionId);
            ps.setString(2, type);
            ps.setString(3, description);
            ps.setBigDecimal(4, amount);
            if (billingMonth == null) ps.setNull(5, Types.DATE);
            else ps.setDate(5, Date.valueOf(billingMonth));
            if (dueDate == null) ps.setNull(6, Types.DATE);
            else ps.setDate(6, Date.valueOf(dueDate));
            ps.executeUpdate();
        }
    }

    private String readCategory() {
        while (true) {
            String category = readText("Category (Primary, Junior, Senior, College): ").toUpperCase();
            if (category.equals("PRIMARY") || category.equals("JUNIOR")
                    || category.equals("SENIOR") || category.equals("COLLEGE")) return category;
            System.out.println("Choose Primary, Junior, Senior, or College.");
        }
    }

    private int readBandwidth() {
        while (true) {
            System.out.print("Bandwidth " + java.util.Arrays.toString(SPEEDS) + " Mbps: ");
            try {
                int value = Integer.parseInt(input.nextLine().trim());
                for (int speed : SPEEDS) if (speed == value) return value;
            } catch (NumberFormatException ignored) {
                // Re-prompt after invalid console input.
            }
            System.out.println("Choose one of the listed bandwidths.");
        }
    }

    private int readInt(String prompt, int minimum, int maximum) {
        while (true) {
            System.out.print(prompt);
            try {
                int value = Integer.parseInt(input.nextLine().trim());
                if (value >= minimum && value <= maximum) return value;
            } catch (NumberFormatException ignored) {
                // Re-prompt after invalid console input.
            }
            System.out.println("Enter a whole number from " + minimum + " to " + maximum + ".");
        }
    }

    private String readText(String prompt) {
        while (true) {
            System.out.print(prompt);
            String value = input.nextLine().trim();
            if (!value.isEmpty()) return value;
            System.out.println("This field cannot be blank.");
        }
    }

    private BigDecimal priceFor(int speed) {
        for (int i = 0; i < SPEEDS.length; i++) {
            if (SPEEDS[i] == speed) return BigDecimal.valueOf(SPEED_PRICES[i]);
        }
        throw new IllegalArgumentException("Unsupported bandwidth: " + speed);
    }

    private BigDecimal lanPrice(int nodes) {
        if (nodes == 0) return BigDecimal.ZERO;
        if (nodes >= 2 && nodes <= 10) return new BigDecimal("10000.00");
        if (nodes <= 20) return new BigDecimal("20000.00");
        if (nodes <= 40) return new BigDecimal("30000.00");
        if (nodes <= 100) return new BigDecimal("40000.00");
        return null;
    }

    private static class Institution {
        private final int id;
        private final int bandwidth;

        private Institution(int id, int bandwidth) {
            this.id = id;
            this.bandwidth = bandwidth;
        }
    }

    @Override
    public void close() throws SQLException {
        connection.close();
    }
}
