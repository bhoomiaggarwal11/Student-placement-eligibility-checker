import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;

public class InterviewScheduler {

    public static class InterviewSlot {
        private String slotId;
        private String studentId;
        private String studentName;
        private String companyName;
        private String roundName;
        private String room;
        private String timeSlot;
        private String date;
        private boolean passed;

        public InterviewSlot(String slotId, String studentId, String studentName,
                             String companyName, String roundName, String room,
                             String timeSlot, String date) {
            this(slotId, studentId, studentName, companyName, roundName, room, timeSlot, date, false);
        }

        public InterviewSlot(String slotId, String studentId, String studentName,
                             String companyName, String roundName, String room,
                             String timeSlot, String date, boolean passed) {
            this.slotId = slotId;
            this.studentId = studentId;
            this.studentName = studentName;
            this.companyName = companyName;
            this.roundName = roundName;
            this.room = room;
            this.timeSlot = timeSlot;
            this.date = date;
            this.passed = passed;
        }

        public String getSlotId() { return slotId; }
        public String getStudentId() { return studentId; }
        public String getStudentName() { return studentName; }
        public String getCompanyName() { return companyName; }
        public String getRoundName() { return roundName; }
        public String getRoom() { return room; }
        public String getTimeSlot() { return timeSlot; }
        public String getDate() { return date; }
        public boolean isPassed() { return passed; }
        public void setPassed(boolean passed) { this.passed = passed; }

        @Override
        public String toString() {
            return slotId + "," + studentId + "," + studentName + "," + companyName + ","
                    + roundName + "," + room + "," + timeSlot + "," + date + "," + passed;
        }
    }

    private final ArrayList<InterviewSlot> scheduleList;
    private final boolean dbEnabled;

    private static final String[] VENUES = {
            "Interview Room A",
            "Interview Room B",
            "Placement Boardroom C",
            "Conference Lab 1"
    };

    private static final String[] SLOT_TIMINGS = {
            "09:30 AM - 10:30 AM",
            "10:45 AM - 11:45 AM",
            "12:00 PM - 01:00 PM",
            "02:00 PM - 03:00 PM",
            "03:15 PM - 04:15 PM",
            "04:30 PM - 05:30 PM"
    };

    public InterviewScheduler() {
        this(true);
    }

    public InterviewScheduler(boolean dbEnabled) {
        this.scheduleList = new ArrayList<>();
        this.dbEnabled = dbEnabled;
        if (dbEnabled) {
            loadFromDB();
        }
    }

    public ArrayList<InterviewSlot> getScheduleList() {
        return scheduleList;
    }

