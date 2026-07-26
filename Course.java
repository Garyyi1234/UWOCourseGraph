public class Course
{
    public int courseCode;
    private String[] subject;
    private Course[] preReqs;
    //subject[0] is the "official" designation (i.e. COMPSCI), other ones are aliases

    public Course(String[] subject, Course[] preReqs, int code)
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
        return courseCode == o.courseCode;
    }
}