import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

public class ApiRouter implements HttpHandler {

    private final StudentManager studentManager;
    private final CompanyManager companyManager;
    private final InterviewScheduler scheduler;

    public ApiRouter(StudentManager studentManager, CompanyManager companyManager, InterviewScheduler scheduler) {
        this.studentManager = studentManager;
        this.companyManager = companyManager;
        this.scheduler      = scheduler;
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod();
        URI uri = exchange.getRequestURI();
        String path = uri.getPath();
        String query = uri.getQuery();

        exchange.getResponseHeaders().add("Access-Control-Allow-Origin", "*");
        exchange.getResponseHeaders().add("Access-Control-Allow-Methods", "GET,POST,PUT,DELETE,OPTIONS");
        exchange.getResponseHeaders().add("Access-Control-Allow-Headers", "Content-Type");
        exchange.getResponseHeaders().add("Content-Type", "application/json; charset=UTF-8");

        if (method.equalsIgnoreCase("OPTIONS")) {
            sendResponse(exchange, 200, "{}");
            return;
        }

        try {
            if (path.equals("/api/students") && method.equals("GET")) {
                handleGetStudents(exchange);
            } else if (path.equals("/api/students") && method.equals("POST")) {
                handleAddStudent(exchange);
            } else if (path.startsWith("/api/students/") && method.equals("PUT")) {
                String id = path.substring("/api/students/".length());
                handleUpdateStudent(exchange, id);
            } else if (path.startsWith("/api/students/") && method.equals("DELETE")) {
                String id = path.substring("/api/students/".length());
                handleDeleteStudent(exchange, id);
            } else if (path.equals("/api/companies") && method.equals("GET")) {
                handleGetCompanies(exchange);
            } else if (path.equals("/api/companies") && method.equals("POST")) {
                handleAddCompany(exchange);
            } else if (path.startsWith("/api/companies/") && method.equals("DELETE")) {
                String id = path.substring("/api/companies/".length());
                handleDeleteCompany(exchange, id);
            } else if (path.equals("/api/eligible") && method.equals("GET")) {
                handleEligible(exchange, query);
            } else if (path.equals("/api/slots") && method.equals("GET")) {
                handleGetSlots(exchange);
            } else if (path.equals("/api/slots/clear") && method.equals("DELETE")) {
                handleClearSlots(exchange);
            } else if (path.equals("/api/stats") && method.equals("GET")) {
                handleStats(exchange);
            } else {
                sendResponse(exchange, 404, JsonUtil.error("Endpoint not found: " + path));
            }
        } catch (Exception e) {
            sendResponse(exchange, 500, JsonUtil.error("Server error: " + e.getMessage()));
        }
    }

    private void handleGetStudents(HttpExchange ex) throws IOException {
        sendResponse(ex, 200, JsonUtil.studentsToJson(studentManager.getAllStudents()));
    }

    private void handleAddStudent(HttpExchange ex) throws IOException {
        String body = readBody(ex);
        Map<String, String> fields = parseJson(body);
        try {
            Student s = new Student(
                fields.get("id"),
                fields.get("name"),
                fields.get("email"),
                fields.get("phone"),
                fields.getOrDefault("branch", "").toUpperCase(),
                Integer.parseInt(fields.getOrDefault("semester", "1")),
                Double.parseDouble(fields.getOrDefault("cgpa", "0")),
                Integer.parseInt(fields.getOrDefault("backlogs", "0"))
            );
            boolean added = studentManager.addStudent(s);
            if (added) {
                sendResponse(ex, 201, JsonUtil.ok("Student added successfully."));
            } else {
                sendResponse(ex, 409, JsonUtil.error("Student ID already exists or validation failed."));
            }
        } catch (Exception e) {
            sendResponse(ex, 400, JsonUtil.error("Invalid input: " + e.getMessage()));
        }
    }

    private void handleUpdateStudent(HttpExchange ex, String id) throws IOException {
        String body = readBody(ex);
        Map<String, String> f = parseJson(body);
        try {
            boolean updated = studentManager.updateStudent(
                id,
                f.get("name"),
                f.get("email"),
                f.get("phone"),
                f.getOrDefault("branch", "").toUpperCase(),
                Integer.parseInt(f.getOrDefault("semester", "1")),
                Double.parseDouble(f.getOrDefault("cgpa", "0")),
                Integer.parseInt(f.getOrDefault("backlogs", "0"))
            );
            if (updated) {
                sendResponse(ex, 200, JsonUtil.ok("Student updated."));
            } else {
                sendResponse(ex, 404, JsonUtil.error("Student not found."));
            }
        } catch (Exception e) {
            sendResponse(ex, 400, JsonUtil.error("Invalid input: " + e.getMessage()));
        }
    }