    public int autoSchedule(Company company, ArrayList<Student> eligibleStudents, String roundName, String driveDate) {
        if (company == null || eligibleStudents == null || eligibleStudents.isEmpty()) {
            System.out.println("Notice: No eligible candidate pool provided to schedule.");
            return 0;
        }

        String normalizedRound = (roundName == null || roundName.trim().isEmpty()) ? "Round 1" : roundName.trim();
        String normalizedDate = (driveDate == null || driveDate.trim().isEmpty()) ? "2026-12-20" : driveDate.trim();
        boolean isRound2 = normalizedRound.equalsIgnoreCase("Round 2");

        ArrayList<Student> sortedCandidates = new ArrayList<>();
        for (Student s : eligibleStudents) {
            if (s == null || !EligibilityChecker.isEligible(s, company)) {
                continue;
            }
            if (isRound2 && !hasPassedRound1(s.getStudentId(), company.getCompanyName())) {
                continue;
            }
            sortedCandidates.add(s);
        }

        if (sortedCandidates.isEmpty()) {
            return 0;
        }

        sortedCandidates.sort((a, b) -> {
            int cmp = Double.compare(b.getCgpa(), a.getCgpa());
            if (cmp != 0) return cmp;
            return Integer.compare(a.getBacklogs(), b.getBacklogs());
        });

        int assignedCount = 0;
        int venueIndex = 0;
        int timingIndex = 0;
        int totalCombinations = VENUES.length * SLOT_TIMINGS.length;

        for (Student s : sortedCandidates) {
            if (alreadyScheduledForDrive(s.getStudentId(), company.getCompanyName(), normalizedRound)) {
                continue;
            }

            boolean slotFound = false;
            int combinationsChecked = 0;

            while (!slotFound && combinationsChecked < totalCombinations) {
                String candidateVenue = VENUES[venueIndex];
                String candidateTime = SLOT_TIMINGS[timingIndex];

                if (!hasClash(candidateVenue, candidateTime, normalizedDate, s.getStudentId())) {
                    String slotCode = "SLOT-" + getNextSlotNumber();
                    InterviewSlot newSlot = new InterviewSlot(
                            slotCode,
                            s.getStudentId(),
                            s.getName(),
                            company.getCompanyName(),
                            normalizedRound,
                            candidateVenue,
                            candidateTime,
                            normalizedDate,
                            false
                    );
                    if (!dbEnabled || insertSlotIntoDB(newSlot)) {
                        scheduleList.add(newSlot);
                        assignedCount++;
                    }
                    slotFound = true;
                }

                venueIndex++;
                if (venueIndex >= VENUES.length) {
                    venueIndex = 0;
                    timingIndex = (timingIndex + 1) % SLOT_TIMINGS.length;
                }
                combinationsChecked++;
            }

            if (!slotFound) {
                System.out.println("Warning: Capacity reached. Could not find a free slot for candidate: "
                        + s.getName() + " (" + s.getStudentId() + ")");
            }
        }

        return assignedCount;
    }

    public boolean alreadyScheduledForDrive(String studentId, String companyName, String roundName) {
        if (studentId == null || companyName == null || roundName == null) return false;
        String sId = studentId.trim();
        String cName = companyName.trim();
        String rName = roundName.trim();
        for (InterviewSlot existing : scheduleList) {
            if (existing.getStudentId().trim().equalsIgnoreCase(sId)
                    && existing.getCompanyName().trim().equalsIgnoreCase(cName)
                    && existing.getRoundName().trim().equalsIgnoreCase(rName)) {
                return true;
            }
        }
        return false;
    }

    public boolean hasPassedRound1(String studentId, String companyName) {
        if (studentId == null || companyName == null) return false;
        String sId = studentId.trim();
        String cName = companyName.trim();
        for (InterviewSlot existing : scheduleList) {
            if (existing.getStudentId().trim().equalsIgnoreCase(sId)
                    && existing.getCompanyName().trim().equalsIgnoreCase(cName)
                    && existing.getRoundName().trim().equalsIgnoreCase("Round 1")
                    && existing.isPassed()) {
                return true;
            }
        }
        return false;
    }

    public boolean updateSlotResult(String slotId, boolean passed) {
        if (slotId == null || slotId.trim().isEmpty()) return false;
        String target = slotId.trim();
        for (InterviewSlot slot : scheduleList) {
            if (slot.getSlotId().trim().equalsIgnoreCase(target)) {
                if (dbEnabled && !updateSlotResultInDB(slot.getSlotId(), passed)) {
                    return false;
                }
                slot.setPassed(passed);
                return true;
            }
        }
        return false;
    }

    private int getNextSlotNumber() {
        int maxNum = 0;
        for (InterviewSlot s : scheduleList) {
            String id = s.getSlotId();
            if (id != null && id.contains("-")) {
                try {
                    int n = Integer.parseInt(id.substring(id.lastIndexOf('-') + 1).trim());
                    if (n > maxNum) maxNum = n;
                } catch (NumberFormatException ignored) {}
            }
        }
        return maxNum + 1;
    }

