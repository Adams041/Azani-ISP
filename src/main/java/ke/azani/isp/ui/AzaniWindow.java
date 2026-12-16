package ke.azani.isp.ui;

import ke.azani.isp.model.Charge;
import ke.azani.isp.model.InstitutionForm;
import ke.azani.isp.model.ReportData;
import ke.azani.isp.service.AzaniService;
import ke.azani.isp.service.BillingRules;
import ke.azani.isp.service.DashboardSummary;
import ke.azani.isp.service.ReportType;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.BufferedWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.YearMonth;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.function.Consumer;

/** Main Swing window. Database workflows are delegated to AzaniService. */
public final class AzaniWindow {
    private static final Color NAVY = new Color(22, 38, 64);
    private static final Color BLUE = new Color(36, 112, 184);
    private static final Color CYAN = new Color(31, 172, 190);
    private static final Color CANVAS = new Color(243, 246, 250);
    private static final Color TEXT = new Color(38, 52, 72);
    private static final String DASHBOARD = "dashboard";
    private static final String INSTITUTIONS = "institutions";
    private static final String ASSESSMENT = "assessment";
    private static final String PAYMENTS = "payments";
    private static final String BILLING = "billing";
    private static final String REPORTS = "reports";

    private final AzaniService service;
    private final JFrame frame = new JFrame("Azani ISP | Information System");
    private final CardLayout pageLayout = new CardLayout();
    private final JPanel pages = new JPanel(pageLayout);
    private final JLabel footerStatus = new JLabel("Ready");
    private final JLabel[] dashboardValues = new JLabel[4];
    private final JTable institutionTable = table();
    private final JTable paymentTable = table();
    private final JTable reportTable = table();
    private final JComboBox<ReportType> reportType = new JComboBox<>(ReportType.values());
    private final JComboBox<Charge> chargeChoice = new JComboBox<>();
    private final JTextField paymentInstitutionId = field();
    private final JTextField reportSearch = field();
    private boolean working;

    public AzaniWindow(AzaniService service) {
        this.service = service;
        buildWindow();
        refreshDashboard();
        loadInstitutions();
    }

    public void show() {
        frame.setVisible(true);
    }

