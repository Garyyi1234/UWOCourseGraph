public class Course
{
    public int courseCode;
    private String[] subject;   //subject[0] is the "official" designation (i.e. COMPSCI), other ones are aliases

    private String courseTitle;
    private String courseDescription;
    private String extraInfo;

    private Course[] antiReqs;
    private Course[] preReqs;
    

    public Course(int code, String[] subject, String title, String description, String info, Course[] antiReqs, Course[] preReqs)
    {
        this.subject = subject;
        this.preReqs = preReqs;
        courseCode = code;
    }

    public String[] getSubject()
    {
        return subject;
    }

    public String getCourseTitle() {
        return courseTitle;
    }
    
    public String getCourseDescription() {
        return courseDescription;
    }
    
    public String getExtraInfo() {
        return extraInfo;
    }
    
    public Course[] getPreReqs() {
        return preReqs;
    }
    
    public Course[] getAntiReqs() {
        return antiReqs;
    }

    public void setCourseTitle(String courseTitle) {
        this.courseTitle = courseTitle;
    }
    
    public void setCourseDescription(String courseDescription) {
        this.courseDescription = courseDescription;
    }
    
    public void setExtraInfo(String extraInfo) {
        this.extraInfo = extraInfo;
    }
    
    public void setPreReqs(Course[] preReqs) {
        this.preReqs = preReqs;
    }
    
    public void setAntiReqs(Course[] antiReqs) {
        this.antiReqs = antiReqs;
    }

    public boolean equals(Course o)
    {
        return courseCode == o.courseCode && subject[0].equals(o.subject[0]);
    }
}