import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

public class CompanyManager {

    private final Map<String, Company> companyRegistry;
    private final boolean dbEnabled;

    public CompanyManager() {
        this(true);
    }

    public CompanyManager(boolean dbEnabled) {
        this.companyRegistry = new LinkedHashMap<>();
        this.dbEnabled = dbEnabled;
        if (dbEnabled) {
            loadFromDB();
        }
    }

    private void validateCompanyCriteria(Company company) throws ValidationException {
        if (company == null) {
            throw new ValidationException("company", "Company record cannot be null.");
        }
        if (company.getCompanyId() == null || company.getCompanyId().trim().isEmpty()) {
            throw new ValidationException("companyId", "Company ID cannot be blank.");
        }
        if (company.getCompanyName() == null || company.getCompanyName().trim().isEmpty()) {
            throw new ValidationException("companyName", "Company name is required.");
        }
        if (!(company.getMinimumCgpa() >= 0.0 && company.getMinimumCgpa() <= 10.0)) {
            throw new ValidationException("minCgpa", "Minimum CGPA criteria must be between 0.0 and 10.0.");
        }
        if (company.getMaximumBacklogs() < 0) {
            throw new ValidationException("maxBacklogs", "Maximum allowed backlogs cannot be negative.");
        }
    }

    public boolean addCompany(Company company) {
        return addCompanyWithStatus(company) == null;
    }

    public String addCompanyWithStatus(Company company) {
        try {
            validateCompanyCriteria(company);
            String normalizedId = company.getCompanyId().trim().toUpperCase();
            company.setCompanyId(normalizedId);
            company.setCompanyName(company.getCompanyName().trim());
            if (company.getEligibleBranches() == null) {
                company.setEligibleBranches(new ArrayList<>());
            }

            if (companyRegistry.containsKey(normalizedId)) {
                throw new DuplicateRecordException("Company", normalizedId);
            }

            if (dbEnabled && !insertIntoDB(company, normalizedId)) {
                return "DB_ERROR: Failed to save company to database.";
            }

            companyRegistry.put(normalizedId, company);
            System.out.println("Success: Company registered [" + normalizedId + " - " + company.getCompanyName() + "].");
            return null;
        } catch (DuplicateRecordException e) {
            System.out.println("Registration Rejected: " + e.getMessage());
            return "DUPLICATE: " + e.getMessage();
        } catch (ValidationException e) {
            System.out.println("Registration Rejected: " + e.getMessage());
            return "VALIDATION: " + e.getMessage();
        }
    }

    public void displayAllCompanies() {
        if (companyRegistry.isEmpty()) {
            System.out.println("Notice: No registered companies found.");
            return;
        }
        System.out.println("\n========== PARTICIPATING RECRUITERS (" + companyRegistry.size() + ") ==========");
        for (Company c : companyRegistry.values()) {
            c.display();
        }
    }

    public Company findCompanyById(String companyId) {
        if (companyId == null) return null;
        return companyRegistry.get(companyId.trim().toUpperCase());
    }

    public Company findCompanyByName(String name) {
        if (name == null || name.trim().isEmpty()) return null;
        String query = name.trim().toLowerCase();
        for (Company c : companyRegistry.values()) {
            if (c.getCompanyName().toLowerCase().contains(query)) {
                return c;
            }
        }
        return null;
    }

    public boolean updateCompany(String companyId, String newName, double newMinCgpa,
                                  int newMaxBacklogs, ArrayList<String> newBranches) {
        String key = companyId != null ? companyId.trim().toUpperCase() : "";
        Company existing = companyRegistry.get(key);
        if (existing == null) {
            System.out.println("Lookup Error: Company ID '" + companyId + "' not found.");
            return false;
        }

        ArrayList<String> safeBranches = newBranches != null ? newBranches : new ArrayList<>();
        Company draft = new Company(existing.getCompanyId(), newName, newMinCgpa, newMaxBacklogs, safeBranches);
        try {
            validateCompanyCriteria(draft);
            if (dbEnabled && !updateInDB(draft)) {
                return false;
            }
            existing.setCompanyName(newName.trim());
            existing.setMinimumCgpa(newMinCgpa);
            existing.setMaximumBacklogs(newMaxBacklogs);
            existing.setEligibleBranches(safeBranches);

            System.out.println("Success: Company criteria updated [" + key + "].");
            return true;
        } catch (ValidationException e) {
            System.out.println("Update Rejected: " + e.getMessage());
            return false;
        }
    }

    public boolean deleteCompany(String companyId) {
        String key = companyId != null ? companyId.trim().toUpperCase() : "";
        if (!companyRegistry.containsKey(key)) {
            System.out.println("Lookup Error: Company ID '" + companyId + "' not found.");
            return false;
        }
        if (dbEnabled && !deleteFromDB(key)) {
            return false;
        }
        companyRegistry.remove(key);
        System.out.println("Success: Company record removed [" + key + "].");
        return true;
    }

