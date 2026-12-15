# JDBC Setup Guide

## 1. Install MySQL
Make sure MySQL Server is running locally on port 3306.

## 2. Create the database and tables
Two ways — pick one:

**Option A — using the SQL script (recommended):**
```
mysql -u root -p < placement_db.sql
```

**Option B — manually in MySQL shell:**
```sql
SOURCE placement_db.sql;
```

The script creates the `placement_db` database and all 4 tables in one shot.
`DBInitializer.java` will also auto-create tables on first run if they don't exist yet.

## 3. Configure credentials
Set environment variables before running the server (never commit real passwords to source code):
```powershell
$env:DB_USER="root"
$env:DB_PASSWORD="your_mysql_password"
```
Or copy `.env.example` to `.env` (which is ignored by Git) and fill in `DB_USER` and `DB_PASSWORD`.

## 4. Download the MySQL JDBC driver
Download `mysql-connector-j-<version>.jar` from:
https://dev.mysql.com/downloads/connector/j/

Place the JAR in the project folder (e.g. `mysql-connector-j-8.3.0.jar`).

## 5. Compile
```
javac -cp .;mysql-connector-j-8.3.0.jar *.java
```

## 6. Run
```
java -cp .;mysql-connector-j-8.3.0.jar Main
```

Then open **http://localhost:8080** in your browser.

On first run, `DBInitializer` will automatically create the four tables:
- `students`
- `companies`
- `company_branches`
- `interview_slots`

## Database schema

```
students
  student_id  VARCHAR(20) PK
  name        VARCHAR(100)
  email       VARCHAR(100)
  phone       VARCHAR(20)
  branch      VARCHAR(20)
  semester    INT
  cgpa        DOUBLE
  backlogs    INT

companies
  company_id       VARCHAR(20) PK
  company_name     VARCHAR(100)
  minimum_cgpa     DOUBLE
  maximum_backlogs INT

company_branches
  company_id  VARCHAR(20) FK → companies
  branch      VARCHAR(20)
  PK(company_id, branch)

interview_slots
  slot_id      VARCHAR(20) PK
  student_id   VARCHAR(20)
  student_name VARCHAR(100)
  company_name VARCHAR(100)
  round_name   VARCHAR(100)
  room         VARCHAR(100)
  time_slot    VARCHAR(50)
  drive_date   VARCHAR(30)
```
