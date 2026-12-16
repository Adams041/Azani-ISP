# Azani ISP Information System

SCO 200 Object Oriented Programming II project: a Java Swing and MySQL application for managing Azani's institution registrations, infrastructure assessments, payments, billing, and reports.

The original assignment brief is included at [`docs/AZANI_INTERNET_SERVICE_PROVIDER_INFORMATION_SYSTEM.pdf`](docs/AZANI_INTERNET_SERVICE_PROVIDER_INFORMATION_SYSTEM.pdf).

## What the application does

- Register primary, junior, senior, and college institutions with contact details.
- Assess user counts, computers, LAN nodes, and installation readiness.
- Generate registration, infrastructure, installation, and monthly charges.
- Capture payments against outstanding charges.
- Upgrade bandwidth and apply the assignment's 10% discount to the upgraded plan.
- Apply overdue fines, mark disconnected accounts, and add reconnection fees.
- Show a dashboard and reports for institutions, defaulters, disconnections, infrastructure, payments, category totals, and service aggregates.
- Filter report rows and export the selected report to CSV.

## Design

The runnable Maven application is under `src/main/java/ke/azani/isp`:

| Package | Responsibility |
| --- | --- |
| `config` | MySQL connection settings and JDBC connection creation |
| `model` | Validated application input and report/charge data |
| `service` | Database workflows, report queries, and assignment billing rules |
| `ui` | Swing window, forms, dashboard, report tables, and CSV export |

`src/test` contains focused unit tests for the specified rates and date calculations. The project targets Java 17 or newer and uses MySQL Connector/J through Maven.

## Database setup

1. Start MySQL Server.
2. Run `schema.sql` in MySQL Workbench or from the MySQL command line. It creates the `azani_isp` database and required tables.
3. Configure the database connection. Defaults are `jdbc:mysql://localhost:3306/azani_isp`, username `root`, and an empty password. For other settings, define:

   - `AZANI_DB_URL`
   - `AZANI_DB_USER`
   - `AZANI_DB_PASSWORD`

The password is read from the environment and is not stored in the repository. For a real deployment, use a restricted MySQL account rather than the root account.

## Build and run

Install a JDK 17+ and Maven, then run:

```sh
mvn clean test package
mvn dependency:copy-dependencies -DoutputDirectory=target/dependency
java -cp "target/azani-isp-information-system-1.0.0.jar:target/dependency/*" ke.azani.isp.AzaniApplication
```

On Windows, use a semicolon in the classpath:

```bat
java -cp "target\azani-isp-information-system-1.0.0.jar;target\dependency\*" ke.azani.isp.AzaniApplication
```

## Assignment interpretations

- LAN amounts are treated as flat package prices for the listed node bands. The brief does not price one node or more than 100 nodes, so the application asks for clarification rather than inventing a charge.
- Billing dates are calculated from the selected billing month: bills are due on its final day and disconnection occurs after the 10th of the following month if the monthly charge or fine is still unpaid.
- The brief does not specify whether a bandwidth-upgrade discount applies only once or to every later monthly bill. This implementation keeps the upgraded-plan discount on subsequent bills; confirm this interpretation with the lecturer.

## Demo suggestion

Register a sample school, record an assessment with one missing infrastructure item, pay the resulting charge, update the assessment, and pay the installation charge. Generate a monthly bill, capture payment, then open Reports and export the institution or infrastructure report to CSV.
