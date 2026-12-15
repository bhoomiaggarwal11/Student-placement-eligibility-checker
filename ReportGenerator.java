import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;

public class ReportGenerator {

    private static final String REPORTS_DIR = "reports";
    private static final String DASHBOARD_FILE = "dashboard.html";

    private static String getTimestamp() {
        return new SimpleDateFormat("yyyyMMdd_HHmmss").format(new Date());
    }

    private static void ensureOutputDirectory() {
        File dir = new File(REPORTS_DIR);
        if (!dir.exists()) {
            dir.mkdirs();
        }
    }

    public static String escapeCsv(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    private static ArrayList<Student> sortStudentsByRank(ArrayList<Student> studentList) {
        ArrayList<Student> sorted = studentList != null ? new ArrayList<>(studentList) : new ArrayList<>();
        sorted.sort((s1, s2) -> {
            int cmp = Double.compare(s2.getCgpa(), s1.getCgpa());
            if (cmp != 0) return cmp;
            return Integer.compare(s1.getBacklogs(), s2.getBacklogs());
        });
        return sorted;
    }

    public static void exportStudentReport(ArrayList<Student> studentList, String format) {
        ensureOutputDirectory();
        String extension = format != null && format.equalsIgnoreCase("csv") ? "csv" : "txt";
        String targetPath = REPORTS_DIR + "/students_audit_" + getTimestamp() + "." + extension;
        ArrayList<Student> sorted = sortStudentsByRank(studentList);

        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(targetPath), StandardCharsets.UTF_8))) {
            if ("csv".equalsIgnoreCase(extension)) {
                bw.write("Rank,StudentID,FullName,Email,Phone,Discipline,Semester,CGPA,ActiveBacklogs");
                bw.newLine();
                int rank = 1;
                for (Student s : sorted) {
                    bw.write(String.format("%d,%s,%s,%s,%s,%s,%d,%.2f,%d",
                            rank++, escapeCsv(s.getStudentId()), escapeCsv(s.getName()),
                            escapeCsv(s.getEmail()), escapeCsv(s.getPhone()),
                            escapeCsv(s.getBranch()), s.getSemester(), s.getCgpa(), s.getBacklogs()));
                    bw.newLine();
                }
            } else {
                bw.write("========================================================================\n");
                bw.write("                STUDENT ACADEMIC & PLACEMENT AUDIT REPORT               \n");
                bw.write("Generated On: " + new Date() + "\n");
                bw.write("========================================================================\n\n");
                int rank = 1;
                for (Student s : sorted) {
                    bw.write(String.format("Rank #%-3d | ID: %-8s | Name: %-20s | Branch: %-6s | CGPA: %-4.2f | Backlogs: %d\n",
                            rank++, s.getStudentId(), s.getName(), s.getBranch(), s.getCgpa(), s.getBacklogs()));
                }
                bw.write("\n------------------------------------------------------------------------\n");
                bw.write("Total Registered Cohort: " + sorted.size() + "\n");
            }
            System.out.println("Audit Report generated: " + targetPath);
        } catch (IOException e) {
            System.out.println("Failed to write student report: " + e.getMessage());
        }
    }

    public static void exportEligibleStudentsReport(ArrayList<Company> companyList,
                                                    ArrayList<Student> studentList, String format) {
        ensureOutputDirectory();
        String extension = format != null && format.equalsIgnoreCase("csv") ? "csv" : "txt";
        String targetPath = REPORTS_DIR + "/company_eligibility_matrix_" + getTimestamp() + "." + extension;

        ArrayList<Company> companies = companyList != null ? companyList : new ArrayList<>();
        ArrayList<Student> sortedStudents = sortStudentsByRank(studentList);

        int overallEligible = 0;
        for (Student s : sortedStudents) {
            for (Company c : companies) {
                if (EligibilityChecker.isEligible(s, c)) {
                    overallEligible++;
                    break;
                }
            }
        }
        int overallIneligible = sortedStudents.size() - overallEligible;

        try (BufferedWriter bw = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(targetPath), StandardCharsets.UTF_8))) {
            if ("csv".equalsIgnoreCase(extension)) {
                bw.write("Section,CompanyID,CompanyName,StudentID,CandidateName,Branch,CGPA,Backlogs,EligibleCount,IneligibleCount,Status");
                bw.newLine();
                bw.write(String.format("SUMMARY,-,-,-,-,-,-,-,%d,%d,TotalStudents=%d;TotalCompanies=%d",
                        overallEligible, overallIneligible, sortedStudents.size(), companies.size()));
                bw.newLine();

                for (Company c : companies) {
                    int eligibleCount = 0;
                    for (Student s : sortedStudents) {
                        if (EligibilityChecker.isEligible(s, c)) {
                            eligibleCount++;
                        }
                    }
                    int ineligibleCount = sortedStudents.size() - eligibleCount;

                    bw.write(String.format("COMPANY_STATS,%s,%s,-,-,-,-,-,%d,%d,MinCGPA=%.2f",
                            escapeCsv(c.getCompanyId()), escapeCsv(c.getCompanyName()),
                            eligibleCount, ineligibleCount, c.getMinimumCgpa()));
                    bw.newLine();

                    for (Student s : sortedStudents) {
                        if (EligibilityChecker.isEligible(s, c)) {
                            bw.write(String.format("ELIGIBLE_LIST,%s,%s,%s,%s,%s,%.2f,%d,%d,%d,ELIGIBLE",
                                    escapeCsv(c.getCompanyId()), escapeCsv(c.getCompanyName()),
                                    escapeCsv(s.getStudentId()), escapeCsv(s.getName()),
                                    escapeCsv(s.getBranch()), s.getCgpa(), s.getBacklogs(),
                                    eligibleCount, ineligibleCount));
                            bw.newLine();
                        }
                    }
                }
            } else {
                bw.write("========================================================================\n");
                bw.write("             COMPANY-SPECIFIC CANDIDATE ELIGIBILITY MATRIX              \n");
                bw.write("Generated On: " + new Date() + "\n");
                bw.write("========================================================================\n");
                bw.write(String.format("Overall Placement Statistics -> Total Students: %d | Companies: %d | Eligible: %d | Ineligible: %d\n",
                        sortedStudents.size(), companies.size(), overallEligible, overallIneligible));
                bw.write("========================================================================\n");

                for (Company c : companies) {
                    bw.write("\nRECRUITER: " + c.getCompanyName() + " (" + c.getCompanyId() + ")\n");
                    bw.write(String.format("Benchmark -> Min CGPA: %.2f | Max Backlogs: %d | Branches: %s\n",
                            c.getMinimumCgpa(), c.getMaximumBacklogs(),
                            c.getEligibleBranches().isEmpty() ? "All" : c.getEligibleBranches()));
                    bw.write("------------------------------------------------------------------------\n");

                    int count = 0;
                    for (Student s : sortedStudents) {
                        if (EligibilityChecker.isEligible(s, c)) {
                            bw.write(String.format("  [%s] %-20s (%-5s) | CGPA: %-4.2f | Backlogs: %d\n",
                                    s.getStudentId(), s.getName(), s.getBranch(), s.getCgpa(), s.getBacklogs()));
                            count++;
                        }
                    }
                    int ineligCount = sortedStudents.size() - count;
                    bw.write("  -> Eligible: " + count + " | Ineligible: " + ineligCount + "\n");
                }
            }
            System.out.println("Eligibility Matrix generated: " + targetPath);
        } catch (IOException e) {
            System.out.println("Failed to write eligibility matrix: " + e.getMessage());
        }
    }

    public static boolean syncLiveDashboard(ArrayList<Student> studentList, ArrayList<Company> companyList) {
        File htmlFile = new File(DASHBOARD_FILE);
        if (!htmlFile.exists()) {
            System.out.println("Notice: " + DASHBOARD_FILE + " not found in working directory.");
            return false;
        }

        try {
            StringBuilder content = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(new FileInputStream(htmlFile), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    content.append(line).append("\n");
                }
            }

            String html = content.toString();
            html = html.replaceAll("(?s)const students = \\[.*?\\];",
                    java.util.regex.Matcher.quoteReplacement("const students = " + JsonUtil.studentsToJson(studentList) + ";"));
            html = html.replaceAll("(?s)const companies = \\[.*?\\];",
                    java.util.regex.Matcher.quoteReplacement("const companies = " + JsonUtil.companiesToJson(companyList) + ";"));

            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(htmlFile), StandardCharsets.UTF_8))) {
                writer.write(html);
            }

            System.out.println(">> Web Dashboard synchronized with live database! (" + studentList.size() + " students, " + companyList.size() + " companies).");
            return true;
        } catch (Exception e) {
            System.out.println("Failed to synchronize web dashboard: " + e.getMessage());
            return false;
        }
    }
}
