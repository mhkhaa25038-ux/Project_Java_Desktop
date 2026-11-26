# LabSync — Computer Lab Management System

Java desktop application for managing computer laboratories, training, schedules, attendance, equipment and incidents.

## Requirements

- JDK 17 or later compatible with the project
- Maven 3.x
- MySQL 8.x
- JavaFX 21.0.5 (resolved by Maven)
- Apache NetBeans (optional)

## Setup and run

1. For a new, empty database only, import `database/LabSync_CSDL_Moi_Giu_7_Tai_Khoan.sql` into MySQL. Do not import it over an existing database. Back up existing data before making database changes.
2. Copy `config/db.properties.example` to `config/db.properties` and enter your local MySQL credentials. Alternatively, set `LABSYNC_DB_URL`, `LABSYNC_DB_USER`, and `LABSYNC_DB_PASSWORD`.
3. Open the folder containing `pom.xml` in NetBeans, select **Clean and Build**, then **Run Project**. Alternatively, run:

   ```sh
   mvn clean javafx:run
   ```

   On Windows, `RUN_LABSYNC.bat` can also launch the application if Maven is on PATH.

## User roles

- Administrator: accounts, password recovery and reports.
- Training Staff: students, classes, instructors and schedules.
- Instructor: attendance and incident reporting.
- Technical Staff: computer equipment, placement, incidents and maintenance.

## Project structure

- `src/main/java/` — application source code
- `src/main/resources/` — FXML and CSS resources
- `src/test/java/` — smoke-test source code
- `database/` — database schema and initial demonstration accounts
- `config/` — example database configuration
- `pom.xml` — Maven build configuration
- `nbactions.xml` — NetBeans run configuration

## Security notes

The SQL installation script includes seven existing demonstration accounts and three instructor profiles. Use only in a local demonstration environment. Change demo passwords before deployment and do not reuse personal passwords. Review demo account names and password hashes before making the repository public. Never commit your local `config/db.properties`, database backups containing real data, or other secrets.
