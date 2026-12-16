# Azani ISP Information System

SCO 200 Object Oriented Programming II project for managing Azani ISP institution accounts, infrastructure assessments, payments and internet services.

## Features

- Register institutions and contact people.
- Record site assessments, computer/LAN purchase charges and installation readiness.
- Capture payments against outstanding charges.
- Generate monthly bills and apply the 10% upgrade discount.
- Track overdue fines and accounts due for disconnection.
- View dashboard totals and nine operational/financial reports.
- Export the selected report to CSV for spreadsheets or presentation material.

## Requirements

- Java 8 or later.
- Maven 3.6 or later.
- MySQL Server.

## Database setup

Run `schema.sql` in MySQL Workbench or from the MySQL command line. The script creates the `azani_isp` database and its tables.

The application defaults to `jdbc:mysql://localhost:3306/azani_isp`, user `root`, and an empty password. Ensure the MySQL server is running before opening the application. To use different settings, define:

- `AZANI_DB_URL`
- `AZANI_DB_USER`
- `AZANI_DB_PASSWORD`

## Open the desktop UI

Maven downloads MySQL Connector/J and compiles the project:

```sh
mvn clean compile exec:java
```

On Windows PowerShell, use the same command:

```powershell
mvn clean compile exec:java
```

After connecting, open the **Reports** tab to run the selected report automatically, or choose another report and click **Run report** to refresh it. The report table shows column headers even when there are no matching records. Use **Export CSV** to save the displayed report.

The existing console version can also be started with Maven:

```sh
mvn exec:java -Dexec.mainClass=AzaniISP
```
