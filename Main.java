import java.util.ArrayList;

public class Main {

    static StudentManager studentManager;
    static CompanyManager companyManager;
    static InterviewScheduler scheduler;

    public static void main(String[] args) {
        DBInitializer.initialize();
        studentManager = new StudentManager();
        companyManager = new CompanyManager();
        scheduler      = new InterviewScheduler();
        System.out.println("Loaded " + studentManager.getStudentCount() + " students and "
                + companyManager.getCompanyCount() + " companies.");

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            DBConnection.close();
            System.out.println("Database connection closed.");
        }));

        AppServer.start(studentManager, companyManager, scheduler);
    }

}
