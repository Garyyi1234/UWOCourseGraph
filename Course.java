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

    public Course[] getPrereqs()
    {
        return preReqs;
    }

    public boolean equals(Course o)
    {
        return courseCode == o.courseCode && subject[0].equals(o.subject[0]);
    }
}