    private void buildWindow() {
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1120, 740));
        frame.setSize(1280, 820);
        frame.setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(CANVAS);
        root.add(buildSidebar(), BorderLayout.WEST);
        JPanel workArea = new JPanel(new BorderLayout());
        workArea.setBackground(CANVAS);
        workArea.add(buildHeader(), BorderLayout.NORTH);
        buildPages();
        workArea.add(pages, BorderLayout.CENTER);
        footerStatus.setForeground(new Color(95, 110, 130));
        footerStatus.setBorder(BorderFactory.createEmptyBorder(8, 20, 10, 20));
        workArea.add(footerStatus, BorderLayout.SOUTH);
        root.add(workArea, BorderLayout.CENTER);
        frame.setContentPane(root);
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(NAVY);
        sidebar.setPreferredSize(new Dimension(225, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 14, 16, 14));

        JPanel brand = new JPanel(new BorderLayout(0, 6));
        brand.setOpaque(false);
        JLabel mark = new JLabel("A");
        mark.setOpaque(true);
        mark.setBackground(CYAN);
        mark.setForeground(Color.WHITE);
        mark.setFont(new Font("SansSerif", Font.BOLD, 24));
        mark.setHorizontalAlignment(JLabel.CENTER);
        mark.setPreferredSize(new Dimension(42, 42));
        JLabel name = new JLabel("AZANI ISP");
        name.setForeground(Color.WHITE);
        name.setFont(new Font("SansSerif", Font.BOLD, 17));
        JLabel caption = new JLabel("INFORMATION SYSTEM");
        caption.setForeground(new Color(164, 184, 209));
        caption.setFont(new Font("SansSerif", Font.PLAIN, 9));
        JPanel brandText = new JPanel(new BorderLayout());
        brandText.setOpaque(false);
        brandText.add(name, BorderLayout.CENTER);
        brandText.add(caption, BorderLayout.SOUTH);
        brand.add(mark, BorderLayout.WEST);
        brand.add(brandText, BorderLayout.CENTER);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 2, 32, 2));
        sidebar.add(brand, BorderLayout.NORTH);

        JPanel navigation = new JPanel(new java.awt.GridLayout(0, 1, 0, 8));
        navigation.setOpaque(false);
        addNav(navigation, "Overview", DASHBOARD);
        addNav(navigation, "Institutions", INSTITUTIONS);
        addNav(navigation, "Site assessment", ASSESSMENT);
        addNav(navigation, "Payments", PAYMENTS);
        addNav(navigation, "Billing & upgrades", BILLING);
        addNav(navigation, "Reports", REPORTS);
        sidebar.add(navigation, BorderLayout.CENTER);

        JLabel course = new JLabel("<html><div style='line-height:1.6'>SCO 200<br>Object Oriented Programming II</div></html>");
        course.setForeground(new Color(164, 184, 209));
        course.setFont(new Font("SansSerif", Font.PLAIN, 11));
        course.setBorder(BorderFactory.createEmptyBorder(18, 5, 0, 5));
        sidebar.add(course, BorderLayout.SOUTH);
        return sidebar;
    }

    private void addNav(JPanel navigation, String text, String page) {
        JButton button = new JButton(text);
        button.setHorizontalAlignment(JButton.LEFT);
        button.setForeground(new Color(226, 234, 245));
        button.setBackground(NAVY);
        button.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 10));
        button.setFocusPainted(false);
        button.addActionListener(event -> pageLayout.show(pages, page));
        navigation.add(button);
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Color.WHITE);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(225, 231, 239)),
                BorderFactory.createEmptyBorder(16, 24, 16, 24)));
        JPanel title = new JPanel(new BorderLayout(0, 4));
        title.setOpaque(false);
        JLabel heading = new JLabel("Azani Internet Service Provider");
        heading.setForeground(TEXT);
        heading.setFont(new Font("SansSerif", Font.BOLD, 19));
        JLabel subheading = new JLabel("Manage institution connectivity, payments and reporting");
        subheading.setForeground(new Color(104, 119, 139));
        title.add(heading, BorderLayout.NORTH);
        title.add(subheading, BorderLayout.SOUTH);
        JButton refresh = actionButton("Refresh");
        refresh.addActionListener(event -> refreshDashboard());
        header.add(title, BorderLayout.WEST);
        header.add(refresh, BorderLayout.EAST);
        return header;
    }

    private void buildPages() {
        pages.setBackground(CANVAS);
        pages.add(dashboardPage(), DASHBOARD);
        pages.add(institutionsPage(), INSTITUTIONS);
        pages.add(assessmentPage(), ASSESSMENT);
        pages.add(paymentsPage(), PAYMENTS);
        pages.add(billingPage(), BILLING);
        pages.add(reportsPage(), REPORTS);
    }

    private JPanel dashboardPage() {
        JPanel page = page();
        JPanel cards = new JPanel(new java.awt.GridLayout(1, 4, 14, 0));
        cards.setOpaque(false);
        String[] labels = {"Institutions", "Payments received", "Outstanding balance", "Disconnected"};
        for (int i = 0; i < labels.length; i++) {
            JPanel card = new JPanel(new BorderLayout(0, 14));
            card.setBackground(Color.WHITE);
            card.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(225, 231, 239)),
                    BorderFactory.createEmptyBorder(18, 18, 18, 18)));
            JLabel label = new JLabel(labels[i]);
            label.setForeground(new Color(99, 114, 134));
            dashboardValues[i] = new JLabel("—");
            dashboardValues[i].setForeground(i == 3 ? new Color(195, 91, 77) : NAVY);
            dashboardValues[i].setFont(new Font("SansSerif", Font.BOLD, 25));
            card.add(label, BorderLayout.NORTH);
            card.add(dashboardValues[i], BorderLayout.CENTER);
            cards.add(card);
        }
        JPanel welcome = panel("Welcome to the Azani ISP workspace");
        JLabel directions = new JLabel("<html><div style='padding:8px;line-height:1.8'>"
                + "Register institutions and record contact details. Capture infrastructure readiness, "
                + "then issue installation and monthly charges. The Reports workspace provides the "
                + "registered-institution list, defaulters, disconnections, infrastructure costs and "
                + "service totals. All displayed data is read from the MySQL database.</div></html>");
        welcome.add(directions, BorderLayout.CENTER);
        page.add(cards, BorderLayout.NORTH);
        page.add(welcome, BorderLayout.CENTER);
        return page;
    }

    private JPanel institutionsPage() {
        JPanel page = page();
        JPanel form = form("Register an institution");
        JTextField name = field();
        JComboBox<String> category = new JComboBox<>(new String[] {"PRIMARY", "JUNIOR", "SENIOR", "COLLEGE"});
        JTextField contact = field();
        JTextField phone = field();
        JTextField email = field();
        JTextField users = numberField("1");
        JTextField computersRequired = numberField("0");
        JTextField computersAvailable = numberField("0");
        JTextField nodesRequired = numberField("0");
        JTextField nodesAvailable = numberField("0");
        JComboBox<Integer> bandwidth = new JComboBox<>(new Integer[] {4, 10, 20, 25, 50});
        addField(form, 0, "Institution name", name);
        addField(form, 1, "Category", category);
        addField(form, 2, "Contact person", contact);
        addField(form, 3, "Phone", phone);
        addField(form, 4, "Email", email);
        addField(form, 5, "Number of users", users);
        addField(form, 6, "Computers required / available", pair(computersRequired, computersAvailable));
        addField(form, 7, "LAN nodes required / available", pair(nodesRequired, nodesAvailable));
        addField(form, 8, "Initial bandwidth", bandwidth);
        JButton save = actionButton("Register institution");
        addButton(form, 9, save);
        save.addActionListener(event -> {
            try {
                InstitutionForm input = new InstitutionForm(
                        required(name, "Institution name"),
                        (String) category.getSelectedItem(),
                        required(contact, "Contact person"),
                        required(phone, "Phone"),
                        required(email, "Email"),
                        integer(users, "Number of users", 1, 100000),
                        integer(computersRequired, "Computers required", 0, 100000),
                        integer(computersAvailable, "Computers available", 0, 100000),
                        integer(nodesRequired, "LAN nodes required", 0, 100000),
                        integer(nodesAvailable, "LAN nodes available", 0, 100000),
                        (Integer) bandwidth.getSelectedItem());
                runTask("Registering institution...", () -> service.registerInstitution(input), id -> {
                    clear(name, contact, phone, email);
                    loadInstitutions();
                    showInfo("Institution registered with ID " + id
                            + ". Registration charge: KSh " + BillingRules.REGISTRATION_FEE + ".");
                });
            } catch (IllegalArgumentException exception) {
                showError(exception.getMessage());
            }
        });

        JPanel listing = panel("Registered institutions");
        JButton refresh = secondaryButton("Refresh list");
        refresh.addActionListener(event -> loadInstitutions());
        listing.add(refresh, BorderLayout.NORTH);
        listing.add(new JScrollPane(institutionTable), BorderLayout.CENTER);
        page.add(form, BorderLayout.NORTH);
        page.add(listing, BorderLayout.CENTER);
        return page;
    }

    private JPanel assessmentPage() {
        JPanel page = page();
        JPanel form = form("Record site assessment");
        JTextField id = numberField("");
        JTextField users = numberField("1");
        JTextField pcRequired = numberField("0");
        JTextField pcAvailable = numberField("0");
        JTextField lanRequired = numberField("0");
        JTextField lanAvailable = numberField("0");
        addField(form, 0, "Institution ID", id);
        addField(form, 1, "Number of users", users);
        addField(form, 2, "Computers required / available", pair(pcRequired, pcAvailable));
        addField(form, 3, "LAN nodes required / available", pair(lanRequired, lanAvailable));
        JLabel pricing = new JLabel("<html>LAN packages: 2–10 KSh 10,000; 11–20 KSh 20,000; "
                + "21–40 KSh 30,000; 41–100 KSh 40,000. One node has no listed price.</html>");
        pricing.setForeground(new Color(94, 108, 128));
        addField(form, 4, "Pricing", pricing);
        JButton assess = actionButton("Save site assessment");
        addButton(form, 5, assess);
        assess.addActionListener(event -> {
            try {
                int institutionId = integer(id, "Institution ID", 1, Integer.MAX_VALUE);
                int userCount = integer(users, "Number of users", 1, 100000);
                int requiredComputers = integer(pcRequired, "Computers required", 0, 100000);
                int availableComputers = integer(pcAvailable, "Computers available", 0, 100000);
                int requiredNodes = integer(lanRequired, "LAN nodes required", 0, 100000);
                int availableNodes = integer(lanAvailable, "LAN nodes available", 0, 100000);
                runTask("Saving site assessment...", () -> {
                    service.assessSite(institutionId, userCount, requiredComputers,
                            availableComputers, requiredNodes, availableNodes);
                    return requiredComputers <= availableComputers && requiredNodes <= availableNodes;
                }, ready -> {
                    loadInstitutions();
                    refreshDashboard();
                    showInfo(ready
                            ? "Site is ready. Installation charge of KSh "
                                    + BillingRules.INSTALLATION_FEE + " recorded."
                            : "Assessment saved. Missing computer and LAN package charges were recorded.");
                });
            } catch (IllegalArgumentException exception) {
                showError(exception.getMessage());
            }
        });
        JPanel help = panel("Assessment workflow");
        help.add(new JLabel("<html><div style='padding:8px;line-height:1.7'>"
                + "Enter the institution ID, then record required and available infrastructure. "
                + "The system records purchase charges for shortages. After purchase, save another "
                + "assessment with updated availability. Once all requirements are met, the installation "
                + "charge is created.</div></html>"), BorderLayout.CENTER);
        page.add(form, BorderLayout.NORTH);
        page.add(help, BorderLayout.CENTER);
        return page;
    }

    private JPanel paymentsPage() {
        JPanel page = page();
        JPanel form = form("Capture a payment");
        JTextField institutionId = paymentInstitutionId;
        JButton load = secondaryButton("Load unpaid charges");
        JButton capture = actionButton("Capture payment");
        addField(form, 0, "Institution ID", institutionId);
        addField(form, 1, "Unpaid charge", chargeChoice);
        addButton(form, 2, pair(load, capture));
        load.addActionListener(event -> {
            try {
                int id = integer(institutionId, "Institution ID", 1, Integer.MAX_VALUE);
                runTask("Loading unpaid charges...", () -> service.unpaidCharges(id), charges -> {
                    chargeChoice.removeAllItems();
                    charges.forEach(chargeChoice::addItem);
                    if (charges.isEmpty()) showInfo("No unpaid charges found for this institution.");
                });
            } catch (IllegalArgumentException exception) {
                showError(exception.getMessage());
            }
        });
        capture.addActionListener(event -> {
            Charge charge = (Charge) chargeChoice.getSelectedItem();
            try {
                int id = integer(institutionId, "Institution ID", 1, Integer.MAX_VALUE);
                if (charge == null) throw new IllegalArgumentException("Load and select an unpaid charge.");
                runTask("Recording payment...", () -> {
                    service.recordPayment(id, charge.id());
                    return charge.amount();
                }, amount -> {
                    loadPayments();
                    refreshDashboard();
                    showInfo("Payment captured: KSh " + amount + ".");
                });
            } catch (IllegalArgumentException exception) {
                showError(exception.getMessage());
            }
        });
        JPanel history = panel("Payment history");
        JButton refresh = secondaryButton("Refresh payments");
        refresh.addActionListener(event -> loadPayments());
        history.add(refresh, BorderLayout.NORTH);
        history.add(new JScrollPane(paymentTable), BorderLayout.CENTER);
        page.add(form, BorderLayout.NORTH);
        page.add(history, BorderLayout.CENTER);
        return page;
    }

    private JPanel billingPage() {
        JPanel page = page();
        JPanel actions = new JPanel(new java.awt.GridLayout(1, 2, 14, 0));
        actions.setOpaque(false);
        JPanel bill = form("Generate monthly invoices");
        JTextField month = field();
        month.setText(YearMonth.now().toString());
        addField(bill, 0, "Billing month (YYYY-MM)", month);
        JButton generate = actionButton("Generate bills");
        addButton(bill, 1, generate);
        generate.addActionListener(event -> {
            try {
                YearMonth billingMonth = YearMonth.parse(required(month, "Billing month"));
                runTask("Generating monthly bills...", () -> service.generateMonthlyBills(billingMonth), count -> {
                    refreshDashboard();
                    showInfo(count + " monthly bill(s) generated for " + billingMonth + ".");
                });
            } catch (RuntimeException exception) {
                showError("Enter a valid billing month in YYYY-MM format.");
            }
        });

        JPanel upgrade = form("Upgrade bandwidth");
        JTextField institutionId = field();
        JComboBox<Integer> newSpeed = new JComboBox<>(new Integer[] {4, 10, 20, 25, 50});
        addField(upgrade, 0, "Institution ID", institutionId);
        addField(upgrade, 1, "New bandwidth (Mbps)", newSpeed);
        JButton apply = actionButton("Apply upgrade");
        addButton(upgrade, 2, apply);
        apply.addActionListener(event -> {
            try {
                int id = integer(institutionId, "Institution ID", 1, Integer.MAX_VALUE);
                int speed = (Integer) newSpeed.getSelectedItem();
                runTask("Applying bandwidth upgrade...", () -> service.upgradeBandwidth(id, speed), amount ->
                        showInfo("Plan upgraded. Discounted monthly charge is KSh " + amount + "."));
            } catch (IllegalArgumentException exception) {
                showError(exception.getMessage());
            }
        });
        actions.add(bill);
        actions.add(upgrade);
        JPanel rules = panel("Billing and overdue rules");
        rules.add(new JLabel("<html><div style='padding:8px;line-height:1.8'>"
                + "Monthly charges are due at month end. Unpaid bills receive a 15% overdue fine. "
                + "If the bill and fine remain unpaid after the 10th day of the next month, the "
                + "account is marked disconnected. Once overdue amounts are settled, KSh 1,000 "
                + "reconnection fee is added. Bandwidth upgrades receive a 10% discount on the "
                + "new plan's monthly rate.</div></html>"), BorderLayout.CENTER);
        page.add(actions, BorderLayout.NORTH);
        page.add(rules, BorderLayout.CENTER);
        return page;
    }

    private JPanel reportsPage() {
        JPanel page = page();
        JPanel report = panel("Operational and financial reports");
        JPanel toolbar = new JPanel(new FlowLayout(FlowLayout.LEFT, 9, 5));
        toolbar.setOpaque(false);
        JButton run = actionButton("Run report");
        JButton export = secondaryButton("Export CSV");
        JButton refresh = secondaryButton("Refresh");
        toolbar.add(new JLabel("Select report"));
        toolbar.add(reportType);
        toolbar.add(run);
        toolbar.add(export);
        toolbar.add(new JLabel("Find"));
        reportSearch.setColumns(14);
        toolbar.add(reportSearch);
        toolbar.add(refresh);
        run.addActionListener(event -> loadReport());
        export.addActionListener(event -> exportReport());
        refresh.addActionListener(event -> loadReport());
        reportSearch.addActionListener(event -> filterReport());
        report.add(toolbar, BorderLayout.NORTH);
        report.add(new JScrollPane(reportTable), BorderLayout.CENTER);
        page.add(report, BorderLayout.CENTER);
        return page;
    }

    private void refreshDashboard() {
        runTask("Refreshing dashboard...", service::dashboardSummary, this::showSummary);
    }

    private void showSummary(DashboardSummary summary) {
        dashboardValues[0].setText(Long.toString(summary.institutionCount()));
        dashboardValues[1].setText("KSh " + summary.paymentsReceived());
        dashboardValues[2].setText("KSh " + summary.outstandingCharges());
        dashboardValues[3].setText(Long.toString(summary.disconnectedCount()));
    }

    private void loadInstitutions() {
        runTask("Loading registered institutions...", () ->
                service.runReport(ReportType.INSTITUTIONS), result -> {
                    setTable(institutionTable, result);
                    refreshDashboard();
                });
    }

    private void loadPayments() {
        runTask("Loading payments...", service::paymentHistory, result -> setTable(paymentTable, result));
    }

    private void loadReport() {
        ReportType selected = (ReportType) reportType.getSelectedItem();
        if (selected == null) return;
        runTask("Preparing " + selected + "...", () -> service.runReport(selected), this::setReportTable);
    }

    private void setReportTable(ReportData report) {
        reportTable.setModel(model(report));
        reportTable.setAutoCreateRowSorter(true);
        reportTable.setFillsViewportHeight(true);
        reportSearch.setText("");
        footerStatus.setText(report.rows().size() + " row(s) in " + reportType.getSelectedItem() + ".");
    }

    private void filterReport() {
        String needle = reportSearch.getText().trim().toLowerCase();
        javax.swing.table.TableRowSorter<DefaultTableModel> sorter =
                new javax.swing.table.TableRowSorter<>((DefaultTableModel) reportTable.getModel());
        reportTable.setRowSorter(sorter);
        if (needle.isEmpty()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(javax.swing.RowFilter.regexFilter("(?i)" + java.util.regex.Pattern.quote(needle)));
        }
    }

    private void exportReport() {
        if (reportTable.getColumnCount() == 0) {
            showError("Run a report before exporting it.");
            return;
        }
        JFileChooser chooser = new JFileChooser();
        chooser.setSelectedFile(Path.of("azani-report.csv").toFile());
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        try (BufferedWriter writer = Files.newBufferedWriter(
                chooser.getSelectedFile().toPath(), StandardCharsets.UTF_8)) {
            for (int column = 0; column < reportTable.getColumnCount(); column++) {
                if (column > 0) writer.write(",");
                writer.write(csv(reportTable.getColumnName(column)));
            }
            writer.newLine();
            for (int row = 0; row < reportTable.getRowCount(); row++) {
                for (int column = 0; column < reportTable.getColumnCount(); column++) {
                    if (column > 0) writer.write(",");
                    Object value = reportTable.getValueAt(row, column);
                    writer.write(csv(value == null ? "" : value.toString()));
                }
                writer.newLine();
            }
            showInfo("Report exported to " + chooser.getSelectedFile().getAbsolutePath() + ".");
        } catch (Exception exception) {
            showError("Could not export CSV: " + exception.getMessage());
        }
    }

    private String csv(String value) {
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private void setTable(JTable table, ReportData data) {
        table.setModel(model(data));
        table.setAutoCreateRowSorter(true);
        table.setFillsViewportHeight(true);
    }

    private DefaultTableModel model(ReportData data) {
        Object[][] rows = new Object[data.rows().size()][data.columns().size()];
        for (int row = 0; row < data.rows().size(); row++) {
            rows[row] = data.rows().get(row).toArray();
        }
        return new DefaultTableModel(rows, data.columns().toArray()) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    private <T> void runTask(String message, Callable<T> operation, Consumer<T> onSuccess) {
        if (working) return;
        working = true;
        footerStatus.setText(message);
        frame.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.WAIT_CURSOR));
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return operation.call();
            }

            @Override
            protected void done() {
                working = false;
                frame.setCursor(java.awt.Cursor.getDefaultCursor());
                try {
                    T result = get();
                    footerStatus.setText("Ready");
                    onSuccess.accept(result);
                } catch (Exception exception) {
                    Throwable cause = exception.getCause() == null ? exception : exception.getCause();
                    footerStatus.setText("The requested action failed.");
                    showError(cause.getMessage() == null ? cause.toString() : cause.getMessage());
                }
            }
        }.execute();
    }

    private static JPanel page() {
        JPanel panel = new JPanel(new BorderLayout(14, 14));
        panel.setBackground(CANVAS);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 22, 20, 22));
        return panel;
    }

    private static JPanel panel(String title) {
        JPanel panel = new JPanel(new BorderLayout(10, 10));
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(BorderFactory.createLineBorder(new Color(222, 229, 238)), title),
                BorderFactory.createEmptyBorder(8, 10, 10, 10)));
        return panel;
    }

    private static JPanel form(String title) {
        JPanel panel = new JPanel(new java.awt.GridBagLayout());
        panel.setBackground(Color.WHITE);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder(BorderFactory.createLineBorder(
                        new Color(222, 229, 238)), title),
                BorderFactory.createEmptyBorder(8, 10, 10, 10)));
        return panel;
    }

    private static void addField(JPanel panel, int row, String label, Component field) {
        GridBagConstraints left = new GridBagConstraints();
        left.gridx = 0;
        left.gridy = row;
        left.anchor = GridBagConstraints.WEST;
        left.insets = new Insets(5, 6, 5, 14);
        panel.add(new JLabel(label), left);
        GridBagConstraints right = new GridBagConstraints();
        right.gridx = 1;
        right.gridy = row;
        right.weightx = 1;
        right.fill = GridBagConstraints.HORIZONTAL;
        right.insets = new Insets(5, 0, 5, 6);
        panel.add(field, right);
    }

    private static void addButton(JPanel panel, int row, Component button) {
        GridBagConstraints constraints = new GridBagConstraints();
        constraints.gridx = 1;
        constraints.gridy = row;
        constraints.anchor = GridBagConstraints.WEST;
        constraints.insets = new Insets(8, 0, 5, 6);
        panel.add(button, constraints);
    }

    private static JPanel pair(Component left, Component right) {
        JPanel panel = new JPanel(new java.awt.GridLayout(1, 2, 8, 0));
        panel.setOpaque(false);
        panel.add(left);
        panel.add(right);
        return panel;
    }

    private static JTextField field() {
        JTextField field = new JTextField(22);
        field.setPreferredSize(new Dimension(250, 30));
        return field;
    }

    private static JTextField numberField(String value) {
        JTextField field = field();
        field.setText(value);
        return field;
    }

    private static JButton actionButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(BLUE);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        return button;
    }

    private static JButton secondaryButton(String text) {
        JButton button = new JButton(text);
        button.setBackground(new Color(235, 241, 248));
        button.setForeground(NAVY);
        button.setFocusPainted(false);
        return button;
    }

    private static JTable table() {
        JTable table = new JTable();
        table.setRowHeight(28);
        table.setFillsViewportHeight(true);
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 12));
        return table;
    }

    private static String required(JTextField field, String label) {
        String value = field.getText().trim();
        if (value.isEmpty()) throw new IllegalArgumentException(label + " is required.");
        return value;
    }

    private static int integer(JTextField field, String label, int minimum, int maximum) {
        try {
            int value = Integer.parseInt(field.getText().trim());
            if (value < minimum || value > maximum) throw new NumberFormatException();
            return value;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException(
                    label + " must be a whole number from " + minimum + " to " + maximum + ".");
        }
    }

    private static void clear(JTextField... fields) {
        for (JTextField field : fields) field.setText("");
    }

    private void showInfo(String message) {
        JOptionPane.showMessageDialog(frame, message, "Azani ISP", JOptionPane.INFORMATION_MESSAGE);
    }

    private void showError(String message) {
        JOptionPane.showMessageDialog(frame, message, "Azani ISP", JOptionPane.ERROR_MESSAGE);
    }
}
