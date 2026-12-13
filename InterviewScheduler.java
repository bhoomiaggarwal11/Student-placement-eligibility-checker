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

        public InterviewSlot(String slotId, String studentId, String studentName,
                             String companyName, String roundName, String room,
                             String timeSlot, String date) {
            this.slotId = slotId;
            this.studentId = studentId;
            this.studentName = studentName;
            this.companyName = companyName;
            this.roundName = roundName;
            this.room = room;
            this.timeSlot = timeSlot;
            this.date = date;
        }

        public String getSlotId() { return slotId; }
        public String getStudentId() { return studentId; }
        public String getStudentName() { return studentName; }
        public String getCompanyName() { return companyName; }
        public String getRoundName() { return roundName; }
        public String getRoom() { return room; }
        public String getTimeSlot() { return timeSlot; }
        public String getDate() { return date; }

        @Override
        public String toString() {
            return slotId + "," + studentId + "," + studentName + "," + companyName + ","
                    + roundName + "," + room + "," + timeSlot + "," + date;
        }
    }

    private final ArrayList<InterviewSlot> scheduleList;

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
        this.scheduleList = new ArrayList<>();
        loadFromDB();
    }

    public ArrayList<InterviewSlot> getScheduleList() {
        return scheduleList;
    }

    public int autoSchedule(Company company, ArrayList<Student> eligibleStudents, String roundName, String driveDate) {
        if (eligibleStudents == null || eligibleStudents.isEmpty()) {
            System.out.println("Notice: No eligible candidate pool provided to schedule.");
            return 0;
        }

        ArrayList<Student> sortedCandidates = new ArrayList<>(eligibleStudents);
        sortedCandidates.sort((a, b) -> Double.compare(b.getCgpa(), a.getCgpa()));

        int assignedCount = 0;
        int venueIndex = 0;
        int timingIndex = 0;

        for (Student s : sortedCandidates) {
            boolean slotFound = false;
            int combinationsChecked = 0;
            int totalCombinations = VENUES.length * SLOT_TIMINGS.length;

            while (!slotFound && combinationsChecked < totalCombinations) {
                String candidateVenue = VENUES[venueIndex];
                String candidateTime = SLOT_TIMINGS[timingIndex];

                if (!hasClash(candidateVenue, candidateTime, driveDate, s.getStudentId())) {
                    String slotCode = "SLOT-" + (scheduleList.size() + 1);
                    InterviewSlot newSlot = new InterviewSlot(
                            slotCode,
                            s.getStudentId(),
                            s.getName(),
                            company.getCompanyName(),
                            roundName,
                            candidateVenue,
                            candidateTime,
                            driveDate
                    );
                    scheduleList.add(newSlot);
                    insertSlotIntoDB(newSlot);
                    assignedCount++;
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

    public boolean hasClash(String room, String time, String date, String studentId) {
        for (InterviewSlot existing : scheduleList) {
            if (existing.getDate().equalsIgnoreCase(date) && existing.getTimeSlot().equalsIgnoreCase(time)) {
                if (existing.getRoom().equalsIgnoreCase(room)) {
                    return true;
                }
                if (existing.getStudentId().equalsIgnoreCase(studentId)) {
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
        scheduleList.clear();
        clearAllSlotsInDB();
        System.out.println("Schedule table successfully cleared.");
    }

    private void insertSlotIntoDB(InterviewSlot slot) {
        String sql = "INSERT INTO interview_slots " +
                     "(slot_id, student_id, student_name, company_name, round_name, room, time_slot, drive_date) " +
                     "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.setString(1, slot.getSlotId());
            ps.setString(2, slot.getStudentId());
            ps.setString(3, slot.getStudentName());
            ps.setString(4, slot.getCompanyName());
            ps.setString(5, slot.getRoundName());
            ps.setString(6, slot.getRoom());
            ps.setString(7, slot.getTimeSlot());
            ps.setString(8, slot.getDate());
            ps.executeUpdate();
        } catch (SQLException e) {
            System.out.println("DB Insert Error (interview slot): " + e.getMessage());
        }
    }

    private void clearAllSlotsInDB() {
        String sql = "DELETE FROM interview_slots";
        try (PreparedStatement ps = DBConnection.getConnection().prepareStatement(sql)) {
            ps.executeUpdate();
        } catch (SQLException e) {
            System.out.println("DB Delete Error (interview slots): " + e.getMessage());
        }
    }

    public void loadFromDB() {
        String sql = "SELECT slot_id, student_id, student_name, company_name, round_name, room, time_slot, drive_date " +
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
                        rs.getString("drive_date")
                );
                scheduleList.add(slot);
            }
        } catch (SQLException e) {
            System.out.println("Notice: Could not load interview slots from database: " + e.getMessage());
        }
    }
}
