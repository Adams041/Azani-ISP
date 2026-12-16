package ke.azani.isp.service;

import ke.azani.isp.config.Database;
import ke.azani.isp.model.Charge;
import ke.azani.isp.model.InstitutionForm;
import ke.azani.isp.model.ReportData;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/**
 * Application service. It owns database workflows and keeps SQL out of Swing components.
 */
public final class AzaniService {
    private final Database database;

    public AzaniService(Database database) {
        this.database = database;
    }

    public void initialize() throws SQLException {
        try (Connection connection = database.openConnection()) {
            refreshAccountStatuses(connection);
        }
    }

    public int registerInstitution(InstitutionForm form) throws SQLException {
        validateInstitution(form);
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                int institutionId;
                String sql = "INSERT INTO institutions "
                        + "(name, category, contact_name, phone, email, user_count, computers_required, "
                        + "computers_available, lan_nodes_required, lan_nodes_available, bandwidth_mbps) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
                try (PreparedStatement statement = connection.prepareStatement(
                        sql, Statement.RETURN_GENERATED_KEYS)) {
                    statement.setString(1, form.name().trim());
                    statement.setString(2, form.category());
                    statement.setString(3, form.contactName().trim());
                    statement.setString(4, form.phone().trim());
                    statement.setString(5, form.email().trim());
                    statement.setInt(6, form.users());
                    statement.setInt(7, form.computersRequired());
                    statement.setInt(8, form.computersAvailable());
                    statement.setInt(9, form.lanNodesRequired());
                    statement.setInt(10, form.lanNodesAvailable());
                    statement.setInt(11, form.bandwidthMbps());
                    statement.executeUpdate();
                    try (ResultSet keys = statement.getGeneratedKeys()) {
                        if (!keys.next()) throw new SQLException("MySQL did not return the institution ID.");
                        institutionId = keys.getInt(1);
                    }
                }
                addCharge(connection, institutionId, "REGISTRATION", "Institution registration fee",
                        BillingRules.REGISTRATION_FEE, null, null);
                connection.commit();
                return institutionId;
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public void assessSite(int institutionId, int users, int computersRequired, int computersAvailable,
                           int nodesRequired, int nodesAvailable) throws SQLException {
        if (institutionId < 1) throw new IllegalArgumentException("Choose a valid institution.");
        requireNonNegative(users, "Number of users");
        if (users == 0) throw new IllegalArgumentException("Number of users must be at least one.");
        requireNonNegative(computersRequired, "Computers required");
        requireNonNegative(computersAvailable, "Computers available");
        requireNonNegative(nodesRequired, "LAN nodes required");
        requireNonNegative(nodesAvailable, "LAN nodes available");

        int missingComputers = Math.max(0, computersRequired - computersAvailable);
        int missingNodes = Math.max(0, nodesRequired - nodesAvailable);
        BigDecimal lanCost = BillingRules.lanPackageCost(missingNodes);
        BigDecimal computerCost = BillingRules.computerCost(missingComputers);

        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                String sql = "UPDATE institutions SET user_count=?, computers_required=?, computers_available=?, "
                        + "lan_nodes_required=?, lan_nodes_available=?, installation_ready=? WHERE id=?";
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setInt(1, users);
                    statement.setInt(2, computersRequired);
                    statement.setInt(3, computersAvailable);
                    statement.setInt(4, nodesRequired);
                    statement.setInt(5, nodesAvailable);
                    statement.setBoolean(6, missingComputers == 0 && missingNodes == 0);
                    statement.setInt(7, institutionId);
                    if (statement.executeUpdate() == 0) throw new SQLException("Institution ID not found.");
                }
                if (missingComputers > 0
                        && !unpaidChargeExists(connection, institutionId, "PC_PURCHASE", null)) {
                    addCharge(connection, institutionId, "PC_PURCHASE",
                            missingComputers + " personal computer(s)", computerCost, null, null);
                }
                if (missingNodes > 0
                        && !unpaidChargeExists(connection, institutionId, "LAN_PURCHASE", null)) {
                    addCharge(connection, institutionId, "LAN_PURCHASE",
                            missingNodes + " LAN node(s)", lanCost, null, null);
                }
                if (missingComputers == 0 && missingNodes == 0) {
                    if (!chargeExists(connection, institutionId, "INSTALLATION", null)) {
                        addCharge(connection, institutionId, "INSTALLATION",
                                "Internet installation fee", BillingRules.INSTALLATION_FEE, null, null);
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public List<Charge> unpaidCharges(int institutionId) throws SQLException {
        List<Charge> charges = new ArrayList<>();
        try (Connection connection = database.openConnection()) {
            refreshAccountStatuses(connection);
            try (PreparedStatement statement = connection.prepareStatement(
                    "SELECT id, charge_type, description, amount FROM charges "
                            + "WHERE institution_id=? AND paid=FALSE ORDER BY id")) {
                statement.setInt(1, institutionId);
                try (ResultSet result = statement.executeQuery()) {
                    while (result.next()) {
                        charges.add(new Charge(result.getInt("id"), result.getString("charge_type"),
                                result.getString("description"), result.getBigDecimal("amount")));
                    }
                }
            }
        }
        return charges;
    }

    public void recordPayment(int institutionId, int chargeId) throws SQLException {
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                refreshAccountStatuses(connection);
                BigDecimal amount;
                String type;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT amount, charge_type FROM charges "
                                + "WHERE id=? AND institution_id=? AND paid=FALSE FOR UPDATE")) {
                    statement.setInt(1, chargeId);
                    statement.setInt(2, institutionId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) {
                            throw new SQLException("That charge is no longer unpaid for this institution.");
                        }
                        amount = result.getBigDecimal("amount");
                        type = result.getString("charge_type");
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO payments (institution_id, charge_id, amount, paid_at) "
                                + "VALUES (?, ?, ?, NOW())")) {
                    statement.setInt(1, institutionId);
                    statement.setInt(2, chargeId);
                    statement.setBigDecimal(3, amount);
                    statement.executeUpdate();
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE charges SET paid=TRUE, paid_at=NOW() WHERE id=?")) {
                    statement.setInt(1, chargeId);
                    statement.executeUpdate();
                }
                if ("INSTALLATION".equals(type) || "RECONNECTION".equals(type)) {
                    setConnectionStatus(connection, institutionId, "CONNECTED");
                }
                createReconnectionChargeIfEligible(connection, institutionId);
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public int generateMonthlyBills(YearMonth month) throws SQLException {
        int generated = 0;
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                refreshAccountStatuses(connection);
                String sql = "SELECT id, bandwidth_mbps, upgrade_discount FROM institutions "
                        + "WHERE installation_ready=TRUE AND connection_status='CONNECTED' ORDER BY id";
                try (Statement statement = connection.createStatement();
                     ResultSet result = statement.executeQuery(sql)) {
                    while (result.next()) {
                        int id = result.getInt("id");
                        LocalDate monthStart = month.atDay(1);
                        if (chargeExists(connection, id, "MONTHLY", monthStart)) continue;
                        int bandwidth = result.getInt("bandwidth_mbps");
                        BigDecimal amount = result.getBoolean("upgrade_discount")
                                ? BillingRules.upgradedMonthlyRate(bandwidth)
                                : BillingRules.monthlyRate(bandwidth);
                        addCharge(connection, id, "MONTHLY",
                                bandwidth + " Mbps internet service - " + month,
                                amount, monthStart, BillingRules.monthEnd(month));
                        generated++;
                    }
                }
                connection.commit();
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
        return generated;
    }

    public BigDecimal upgradeBandwidth(int institutionId, int bandwidth) throws SQLException {
        BillingRules.monthlyRate(bandwidth);
        try (Connection connection = database.openConnection()) {
            connection.setAutoCommit(false);
            try {
                int current;
                try (PreparedStatement statement = connection.prepareStatement(
                        "SELECT bandwidth_mbps FROM institutions WHERE id=? FOR UPDATE")) {
                    statement.setInt(1, institutionId);
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Institution ID not found.");
                        current = result.getInt(1);
                    }
                }
                if (bandwidth <= current) {
                    throw new IllegalArgumentException("Choose a bandwidth higher than the current plan.");
                }
                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE institutions SET bandwidth_mbps=?, upgrade_discount=TRUE WHERE id=?")) {
                    statement.setInt(1, bandwidth);
                    statement.setInt(2, institutionId);
                    statement.executeUpdate();
                }
                connection.commit();
                return BillingRules.upgradedMonthlyRate(bandwidth);
            } catch (SQLException | RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        }
    }

