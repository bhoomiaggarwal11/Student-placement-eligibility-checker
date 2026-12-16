import java.util.ArrayList;

public class JsonUtil {

    public static String studentToJson(Student s) {
        return String.format(
            "{\"id\":\"%s\",\"name\":\"%s\",\"email\":\"%s\",\"phone\":\"%s\"," +
            "\"branch\":\"%s\",\"semester\":%d,\"cgpa\":%.2f,\"backlogs\":%d," +
            "\"aptitudeScore\":%d,\"technicalScore\":%d}",
            escape(s.getStudentId()), escape(s.getName()), escape(s.getEmail()),
            escape(s.getPhone()), escape(s.getBranch()),
            s.getSemester(), s.getCgpa(), s.getBacklogs(),
            s.getAptitudeScore(), s.getTechnicalScore()
        );
    }
//hello world
    public static String studentsToJson(ArrayList<Student> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append(studentToJson(list.get(i)));
            if (i < list.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String companyToJson(Company c) {
        StringBuilder branches = new StringBuilder("[");
        ArrayList<String> b = c.getEligibleBranches();
        for (int i = 0; i < b.size(); i++) {
            branches.append("\"").append(escape(b.get(i))).append("\"");
            if (i < b.size() - 1) branches.append(",");
        }
        branches.append("]");

        return String.format(
            "{\"id\":\"%s\",\"name\":\"%s\",\"minCgpa\":%.2f,\"maxBacklogs\":%d,\"branches\":%s}",
            escape(c.getCompanyId()), escape(c.getCompanyName()),
            c.getMinimumCgpa(), c.getMaximumBacklogs(), branches.toString()
        );
    }

    public static String companiesToJson(ArrayList<Company> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append(companyToJson(list.get(i)));
            if (i < list.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String slotToJson(InterviewScheduler.InterviewSlot slot) {
        return String.format(
            "{\"slotId\":\"%s\",\"studentId\":\"%s\",\"studentName\":\"%s\"," +
            "\"companyName\":\"%s\",\"roundName\":\"%s\",\"room\":\"%s\"," +
            "\"timeSlot\":\"%s\",\"date\":\"%s\",\"passed\":%b}",
            escape(slot.getSlotId()), escape(slot.getStudentId()),
            escape(slot.getStudentName()), escape(slot.getCompanyName()),
            escape(slot.getRoundName()), escape(slot.getRoom()),
            escape(slot.getTimeSlot()), escape(slot.getDate()),
            slot.isPassed()
        );
    }

    public static String slotsToJson(ArrayList<InterviewScheduler.InterviewSlot> list) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < list.size(); i++) {
            sb.append(slotToJson(list.get(i)));
            if (i < list.size() - 1) sb.append(",");
        }
        sb.append("]");
        return sb.toString();
    }

    public static String ok(String message) {
        return "{\"status\":\"ok\",\"message\":\"" + escape(message) + "\"}";
    }

    public static String error(String message) {
        return "{\"status\":\"error\",\"message\":\"" + escape(message) + "\"}";
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}