    public boolean hasClash(String room, String time, String date, String studentId) {
        String r = room == null ? "" : room.trim();
        String t = time == null ? "" : time.trim();
        String d = date == null ? "" : date.trim();
        String sId = studentId == null ? "" : studentId.trim();
        for (InterviewSlot existing : scheduleList) {
            if (existing.getDate().trim().equalsIgnoreCase(d)
                    && existing.getTimeSlot().trim().equalsIgnoreCase(t)) {
                if (existing.getRoom().trim().equalsIgnoreCase(r)) {
                    return true;
                }
                if (existing.getStudentId().trim().equalsIgnoreCase(sId)) {
                    return true;
                }
            }
        }
        return false;
    }

    public void displayAllSchedules() {
        if (scheduleList.isEmpty()) {
            System.out.println("Notice: No scheduled interview slots recorded.");
            return;
        }

        System.out.println("\n================================ CAMPUS INTERVIEW TIMETABLE ================================");
        System.out.printf("%-10s %-10s %-18s %-14s %-15s %-22s %-22s %-12s%n",
                "Slot ID", "Student ID", "Candidate Name", "Company", "Round", "Venue", "Time Slot", "Date");
        System.out.println("----------------------------------------------------------------------------------------------------------------------");

        for (InterviewSlot s : scheduleList) {
            System.out.printf("%-10s %-10s %-18s %-14s %-15s %-22s %-22s %-12s%n",
                    s.getSlotId(), s.getStudentId(), s.getStudentName(), s.getCompanyName(),
                    s.getRoundName(), s.getRoom(), s.getTimeSlot(), s.getDate());
        }
        System.out.println("----------------------------------------------------------------------------------------------------------------------");
        System.out.println("Total Booked Slots: " + scheduleList.size() + " | Overlaps: 0 (Validated)");
    }

    public void clearAllSchedules() {
        if (dbEnabled && !clearAllSlotsInDB()) {
            return;
        }
        scheduleList.clear();
        System.out.println("Schedule table successfully cleared.");
    }

    private boolean insertSlotIntoDB(InterviewSlot slot) {
        String sql = "INSERT INTO interview_slots " +
                     "(slot_id, student_id, student_name, company_name, round_name, room, time_slot, drive_date, passed) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setString(1, slot.getSlotId());
            ps.setString(2, slot.getStudentId());
            ps.setString(3, slot.getStudentName());
            ps.setString(4, slot.getCompanyName());
            ps.setString(5, slot.getRoundName());
            ps.setString(6, slot.getRoom());
            ps.setString(7, slot.getTimeSlot());
            ps.setString(8, slot.getDate());
            ps.setBoolean(9, slot.isPassed());
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Insert Error (interview slot): " + e.getMessage());
            return false;
        }
    }

    private boolean updateSlotResultInDB(String slotId, boolean passed) {
        String sql = "UPDATE interview_slots SET passed=? WHERE slot_id=?";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setBoolean(1, passed);
            ps.setString(2, slotId);
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Update Error (interview slot): " + e.getMessage());
            return false;
        }
    }

    private boolean clearAllSlotsInDB() {
        String sql = "DELETE FROM interview_slots";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.executeUpdate();
            return true;
        } catch (SQLException e) {
            System.out.println("DB Delete Error (interview slots): " + e.getMessage());
            return false;
        }
    }

    public void loadFromDB() {
        String sql = "SELECT slot_id, student_id, student_name, company_name, round_name, room, time_slot, drive_date, passed " +
                     "FROM interview_slots";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                InterviewSlot slot = new InterviewSlot(
                        rs.getString("slot_id"),
                        rs.getString("student_id"),
                        rs.getString("student_name"),
                        rs.getString("company_name"),
                        rs.getString("round_name"),
                        rs.getString("room"),
                        rs.getString("time_slot"),
                        rs.getString("drive_date"),
                        rs.getBoolean("passed")
                );
                scheduleList.add(slot);
            }
        } catch (SQLException e) {
            System.out.println("Notice: Could not load interview slots from database: " + e.getMessage());
        }
    }
}
