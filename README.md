# Azani ISP Information System

SCO 200 Object Oriented Programming II project for managing Azani ISP institution accounts, infrastructure assessments, payments and internet services.

## Assignment specification

The original project brief is included at [`docs/AZANI_INTERNET_SERVICE_PROVIDER_INFORMATION_SYSTEM.pdf`](docs/AZANI_INTERNET_SERVICE_PROVIDER_INFORMATION_SYSTEM.pdf). Use it as the source of the required business rules and functionality.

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
- MySQL Server.
- MySQL Connector/J JAR.

## Database setup

Run `schema.sql` in MySQL Workbench or from the MySQL command line. The script creates the `azani_isp` database and its tables.

The application defaults to `jdbc:mysql://localhost:3306/azani_isp`, user `root`, and an empty password. To use different settings, define:

- `AZANI_DB_URL`
- `AZANI_DB_USER`
- `AZANI_DB_PASSWORD`

## Compile and run the desktop UI

Place the MySQL Connector/J JAR in the project directory (replace `mysql-connector-j.jar` with its filename).

On Linux/macOS:

```sh
javac -cp mysql-connector-j.jar AzaniISPUI.java
java -cp .:mysql-connector-j.jar AzaniISPUI
```

On Windows:

```bat
javac -cp mysql-connector-j.jar AzaniISPUI.java
java -cp .;mysql-connector-j.jar AzaniISPUI
```

The existing terminal version can also be started with the same classpath and `AzaniISP` as the main class.
