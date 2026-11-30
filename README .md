# LabSync – Computer Lab Management System

LabSync is a Java desktop application for managing computer laboratories, training activities, practical sessions, attendance, equipment, and incident reports.

## Main Features

- Student management and class enrollment
- Training technologies, classes, weekly schedules, and instructor assignments
- Practical session scheduling and room allocation
- Laboratory and computer management
- Attendance management and review
- Incident reporting with optional image attachments and maintenance tracking
- Role-based access control and Excel report export

## Technologies and Requirements

- JDK 17 or later (Java 17 target)
- JavaFX 21.0.5
- Apache Maven
- MySQL Server 8.x
- MySQL Connector/J 8.4.0 (JDBC)
- Apache POI 5.5.1
- Apache NetBeans IDE (optional)

## Installation and Running

1. Clone the repository or download and extract the source code.
2. Start MySQL Server and execute `database/LabSync_CSDL.sql` using MySQL Workbench or another MySQL client. The script creates the `labsync_db` database, which must not already exist. Back up any existing database before replacing it.
3. Copy `config/db.properties.example` to `config/db.properties` and enter your local MySQL credentials.

   ```properties
   db.url=jdbc:mysql://localhost:3306/labsync_db?useUnicode=true&characterEncoding=utf8&connectionTimeZone=LOCAL
   db.user=root
   db.password=YOUR_MYSQL_PASSWORD
   ```

4. Open the folder containing `pom.xml` as a Maven project in Apache NetBeans. Select **Clean and Build**, then **Run Project (F6)**. Alternatively, from the project root with Maven installed, run:

   ```bash
   mvn clean javafx:run
   ```

   On Windows, `RUN_LABSYNC.bat` is also available when Maven is on PATH.
5. Sign in with the initial administrator username `admin_demo`. Obtain the initial password from the project team, then create accounts and configure the training and laboratory data as needed.

## User Roles

| Role | Responsibility |
| --- | --- |
| Administrator | User account and system administration |
| Training Staff | Students, classes, enrollment, scheduling, and training records |
| Instructor | Assigned teaching sessions, attendance, and equipment incident reporting |
| Technical Staff | Laboratories, computers, incident handling, and maintenance |

## Database and Security

The submission SQL initializes the database schema, four system roles, and one administrator account. No operational sample records are included. Incident images are stored in MySQL. Local database credentials belong in `config/db.properties`, which must not be committed to Git.

## Project Structure

```text
config/       Database configuration template
database/     Database initialization script
src/main/     Java source code and application resources
src/test/     Smoke tests
pom.xml       Maven project configuration
nbactions.xml NetBeans run configuration
```