    public DashboardSummary dashboardSummary() throws SQLException {
        try (Connection connection = database.openConnection()) {
            refreshAccountStatuses(connection);
            return new DashboardSummary(
                    scalarLong(connection, "SELECT COUNT(*) FROM institutions"),
                    scalarMoney(connection, "SELECT COALESCE(SUM(amount),0) FROM payments"),
                    scalarMoney(connection, "SELECT COALESCE(SUM(amount),0) FROM charges WHERE paid=FALSE"),
                    scalarLong(connection,
                            "SELECT COUNT(*) FROM institutions WHERE connection_status='DISCONNECTED'"));
        }
    }

    public ReportData runReport(ReportType type) throws SQLException {
        try (Connection connection = database.openConnection()) {
            refreshAccountStatuses(connection);
            return query(connection, reportSql(type));
        }
    }

    public ReportData paymentHistory() throws SQLException {
        String sql = "SELECT p.id AS `Payment ID`, i.name AS `Institution`, "
                + "c.charge_type AS `Service`, p.amount AS `Amount (KSh)`, p.paid_at AS `Paid at` "
                + "FROM payments p JOIN institutions i ON p.institution_id=i.id "
                + "JOIN charges c ON c.id=p.charge_id ORDER BY p.paid_at DESC";
        try (Connection connection = database.openConnection()) {
            return query(connection, sql);
        }
    }