    private void handleDeleteStudent(HttpExchange ex, String id) throws IOException {
        boolean deleted = studentManager.deleteStudent(id);
        if (deleted) {
            sendResponse(ex, 200, JsonUtil.ok("Student deleted."));
        } else {
            sendResponse(ex, 404, JsonUtil.error("Student not found."));
        }
    }

    private void handleGetCompanies(HttpExchange ex) throws IOException {
        sendResponse(ex, 200, JsonUtil.companiesToJson(companyManager.getAllCompanies()));
    }

    private void handleAddCompany(HttpExchange ex) throws IOException {
        String body = readBody(ex);
        Map<String, String> f = parseJson(body);
        try {
            ArrayList<String> branches = new ArrayList<>();
            String branchStr = f.getOrDefault("branches", "");
            if (!branchStr.trim().isEmpty()) {
                for (String b : branchStr.split(",")) {
                    String trimmed = b.trim().toUpperCase();
                    if (!trimmed.isEmpty()) branches.add(trimmed);
                }
            }
            Company c = new Company(
                f.get("id"),
                f.get("name"),
                Double.parseDouble(f.getOrDefault("minCgpa", "0")),
                Integer.parseInt(f.getOrDefault("maxBacklogs", "0")),
                branches
            );
            boolean added = companyManager.addCompany(c);
            if (added) {
                sendResponse(ex, 201, JsonUtil.ok("Company added successfully."));
            } else {
                sendResponse(ex, 409, JsonUtil.error("Company ID already exists or validation failed."));
            }
        } catch (Exception e) {
            sendResponse(ex, 400, JsonUtil.error("Invalid input: " + e.getMessage()));
        }
    }

    private void handleDeleteCompany(HttpExchange ex, String id) throws IOException {
        boolean deleted = companyManager.deleteCompany(id);
        if (deleted) {
            sendResponse(ex, 200, JsonUtil.ok("Company deleted."));
        } else {
            sendResponse(ex, 404, JsonUtil.error("Company not found."));
        }
    }

    private void handleEligible(HttpExchange ex, String query) throws IOException {
        String companyId = getQueryParam(query, "companyId");
        if (companyId == null || companyId.isEmpty()) {
            sendResponse(ex, 400, JsonUtil.error("Missing companyId parameter."));
            return;
        }
        Company company = companyManager.findCompanyById(companyId);
        if (company == null) {
            sendResponse(ex, 404, JsonUtil.error("Company not found."));
            return;
        }
        ArrayList<Student> eligible = new ArrayList<>();
        for (Student s : studentManager.getAllStudents()) {
            if (EligibilityChecker.isEligible(s, company)) {
                eligible.add(s);
            }
        }
        sendResponse(ex, 200, JsonUtil.studentsToJson(eligible));
    }

    private void handleGetSlots(HttpExchange ex) throws IOException {
        sendResponse(ex, 200, JsonUtil.slotsToJson(scheduler.getScheduleList()));
    }

    private void handleClearSlots(HttpExchange ex) throws IOException {
        scheduler.clearAllSchedules();
        sendResponse(ex, 200, JsonUtil.ok("All interview slots cleared."));
    }

    private void handleStats(HttpExchange ex) throws IOException {
        int totalStudents = studentManager.getStudentCount();
        int totalCompanies = companyManager.getCompanyCount();
        int totalSlots = scheduler.getScheduleList().size();

        int totalEligible = 0;
        for (Company c : companyManager.getAllCompanies()) {
            for (Student s : studentManager.getAllStudents()) {
                if (EligibilityChecker.isEligible(s, c)) {
                    totalEligible++;
                    break;
                }
            }
        }

        String json = String.format(
            "{\"totalStudents\":%d,\"totalCompanies\":%d,\"totalSlots\":%d,\"eligibleStudents\":%d}",
            totalStudents, totalCompanies, totalSlots, totalEligible
        );
        sendResponse(ex, 200, json);
    }

    private void sendResponse(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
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
        if (json.endsWith("}")) json = json.substring(0, json.length() - 1);

        String[] pairs = json.split(",(?=(?:[^\"]*\"[^\"]*\")*[^\"]*$)");
        for (String pair : pairs) {
            int colon = pair.indexOf(':');
            if (colon == -1) continue;
            String key   = pair.substring(0, colon).trim().replaceAll("^\"|\"$", "");
            String value = pair.substring(colon + 1).trim().replaceAll("^\"|\"$", "");
            map.put(key, value);
        }
        return map;
    }

    private String getQueryParam(String query, String key) {
        if (query == null) return null;
        for (String part : query.split("&")) {
            String[] kv = part.split("=", 2);
            if (kv.length == 2 && kv[0].equalsIgnoreCase(key)) {
                return kv[1];
            }
        }
        return null;
    }
}