    public ArrayList<Company> getAllCompanies() {
        return new ArrayList<>(companyRegistry.values());
    }

    public int getCompanyCount() {
        return companyRegistry.size();
    }

    private boolean insertIntoDB(Company c, String normalizedId) {
        String sqlCompany = "INSERT INTO companies (company_id, company_name, minimum_cgpa, maximum_backlogs) " +
                            "VALUES (?, ?, ?, ?)";
        String sqlBranch  = "INSERT INTO company_branches (company_id, branch) VALUES (?, ?)";
        try {
            Connection conn = DBConnection.getConnection();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(sqlCompany)) {
                    ps.setString(1, normalizedId);
                    ps.setString(2, c.getCompanyName());
                    ps.setDouble(3, c.getMinimumCgpa());
                    ps.setInt(4, c.getMaximumBacklogs());
                    ps.executeUpdate();
                }
                for (String branch : c.getEligibleBranches()) {
                    try (PreparedStatement ps = conn.prepareStatement(sqlBranch)) {
                        ps.setString(1, normalizedId);
                        ps.setString(2, branch.toUpperCase());
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                try { conn.rollback(); } catch (SQLException ignored) {}
                System.out.println("DB Insert Error (company): " + e.getMessage());
                return false;
            } finally {
                try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
            }
            conn.commit();
            return true;
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ignored) {}
            System.out.println("DB Insert Error (company): " + e.getMessage());
            return false;
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    private boolean updateInDB(Company c) {
        String sqlCompany      = "UPDATE companies SET company_name=?, minimum_cgpa=?, maximum_backlogs=? WHERE company_id=?";
        String sqlDeleteBranch = "DELETE FROM company_branches WHERE company_id=?";
        String sqlBranch       = "INSERT INTO company_branches (company_id, branch) VALUES (?, ?)";
        Connection conn = DBConnection.getConnection();
        try {
            Connection conn = DBConnection.getConnection();
            conn.setAutoCommit(false);
            try {
                try (PreparedStatement ps = conn.prepareStatement(sqlCompany)) {
                    ps.setString(1, c.getCompanyName());
                    ps.setDouble(2, c.getMinimumCgpa());
                    ps.setInt(3, c.getMaximumBacklogs());
                    ps.setString(4, c.getCompanyId().toUpperCase());
                    ps.executeUpdate();
                }
                try (PreparedStatement ps = conn.prepareStatement(sqlDeleteBranch)) {
                    ps.setString(1, c.getCompanyId().toUpperCase());
                    ps.executeUpdate();
                }
                for (String branch : c.getEligibleBranches()) {
                    try (PreparedStatement ps = conn.prepareStatement(sqlBranch)) {
                        ps.setString(1, c.getCompanyId().toUpperCase());
                        ps.setString(2, branch.toUpperCase());
                        ps.executeUpdate();
                    }
                }
                conn.commit();
                return true;
            } catch (SQLException e) {
                try { conn.rollback(); } catch (SQLException ignored) {}
                System.out.println("DB Update Error (company): " + e.getMessage());
                return false;
            } finally {
                try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
            }
            conn.commit();
            return true;
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ignored) {}
            System.out.println("DB Update Error (company): " + e.getMessage());
            return false;
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    private boolean deleteFromDB(String companyId) {
        String sql = "DELETE FROM companies WHERE company_id=?";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setString(1, companyId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Delete Error (company): " + e.getMessage());
            return false;
        }
    }

    public void loadFromDB() {
        String sqlCompanies = "SELECT company_id, company_name, minimum_cgpa, maximum_backlogs FROM companies";
        String sqlBranches  = "SELECT branch FROM company_branches WHERE company_id=?";
        try {
            Connection conn = DBConnection.getConnection();
            try (PreparedStatement ps = conn.prepareStatement(sqlCompanies);
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String id      = rs.getString("company_id");
                    String name    = rs.getString("company_name");
                    double minCgpa = rs.getDouble("minimum_cgpa");
                    int maxBack    = rs.getInt("maximum_backlogs");

                    ArrayList<String> branches = new ArrayList<>();
                    try (PreparedStatement bps = conn.prepareStatement(sqlBranches)) {
                        bps.setString(1, id);
                        try (ResultSet brs = bps.executeQuery()) {
                            while (brs.next()) {
                                branches.add(brs.getString("branch"));
                            }
                        }
                    }

                    Company company = new Company(id, name, minCgpa, maxBack, branches);
                    companyRegistry.put(id.toUpperCase(), company);
                }
            }
        } catch (SQLException e) {
            System.out.println("Notice: Could not load companies from database: " + e.getMessage());
        }
    }
}
