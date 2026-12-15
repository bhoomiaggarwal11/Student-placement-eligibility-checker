import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public class DBInitializer {

    public static boolean initialize() {
        try {
            Connection conn = DBConnection.getConnection();
            try (Statement stmt = conn.createStatement()) {

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS students (" +
                "    student_id       VARCHAR(20)    NOT NULL PRIMARY KEY," +
                "    name             VARCHAR(100)   NOT NULL," +
                "    email            VARCHAR(100)   NOT NULL," +
                "    phone            VARCHAR(20)    NOT NULL," +
                "    branch           VARCHAR(20)    NOT NULL," +
                "    semester         INT            NOT NULL," +
                "    cgpa             DOUBLE         NOT NULL," +
                "    backlogs         INT            NOT NULL," +
                "    aptitude_score   INT            NOT NULL DEFAULT 0," +
                "    technical_score  INT            NOT NULL DEFAULT 0" +
                ")"
            );

            try {
                stmt.executeUpdate("ALTER TABLE students ADD COLUMN aptitude_score  INT NOT NULL DEFAULT 0");
            } catch (SQLException ignored) {}
            try {
                stmt.executeUpdate("ALTER TABLE students ADD COLUMN technical_score INT NOT NULL DEFAULT 0");
            } catch (SQLException ignored) {}

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS companies (" +
                "    company_id      VARCHAR(20)   NOT NULL PRIMARY KEY," +
                "    company_name    VARCHAR(100)  NOT NULL," +
                "    minimum_cgpa    DOUBLE        NOT NULL," +
                "    maximum_backlogs INT          NOT NULL" +
                ")"
            );

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS company_branches (" +
                "    company_id  VARCHAR(20)  NOT NULL," +
                "    branch      VARCHAR(20)  NOT NULL," +
                "    PRIMARY KEY (company_id, branch)," +
                "    FOREIGN KEY (company_id) REFERENCES companies(company_id) ON DELETE CASCADE" +
                ")"
            );

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS interview_slots (" +
                "    slot_id       VARCHAR(20)   NOT NULL PRIMARY KEY," +
                "    student_id    VARCHAR(20)   NOT NULL," +
                "    student_name  VARCHAR(100)  NOT NULL," +
                "    company_name  VARCHAR(100)  NOT NULL," +
                "    round_name    VARCHAR(100)  NOT NULL," +
                "    room          VARCHAR(100)  NOT NULL," +
                "    time_slot     VARCHAR(50)   NOT NULL," +
                "    drive_date    VARCHAR(30)   NOT NULL," +
                "    passed        BOOLEAN       NOT NULL DEFAULT FALSE" +
                ")"
            );

            try {
                stmt.executeUpdate("ALTER TABLE interview_slots ADD COLUMN passed BOOLEAN NOT NULL DEFAULT FALSE");
            } catch (SQLException ignored) {}

            System.out.println("Database tables verified / created successfully.");

            System.out.println("Database tables verified / created successfully.");
            return true;
            }
        } catch (SQLException e) {
            System.out.println("Database initialization failed: " + e.getMessage());
            return false;
        }
    }
}