    private void refreshAccountStatuses(Connection connection) throws SQLException {
        List<MonthlyAccount> monthlyAccounts = new ArrayList<>();
        String sql = "SELECT institution_id, amount, billing_month, paid FROM charges "
                + "WHERE charge_type='MONTHLY' AND due_date<CURDATE()";
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            while (result.next()) {
                monthlyAccounts.add(new MonthlyAccount(
                        result.getInt("institution_id"),
                        result.getBigDecimal("amount"),
                        result.getDate("billing_month").toLocalDate(),
                        result.getBoolean("paid")));
            }
        }
        LocalDate today = LocalDate.now();
        for (MonthlyAccount account : monthlyAccounts) {
            YearMonth month = YearMonth.from(account.billingMonth());
            if (!account.paid() && !chargeExists(connection, account.institutionId(), "OVERDUE_FINE",
                    account.billingMonth())) {
                addCharge(connection, account.institutionId(), "OVERDUE_FINE",
                        "15% overdue fine for " + month, BillingRules.overdueFine(account.amount()),
                        account.billingMonth(), BillingRules.disconnectionDate(month));
            }
            boolean fineUnpaid = unpaidChargeExists(connection, account.institutionId(),
                    "OVERDUE_FINE", account.billingMonth());
            if (today.isAfter(BillingRules.disconnectionDate(month)) && (!account.paid() || fineUnpaid)) {
                setConnectionStatus(connection, account.institutionId(), "DISCONNECTED");
            }
        }
        List<Integer> disconnectedIds = new ArrayList<>();
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(
                     "SELECT id FROM institutions WHERE connection_status='DISCONNECTED'")) {
            while (result.next()) disconnectedIds.add(result.getInt(1));
        }
        for (int id : disconnectedIds) createReconnectionChargeIfEligible(connection, id);
    }

    private void createReconnectionChargeIfEligible(Connection connection, int institutionId)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT COUNT(*) FROM charges WHERE institution_id=? AND paid=FALSE "
                        + "AND charge_type IN ('MONTHLY','OVERDUE_FINE')")) {
            statement.setInt(1, institutionId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                if (result.getLong(1) != 0) return;
            }
        }
        if ("DISCONNECTED".equals(connectionStatus(connection, institutionId))
                && !unpaidChargeExists(connection, institutionId, "RECONNECTION", null)) {
            addCharge(connection, institutionId, "RECONNECTION", "Internet service reconnection fee",
                    BillingRules.RECONNECTION_FEE, null, null);
        }
    }

    private String connectionStatus(Connection connection, int institutionId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT connection_status FROM institutions WHERE id=?")) {
            statement.setInt(1, institutionId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? result.getString(1) : "";
            }
        }
    }

    private void setConnectionStatus(Connection connection, int institutionId, String status)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "UPDATE institutions SET connection_status=? WHERE id=?")) {
            statement.setString(1, status);
            statement.setInt(2, institutionId);
            statement.executeUpdate();
        }
    }

    private boolean chargeExists(Connection connection, int institutionId, String type, LocalDate month)
            throws SQLException {
        String sql = month == null
                ? "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? LIMIT 1"
                : "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? AND billing_month=? LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, institutionId);
            statement.setString(2, type);
            if (month != null) statement.setDate(3, Date.valueOf(month));
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private boolean unpaidChargeExists(Connection connection, int institutionId, String type, LocalDate month)
            throws SQLException {
        String sql = "SELECT 1 FROM charges WHERE institution_id=? AND charge_type=? AND paid=FALSE"
                + (month == null ? "" : " AND billing_month=?") + " LIMIT 1";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, institutionId);
            statement.setString(2, type);
            if (month != null) statement.setDate(3, Date.valueOf(month));
            try (ResultSet result = statement.executeQuery()) {
                return result.next();
            }
        }
    }

    private void addCharge(Connection connection, int institutionId, String type, String description,
                           BigDecimal amount, LocalDate billingMonth, LocalDate dueDate) throws SQLException {
        String sql = "INSERT INTO charges "
                + "(institution_id, charge_type, description, amount, billing_month, due_date) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, institutionId);
            statement.setString(2, type);
            statement.setString(3, description);
            statement.setBigDecimal(4, amount);
            if (billingMonth == null) statement.setNull(5, Types.DATE);
            else statement.setDate(5, Date.valueOf(billingMonth));
            if (dueDate == null) statement.setNull(6, Types.DATE);
            else statement.setDate(6, Date.valueOf(dueDate));
            statement.executeUpdate();
        }
    }

    private ReportData query(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            ResultSetMetaData metadata = result.getMetaData();
            List<String> columns = new ArrayList<>();
            for (int index = 1; index <= metadata.getColumnCount(); index++) {
                columns.add(metadata.getColumnLabel(index));
            }
            List<List<Object>> rows = new ArrayList<>();
            while (result.next()) {
                List<Object> row = new ArrayList<>();
                for (int index = 1; index <= metadata.getColumnCount(); index++) {
                    row.add(result.getObject(index));
                }
                rows.add(row);
            }
            return new ReportData(columns, rows);
        }
    }

    private String reportSql(ReportType type) {
        return switch (type) {
            case INSTITUTIONS -> "SELECT id AS `ID`, name AS `Institution`, category AS `Category`, "
                    + "contact_name AS `Contact`, phone AS `Phone`, email AS `Email`, "
                    + "bandwidth_mbps AS `Mbps`, connection_status AS `Status`, registered_at AS `Registered` "
                    + "FROM institutions ORDER BY name";
            case DEFAULTERS -> "SELECT i.name AS `Institution`, i.category AS `Category`, "
                    + "c.charge_type AS `Charge`, c.description AS `Description`, "
                    + "c.amount AS `Amount (KSh)`, c.due_date AS `Due date` "
                    + "FROM institutions i JOIN charges c ON c.institution_id=i.id "
                    + "WHERE c.paid=FALSE AND c.due_date<CURDATE() ORDER BY c.due_date, i.name";
            case DISCONNECTIONS -> "SELECT i.id AS `ID`, i.name AS `Institution`, i.category AS `Category`, "
                    + "COALESCE(SUM(CASE WHEN c.paid=FALSE THEN c.amount ELSE 0 END),0) "
                    + "AS `Outstanding (KSh)` FROM institutions i "
                    + "LEFT JOIN charges c ON c.institution_id=i.id "
                    + "WHERE i.connection_status='DISCONNECTED' "
                    + "GROUP BY i.id, i.name, i.category ORDER BY i.name";
            case INFRASTRUCTURE -> "SELECT i.id AS `ID`, i.name AS `Institution`, i.user_count AS `Users`, "
                    + "i.computers_required AS `PC required`, i.computers_available AS `PC available`, "
                    + "GREATEST(i.computers_required-i.computers_available,0) AS `PC missing`, "
                    + "i.lan_nodes_required AS `LAN required`, i.lan_nodes_available AS `LAN available`, "
                    + "GREATEST(i.lan_nodes_required-i.lan_nodes_available,0) AS `LAN missing`, "
                    + "i.installation_ready AS `Ready`, COALESCE(SUM(CASE WHEN c.charge_type IN "
                    + "('INSTALLATION','PC_PURCHASE','LAN_PURCHASE') THEN c.amount ELSE 0 END),0) "
                    + "AS `Installation and infrastructure (KSh)` FROM institutions i "
                    + "LEFT JOIN charges c ON c.institution_id=i.id "
                    + "GROUP BY i.id, i.name, i.user_count, i.computers_required, i.computers_available, "
                    + "i.lan_nodes_required, i.lan_nodes_available, i.installation_ready ORDER BY i.name";
            case PAYMENTS_BY_INSTITUTION -> "SELECT i.category AS `Category`, i.name AS `Institution`, "
                    + "c.charge_type AS `Service`, SUM(p.amount) AS `Received (KSh)` "
                    + "FROM payments p JOIN institutions i ON p.institution_id=i.id "
                    + "JOIN charges c ON c.id=p.charge_id "
                    + "GROUP BY i.category, i.id, i.name, c.charge_type "
                    + "ORDER BY i.category, i.name, c.charge_type";
            case CHARGES_BY_CATEGORY -> "SELECT i.category AS `Category`, c.charge_type AS `Service`, "
                    + "SUM(c.amount) AS `Generated (KSh)` FROM charges c "
                    + "JOIN institutions i ON i.id=c.institution_id "
                    + "GROUP BY i.category, c.charge_type ORDER BY i.category, c.charge_type";
            case CHARGES_BY_INSTITUTION -> "SELECT i.name AS `Institution`, c.charge_type AS `Service`, "
                    + "SUM(c.amount) AS `Generated (KSh)` FROM charges c "
                    + "JOIN institutions i ON i.id=c.institution_id "
                    + "GROUP BY i.id, i.name, c.charge_type ORDER BY i.name, c.charge_type";
            case OUTSTANDING_CHARGES -> "SELECT i.name AS `Institution`, c.charge_type AS `Service`, "
                    + "SUM(c.amount) AS `Outstanding (KSh)` FROM charges c "
                    + "JOIN institutions i ON i.id=c.institution_id WHERE c.paid=FALSE "
                    + "GROUP BY i.id, i.name, c.charge_type ORDER BY i.name, c.charge_type";
            case UPGRADED_PLANS -> "SELECT name AS `Institution`, category AS `Category`, "
                    + "bandwidth_mbps AS `Mbps`, ROUND(CASE bandwidth_mbps WHEN 4 THEN 1200 "
                    + "WHEN 10 THEN 2000 WHEN 20 THEN 3500 WHEN 25 THEN 4000 WHEN 50 THEN 7000 END "
                    + "* 0.90, 2) AS `Discounted monthly charge (KSh)` "
                    + "FROM institutions WHERE upgrade_discount=TRUE ORDER BY name";
        };
    }

    private long scalarLong(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            return result.getLong(1);
        }
    }

    private BigDecimal scalarMoney(Connection connection, String sql) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet result = statement.executeQuery(sql)) {
            result.next();
            BigDecimal value = result.getBigDecimal(1);
            return value == null ? BigDecimal.ZERO : value;
        }
    }

    private void validateInstitution(InstitutionForm form) {
        if (form.name() == null || form.name().isBlank()) {
            throw new IllegalArgumentException("Institution name is required.");
        }
        if (form.contactName() == null || form.contactName().isBlank()) {
            throw new IllegalArgumentException("Contact person is required.");
        }
        if (form.phone() == null || form.phone().isBlank()) {
            throw new IllegalArgumentException("Phone is required.");
        }
        if (form.email() == null || form.email().isBlank()) {
            throw new IllegalArgumentException("Email is required.");
        }
        if (!List.of("PRIMARY", "JUNIOR", "SENIOR", "COLLEGE").contains(form.category())) {
            throw new IllegalArgumentException("Choose a valid institution category.");
        }
        requireNonNegative(form.users(), "Number of users");
        if (form.users() == 0) throw new IllegalArgumentException("Number of users must be at least one.");
        requireNonNegative(form.computersRequired(), "Computers required");
        requireNonNegative(form.computersAvailable(), "Computers available");
        requireNonNegative(form.lanNodesRequired(), "LAN nodes required");
        requireNonNegative(form.lanNodesAvailable(), "LAN nodes available");
        BillingRules.monthlyRate(form.bandwidthMbps());
    }

    private void requireNonNegative(int value, String label) {
        if (value < 0) throw new IllegalArgumentException(label + " cannot be negative.");
    }

    private void rollback(Connection connection, Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }

    private record MonthlyAccount(int institutionId, BigDecimal amount, LocalDate billingMonth, boolean paid) {
    }
}
