import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class StudentManager {

    private final Map<String, Student> studentRegistry;
    private final boolean dbEnabled;

    public StudentManager() {
        this(true);
    }

    public StudentManager(boolean dbEnabled) {
        this.studentRegistry = new LinkedHashMap<>();
        this.dbEnabled = dbEnabled;
        if (dbEnabled) {
            loadFromDB();
        }
    }

    private void validateStudentData(Student s) throws ValidationException {
        if (s == null) {
            throw new ValidationException("student", "Student record cannot be null.");
        }
        if (s.getStudentId() == null || s.getStudentId().trim().isEmpty()) {
            throw new ValidationException("studentId", "ID cannot be empty.");
        }
        if (s.getName() == null || s.getName().trim().length() < 2) {
            throw new ValidationException("name", "Name must be at least 2 characters.");
        }
        if (s.getBranch() == null || s.getBranch().trim().isEmpty()) {
            throw new ValidationException("branch", "Branch cannot be empty.");
        }
        if (!(s.getCgpa() >= 0.0 && s.getCgpa() <= 10.0)) {
            throw new ValidationException("cgpa", "CGPA must be between 0.0 and 10.0.");
        }
        if (s.getBacklogs() < 0) {
            throw new ValidationException("backlogs", "Backlog count cannot be negative.");
        }
        if (s.getSemester() < 1 || s.getSemester() > 8) {
            throw new ValidationException("semester", "Semester must be within 1 to 8.");
        }
        if (s.getEmail() == null || !s.getEmail().trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new ValidationException("email", "A valid email address is required.");
        }
        if (s.getAptitudeScore() < 0 || s.getAptitudeScore() > 100) {
            throw new ValidationException("aptitudeScore", "Aptitude score must be between 0 and 100.");
        }
        if (s.getTechnicalScore() < 0 || s.getTechnicalScore() > 100) {
            throw new ValidationException("technicalScore", "Technical score must be between 0 and 100.");
        }
    }

    public boolean addStudent(Student student) {
        return addStudentWithStatus(student) == null;
    }

    public String addStudentWithStatus(Student student) {
        try {
            validateStudentData(student);
            String normalizedId = student.getStudentId().trim().toUpperCase();
            student.setStudentId(normalizedId);
            student.setName(student.getName().trim());
            student.setEmail(student.getEmail().trim());
            student.setPhone(student.getPhone() == null || student.getPhone().trim().isEmpty() ? "0000000000" : student.getPhone().trim());
            student.setBranch(student.getBranch().trim().toUpperCase());

            if (studentRegistry.containsKey(normalizedId)) {
                throw new DuplicateRecordException("Student", normalizedId);
            }

            if (dbEnabled && !insertIntoDB(student, normalizedId)) {
                return "DB_ERROR: Failed to save student to database.";
            }

            studentRegistry.put(normalizedId, student);
            System.out.println("Success: Student record saved [" + normalizedId + "].");
            return null;
        } catch (DuplicateRecordException e) {
            System.out.println("Registration Error: " + e.getMessage());
            return "DUPLICATE: " + e.getMessage();
        } catch (ValidationException e) {
            System.out.println("Registration Error: " + e.getMessage());
            return "VALIDATION: " + e.getMessage();
        }
    }

    public void displayAllStudents() {
        if (studentRegistry.isEmpty()) {
            System.out.println("Notice: No registered students found.");
            return;
        }
        System.out.println("\n========== REGISTERED STUDENTS (" + studentRegistry.size() + ") ==========");
        for (Student s : studentRegistry.values()) {
            s.display();
        }
    }

    public Student findStudentById(String studentId) {
        if (studentId == null) return null;
        return studentRegistry.get(studentId.trim().toUpperCase());
    }

    public boolean updateStudent(String studentId, String newName, String newEmail, String newPhone,
                                  String newBranch, int newSemester, double newCgpa, int newBacklogs,
                                  int newAptitude, int newTechnical) {
        return updateStudentWithStatus(studentId, newName, newEmail, newPhone, newBranch,
                newSemester, newCgpa, newBacklogs, newAptitude, newTechnical) == null;
    }

    public String updateStudentWithStatus(String studentId, String newName, String newEmail, String newPhone,
                                          String newBranch, int newSemester, double newCgpa, int newBacklogs,
                                          int newAptitude, int newTechnical) {
        String key = studentId != null ? studentId.trim().toUpperCase() : "";
        Student existing = studentRegistry.get(key);
        if (existing == null) {
            System.out.println("Lookup Error: Student ID '" + studentId + "' not found.");
            return "NOT_FOUND: Student ID '" + studentId + "' not found.";
        }

        String safePhone = (newPhone == null || newPhone.trim().isEmpty()) ? "0000000000" : newPhone.trim();
        String safeBranch = newBranch != null ? newBranch.trim().toUpperCase() : "";
        Student draft = new Student(existing.getStudentId(), newName, newEmail, safePhone,
                safeBranch, newSemester, newCgpa, newBacklogs, newAptitude, newTechnical);

        try {
            validateStudentData(draft);
            if (dbEnabled && !updateInDB(draft)) {
                return "DB_ERROR: Failed to update student in database.";
            }

            existing.setName(newName.trim());
            existing.setEmail(newEmail.trim());
            existing.setPhone(safePhone);
            existing.setBranch(safeBranch);
            existing.setSemester(newSemester);
            existing.setCgpa(newCgpa);
            existing.setBacklogs(newBacklogs);
            existing.setAptitudeScore(newAptitude);
            existing.setTechnicalScore(newTechnical);

            System.out.println("Success: Student record updated [" + key + "].");
            return null;
        } catch (ValidationException e) {
            System.out.println("Update Rejected: " + e.getMessage());
            return "VALIDATION: " + e.getMessage();
        }
    }

    public boolean deleteStudent(String studentId) {
        String key = studentId != null ? studentId.trim().toUpperCase() : "";
        if (!studentRegistry.containsKey(key)) {
            System.out.println("Lookup Error: Student ID '" + studentId + "' not found.");
            return false;
        }
        if (dbEnabled && !deleteFromDB(key)) {
            return false;
        }
        studentRegistry.remove(key);
        System.out.println("Success: Student record removed [" + key + "].");
        return true;
    }

    public ArrayList<Student> getAllStudents() {
        return new ArrayList<>(studentRegistry.values());
    }

    public int getStudentCount() {
        return studentRegistry.size();
    }

    private boolean insertIntoDB(Student s, String normalizedId) {
        String sql = "INSERT INTO students " +
                     "(student_id, name, email, phone, branch, semester, cgpa, backlogs, aptitude_score, technical_score) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setString(1, normalizedId);
            ps.setString(2, s.getName());
            ps.setString(3, s.getEmail());
            ps.setString(4, s.getPhone());
            ps.setString(5, s.getBranch());
            ps.setInt(6, s.getSemester());
            ps.setDouble(7, s.getCgpa());
            ps.setInt(8, s.getBacklogs());
            ps.setInt(9, s.getAptitudeScore());
            ps.setInt(10, s.getTechnicalScore());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Insert Error (student): " + e.getMessage());
            return false;
        }
    }

    private boolean updateInDB(Student s) {
        String sql = "UPDATE students SET name=?, email=?, phone=?, branch=?, semester=?, " +
                     "cgpa=?, backlogs=?, aptitude_score=?, technical_score=? WHERE student_id=?";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setString(1, s.getName());
            ps.setString(2, s.getEmail());
            ps.setString(3, s.getPhone());
            ps.setString(4, s.getBranch());
            ps.setInt(5, s.getSemester());
            ps.setDouble(6, s.getCgpa());
            ps.setInt(7, s.getBacklogs());
            ps.setInt(8, s.getAptitudeScore());
            ps.setInt(9, s.getTechnicalScore());
            ps.setString(10, s.getStudentId().toUpperCase());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Update Error (student): " + e.getMessage());
            return false;
        }
    }

    private boolean deleteFromDB(String studentId) {
        String sql = "DELETE FROM students WHERE student_id=?";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setString(1, studentId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Delete Error (student): " + e.getMessage());
            return false;
        }
    }

    public void loadFromDB() {
        String sql = "SELECT student_id, name, email, phone, branch, semester, cgpa, backlogs, " +
                     "aptitude_score, technical_score FROM students";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Student student = new Student(
                    rs.getString("student_id"),
                    rs.getString("name"),
                    rs.getString("email"),
                    rs.getString("phone"),
                    rs.getString("branch"),
                    rs.getInt("semester"),
                    rs.getDouble("cgpa"),
                    rs.getInt("backlogs"),
                    rs.getInt("aptitude_score"),
                    rs.getInt("technical_score")
                );
                studentRegistry.put(student.getStudentId().toUpperCase(), student);
            }
        } catch (SQLException e) {
            System.out.println("Notice: Could not load students from database: " + e.getMessage());
        }
    }
}
