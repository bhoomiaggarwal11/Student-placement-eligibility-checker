import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class ApiRouter implements HttpHandler {

    private final StudentManager studentManager;
    private final CompanyManager companyManager;
    private final InterviewScheduler scheduler;

    public ApiRouter(StudentManager sm, CompanyManager cm, InterviewScheduler sc) {
        this.studentManager = sm;
        this.companyManager = cm;
        this.scheduler      = sc;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        String path   = exchange.getRequestURI().getPath();
        String query  = exchange.getRequestURI().getQuery();

        exchange.getResponseHeaders().add("Access-Control-Allow-Origin",  "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");

        if (method.equalsIgnoreCase("OPTIONS")) { sendResponse(exchange, 200, "{}"); return; }

        try {
            if      (path.equals("/api/students")            && method.equals("GET"))    handleGetStudents(exchange);
            else if (path.equals("/api/students")            && method.equals("POST"))   handleAddStudent(exchange);
            else if (path.equals("/api/students/import-csv") && method.equals("POST"))   handleImportStudentsCsv(exchange);
            else if (path.startsWith("/api/students/")       && method.equals("PUT"))    handleUpdateStudent(exchange, path.substring("/api/students/".length()));
            else if (path.startsWith("/api/students/")       && method.equals("DELETE")) handleDeleteStudent(exchange, path.substring("/api/students/".length()));
            else if (path.equals("/api/companies")            && method.equals("GET"))   handleGetCompanies(exchange);
            else if (path.equals("/api/companies")            && method.equals("POST"))  handleAddCompany(exchange);
            else if (path.equals("/api/companies/import-csv") && method.equals("POST"))  handleImportCompaniesCsv(exchange);
            else if (path.startsWith("/api/companies/")       && method.equals("DELETE"))handleDeleteCompany(exchange, path.substring("/api/companies/".length()));
            else if (path.equals("/api/eligible")             && method.equals("GET"))   handleEligible(exchange, query);
            else if (path.equals("/api/slots")                && method.equals("GET"))   handleGetSlots(exchange);
            else if (path.equals("/api/slots/clear")          && method.equals("DELETE"))handleClearSlots(exchange);
            else if (path.equals("/api/stats")                && method.equals("GET"))   handleStats(exchange);
            else sendResponse(exchange, 404, JsonUtil.error("Endpoint not found: " + path));
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.error("Server error: " + e.getMessage()));
        }
    }

    /* ── GET /api/students ───────────────────────────── */
    private void handleGetStudents(HttpExchange ex) throws IOException {
        sendResponse(ex, 200, JsonUtil.studentsToJson(studentManager.getAllStudents()));
    }

    /* ── POST /api/students ──────────────────────────── */
    private void handleAddStudent(HttpExchange ex) throws IOException {
        Map<String, String> f = parseJson(readBody(ex));
        try {
            Student s = buildStudent(f);
            boolean added = studentManager.addStudent(s);
            if (added) sendResponse(ex, 201, JsonUtil.ok("Student added successfully."));
            else       sendResponse(ex, 409, JsonUtil.error("Student ID already exists or validation failed."));
        } catch (Exception e) {
            sendResponse(ex, 400, JsonUtil.error("Invalid input: " + e.getMessage()));
        }
    }

    /* ── POST /api/students/import-csv ──────────────── */
    private void handleImportStudentsCsv(HttpExchange ex) throws IOException {
        String body = readBody(ex);
        String[] lines = body.split("\\r?\\n");

        if (lines.length < 2) {
            sendResponse(ex, 400, JsonUtil.error("CSV is empty or has no data rows."));
            return;
        }

        String[] headers = lines[0].split(",");
        Map<String, Integer> col = new HashMap<>();
        for (int i = 0; i < headers.length; i++) {
            col.put(headers[i].trim().toLowerCase(), i);
        }

        int added = 0, skipped = 0;
        StringBuilder skippedList = new StringBuilder();

        for (int r = 1; r < lines.length; r++) {
            String line = lines[r].trim();
            if (line.isEmpty()) continue;

            String[] cells = splitCsvLine(line);
            try {
                String id       = getCell(cells, col, "studentid");
                String name     = getCell(cells, col, "name");
                String branch   = getCell(cells, col, "branch").toUpperCase();
                int    semester = Integer.parseInt(getCell(cells, col, "semester"));
                double cgpa     = Double.parseDouble(getCell(cells, col, "cgpa"));
                int    backlogs = Integer.parseInt(getCell(cells, col, "backlogs"));
                int    apt      = Integer.parseInt(getCell(cells, col, "aptitudescore"));
                int    tech     = Integer.parseInt(getCell(cells, col, "technicalscore"));

                String email = col.containsKey("email") ? getCell(cells, col, "email")
                                                        : id.toLowerCase() + "@placement.edu";
                String phone = col.containsKey("phone") ? getCell(cells, col, "phone") : "0000000000";

                Student s = new Student(id, name, email, phone, branch, semester, cgpa, backlogs, apt, tech);
                boolean ok = studentManager.addStudent(s);
                if (ok) added++;
                else  { skipped++; skippedList.append(id).append(" "); }
            } catch (Exception e) {
                skipped++;
                skippedList.append("row").append(r).append(" ");
            }
        }

        String msg = "Imported " + added + " student(s).";
        if (skipped > 0) msg += " Skipped " + skipped + " (duplicates/errors): " + skippedList.toString().trim();
        sendResponse(ex, 200, JsonUtil.ok(msg));
    }

    /* ── POST /api/companies/import-csv ─────────────── */
    private void handleImportCompaniesCsv(HttpExchange ex) throws IOException {
        String body = readBody(ex);
        String[] lines = body.split("\\r?\\n");

        if (lines.length < 2) {
            sendResponse(ex, 400, JsonUtil.error("CSV is empty or has no data rows."));
            return;
        }

        String[] headers = lines[0].split(",");
        Map<String, Integer> col = new HashMap<>();
        for (int i = 0; i < headers.length; i++) {
            col.put(headers[i].trim().toLowerCase(), i);
        }

        int added = 0, skipped = 0;
        StringBuilder skippedList = new StringBuilder();

        for (int r = 1; r < lines.length; r++) {
            String line = lines[r].trim();
            if (line.isEmpty()) continue;

            String[] cells = splitCsvLine(line);
            try {
                String id      = getCell(cells, col, "companyid");
                String name    = getCell(cells, col, "companyname");
                double minCgpa = Double.parseDouble(getCell(cells, col, "mincgpa"));
                int    maxBlog = Integer.parseInt(getCell(cells, col, "maxbacklogs"));
                String branchStr = col.containsKey("eligiblebranches") ? getCell(cells, col, "eligiblebranches") : "";

                ArrayList<String> branches = new ArrayList<>();
                for (String b : branchStr.split(",")) {
                    String t = b.trim().toUpperCase();
                    if (!t.isEmpty()) branches.add(t);
                }

                Company c = new Company(id, name, minCgpa, maxBlog, branches);
                boolean ok = companyManager.addCompany(c);
                if (ok) added++;
                else  { skipped++; skippedList.append(id).append(" "); }
            } catch (Exception e) {
                skipped++;
                skippedList.append("row").append(r).append(" ");
            }
        }

        String msg = "Imported " + added + " company(ies).";
        if (skipped > 0) msg += " Skipped " + skipped + " (duplicates/errors): " + skippedList.toString().trim();
        sendResponse(ex, 200, JsonUtil.ok(msg));
    }

    /* ── PUT /api/students/{id} ──────────────────────── */
    private void handleUpdateStudent(HttpExchange ex, String id) throws IOException {
        Map<String, String> f = parseJson(readBody(ex));
        try {
            boolean updated = studentManager.updateStudent(
                id,
                f.get("name"),
                f.get("email"),
                f.getOrDefault("phone", ""),
                f.getOrDefault("branch", "").toUpperCase(),
                Integer.parseInt(f.getOrDefault("semester", "1")),
                Double.parseDouble(f.getOrDefault("cgpa", "0")),
                Integer.parseInt(f.getOrDefault("backlogs", "0")),
                Integer.parseInt(f.getOrDefault("aptitudeScore", "0")),
                Integer.parseInt(f.getOrDefault("technicalScore", "0"))
            );
            if (updated) sendResponse(ex, 200, JsonUtil.ok("Student updated."));
            else         sendResponse(ex, 404, JsonUtil.error("Student not found."));
        } catch (Exception e) {
            sendResponse(ex, 400, JsonUtil.error("Invalid input: " + e.getMessage()));
        }
    }

    /* ── DELETE /api/students/{id} ───────────────────── */
    private void handleDeleteStudent(HttpExchange ex, String id) throws IOException {
        boolean deleted = studentManager.deleteStudent(id);
        if (deleted) sendResponse(ex, 200, JsonUtil.ok("Student deleted."));
        else         sendResponse(ex, 404, JsonUtil.error("Student not found."));
    }

    /* ── GET /api/companies ──────────────────────────── */
    private void handleGetCompanies(HttpExchange ex) throws IOException {
        sendResponse(ex, 200, JsonUtil.companiesToJson(companyManager.getAllCompanies()));
    }

    /* ── POST /api/companies ─────────────────────────── */
    private void handleAddCompany(HttpExchange ex) throws IOException {
        Map<String, String> f = parseJson(readBody(ex));
        try {
            ArrayList<String> branches = new ArrayList<>();
            for (String b : f.getOrDefault("branches", "").split(",")) {
                String t = b.trim().toUpperCase();
                if (!t.isEmpty()) branches.add(t);
            }
            Company c = new Company(f.get("id"), f.get("name"),
                Double.parseDouble(f.getOrDefault("minCgpa", "0")),
                Integer.parseInt(f.getOrDefault("maxBacklogs", "0")), branches);
            boolean added = companyManager.addCompany(c);
            if (added) sendResponse(ex, 201, JsonUtil.ok("Company added successfully."));
            else       sendResponse(ex, 409, JsonUtil.error("Company ID already exists or validation failed."));
        } catch (Exception e) {
            sendResponse(ex, 400, JsonUtil.error("Invalid input: " + e.getMessage()));
        }
    }

    /* ── DELETE /api/companies/{id} ──────────────────── */
    private void handleDeleteCompany(HttpExchange ex, String id) throws IOException {
        boolean deleted = companyManager.deleteCompany(id);
        if (deleted) sendResponse(ex, 200, JsonUtil.ok("Company deleted."));
        else         sendResponse(ex, 404, JsonUtil.error("Company not found."));
    }

    /* ── GET /api/eligible ───────────────────────────── */
    private void handleEligible(HttpExchange ex, String query) throws IOException {
        String companyId = getQueryParam(query, "companyId");
        if (companyId == null || companyId.isEmpty()) {
            sendResponse(ex, 400, JsonUtil.error("Missing companyId parameter.")); return;
        }
        Company company = companyManager.findCompanyById(companyId);
        if (company == null) { sendResponse(ex, 404, JsonUtil.error("Company not found.")); return; }

        ArrayList<Student> eligible = new ArrayList<>();
        for (Student s : studentManager.getAllStudents()) {
            if (EligibilityChecker.isEligible(s, company)) eligible.add(s);
        }
        sendResponse(ex, 200, JsonUtil.studentsToJson(eligible));
    }

    /* ── GET /api/slots ──────────────────────────────── */
    private void handleGetSlots(HttpExchange ex) throws IOException {
        sendResponse(ex, 200, JsonUtil.slotsToJson(scheduler.getScheduleList()));
    }

    /* ── DELETE /api/slots/clear ─────────────────────── */
    private void handleClearSlots(HttpExchange ex) throws IOException {
        scheduler.clearAllSchedules();
        sendResponse(ex, 200, JsonUtil.ok("All interview slots cleared."));
    }

    /* ── GET /api/stats ──────────────────────────────── */
    private void handleStats(HttpExchange ex) throws IOException {
        int totalStudents  = studentManager.getStudentCount();
        int totalCompanies = companyManager.getCompanyCount();
        int totalSlots     = scheduler.getScheduleList().size();
        int totalEligible  = 0;
        for (Company c : companyManager.getAllCompanies()) {
            for (Student s : studentManager.getAllStudents()) {
                if (EligibilityChecker.isEligible(s, c)) { totalEligible++; break; }
            }
        }
        sendResponse(ex, 200, String.format(
            "{\"totalStudents\":%d,\"totalCompanies\":%d,\"totalSlots\":%d,\"eligibleStudents\":%d}",
            totalStudents, totalCompanies, totalSlots, totalEligible));
    }

    /* ── Helpers ─────────────────────────────────────── */
    private Student buildStudent(Map<String, String> f) {
        return new Student(
            f.get("id"),
            f.get("name"),
            f.getOrDefault("email", f.getOrDefault("id", "").toLowerCase() + "@placement.edu"),
            f.getOrDefault("phone", "0000000000"),
            f.getOrDefault("branch", "").toUpperCase(),
            Integer.parseInt(f.getOrDefault("semester", "1")),
            Double.parseDouble(f.getOrDefault("cgpa", "0")),
            Integer.parseInt(f.getOrDefault("backlogs", "0")),
            Integer.parseInt(f.getOrDefault("aptitudeScore", "0")),
            Integer.parseInt(f.getOrDefault("technicalScore", "0"))
        );
    }

    private String[] splitCsvLine(String line) {
        ArrayList<String> cells = new ArrayList<>();
        boolean inQuotes = false;
        StringBuilder cur = new StringBuilder();
        for (char ch : line.toCharArray()) {
            if (ch == '"') { inQuotes = !inQuotes; }
            else if (ch == ',' && !inQuotes) { cells.add(cur.toString().trim()); cur.setLength(0); }
            else { cur.append(ch); }
        }
        cells.add(cur.toString().trim());
        return cells.toArray(new String[0]);
    }

    private String getCell(String[] cells, Map<String, Integer> col, String key) {
        Integer idx = col.get(key);
        if (idx == null || idx >= cells.length) return "";
        return cells[idx].trim();
    }

    private void sendResponse(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) { os.write(bytes); }
    }

    private String readBody(HttpExchange ex) throws IOException {
        try (InputStream is = ex.getRequestBody()) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private Map<String, String> parseJson(String json) {
        Map<String, String> map = new HashMap<>();
        if (json == null || json.trim().isEmpty()) return map;
        json = json.trim();
        if (json.startsWith("{")) json = json.substring(1);
        if (json.endsWith("}"))   json = json.substring(0, json.length() - 1);
        for (String pair : json.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)")) {
            int colon = pair.indexOf(':');
            if (colon == -1) continue;
            String key = pair.substring(0, colon).trim().replaceAll("^\"|\"$", "");
            String val = pair.substring(colon + 1).trim().replaceAll("^\"|\"$", "");
            map.put(key, val);
        }
        return map;
    }

    private String getQueryParam(String query, String key) {
        if (query == null) return null;
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equalsIgnoreCase(key)) return kv[1];
        }
        return null;
    }
}
