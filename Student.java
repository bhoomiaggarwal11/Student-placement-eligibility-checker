public class Student {

    private String studentId;
    private String name;
    private String email;
    private String phone;
    private String branch;
    private int semester;
    private double cgpa;
    private int backlogs;
    private int aptitudeScore;
    private int technicalScore;

    public Student(String studentId, String name, String email, String phone,
                   String branch, int semester, double cgpa, int backlogs,
                   int aptitudeScore, int technicalScore) {
        this.studentId      = studentId;
        this.name           = name;
        this.email          = email;
        this.phone          = phone;
        this.branch         = branch;
        this.semester       = semester;
        this.cgpa           = cgpa;
        this.backlogs       = backlogs;
        this.aptitudeScore  = aptitudeScore;
        this.technicalScore = technicalScore;
    }

    public void display() {
        System.out.println("--------------------------------------------------");
        System.out.println("Student ID       : " + studentId);
        System.out.println("Name             : " + name);
        System.out.println("Email            : " + email);
        System.out.println("Phone            : " + phone);
        System.out.println("Branch           : " + branch);
        System.out.println("Semester         : " + semester);
        System.out.println("CGPA             : " + cgpa);
        System.out.println("Backlogs         : " + backlogs);
        System.out.println("Aptitude Score   : " + aptitudeScore);
        System.out.println("Technical Score  : " + technicalScore);
        System.out.println("--------------------------------------------------");
    }

    public String getStudentId()           { return studentId; }
    public void setStudentId(String v)     { this.studentId = v; }

    public String getName()                { return name; }
    public void setName(String v)          { this.name = v; }

    public String getEmail()               { return email; }
    public void setEmail(String v)         { this.email = v; }

    public String getPhone()               { return phone; }
    public void setPhone(String v)         { this.phone = v; }

    public String getBranch()              { return branch; }
    public void setBranch(String v)        { this.branch = v; }

    public int getSemester()               { return semester; }
    public void setSemester(int v)         { this.semester = v; }

    public double getCgpa()                { return cgpa; }
    public void setCgpa(double v)          { this.cgpa = v; }

    public int getBacklogs()               { return backlogs; }
    public void setBacklogs(int v)         { this.backlogs = v; }

    public int getAptitudeScore()          { return aptitudeScore; }
    public void setAptitudeScore(int v)    { this.aptitudeScore = v; }

    public int getTechnicalScore()         { return technicalScore; }
    public void setTechnicalScore(int v)   { this.technicalScore = v; }

    @Override
    public String toString() {
        return studentId + "," + name + "," + email + "," + phone + ","
                + branch + "," + semester + "," + cgpa + "," + backlogs + ","
                + aptitudeScore + "," + technicalScore;
    }
}
