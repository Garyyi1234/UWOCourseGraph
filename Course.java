import java.util.Objects;

/**
 * Represents a single UWO course offering parsed from courseLists/, along with
 * metadata and placeholders for prerequisite/antirequisite graph edges.
 */
public class Course
{
    public int courseCode;
    private String courseSuffix;
    private String[] subject;   //subject[0] is the "official" designation (i.e. COMPSCI), other ones are aliases

    private String courseTitle;
    private String courseDescription;
    private String extraInfo;
    private String antiReqText;
    private String preReqText;

    private Course[] antiReqs;
    private Course[] preReqs;

    /** Creates a Course without an explicit suffix or raw requisite strings. */
    public Course(int code, String[] subject, String title, String description, String info, Course[] antiReqs, Course[] preReqs)
    {
        this(code, "", subject, title, description, info, "", "", antiReqs, preReqs);
    }

    /** Creates a Course with full metadata including term suffix and raw requisite text. */
    public Course(
        int code,
        String suffix,
        String[] subject,
        String title,
        String description,
        String info,
        String antiReqText,
        String preReqText,
        Course[] antiReqs,
        Course[] preReqs
    )
    {
        this.courseCode = code;
        this.courseSuffix = nonNull(suffix);
        this.subject = subject != null ? subject : new String[0];
        this.courseTitle = nonNull(title);
        this.courseDescription = nonNull(description);
        this.extraInfo = nonNull(info);
        this.antiReqText = nonNull(antiReqText);
        this.preReqText = nonNull(preReqText);
        this.antiReqs = antiReqs;
        this.preReqs = preReqs;
    }

    private static String nonNull(String value)
    {
        return value == null ? "" : value.trim();
    }

    public int getCourseCode()
    {
        return courseCode;
    }

    public String getCourseSuffix()
    {
        return courseSuffix;
    }

    /** Returns the 4-digit zero-padded number plus optional suffix (e.g., "0109A", "1020A"). */
    public String getFormattedCode()
    {
        return String.format("%04d%s", courseCode, courseSuffix);
    }

    /** Returns the primary subject code and formatted course number (e.g., "COMPSCI 1020A"). */
    public String getFullCourseCode()
    {
        String primarySubject = (subject != null && subject.length > 0) ? subject[0] : "";
        return primarySubject.isEmpty() ? getFormattedCode() : primarySubject + " " + getFormattedCode();
    }

    public String[] getSubject()
    {
        return subject;
    }

    /** Returns true if query matches the official subject code or any subject alias (case-insensitive). */
    public boolean matchesSubject(String query)
    {
        if (query == null || subject == null) {
            return false;
        }
        String normalized = query.trim();
        for (String entry : subject) {
            if (entry != null && entry.equalsIgnoreCase(normalized)) {
                return true;
            }
        }
        return false;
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

    public String getAntiReqText() {
        return antiReqText;
    }

    public String getPreReqText() {
        return preReqText;
    }

    public Course[] getPreReqs() {
        return preReqs;
    }

    public Course[] getAntiReqs() {
        return antiReqs;
    }

    public void setCourseTitle(String courseTitle) {
        this.courseTitle = nonNull(courseTitle);
    }

    public void setCourseDescription(String courseDescription) {
        this.courseDescription = nonNull(courseDescription);
    }

    public void setExtraInfo(String extraInfo) {
        this.extraInfo = nonNull(extraInfo);
    }

    public void setAntiReqText(String antiReqText) {
        this.antiReqText = nonNull(antiReqText);
    }

    public void setPreReqText(String preReqText) {
        this.preReqText = nonNull(preReqText);
    }

    public void setPreReqs(Course[] preReqs) {
        this.preReqs = preReqs;
    }

    public void setAntiReqs(Course[] antiReqs) {
        this.antiReqs = antiReqs;
    }

    @Override
    public String toString()
    {
        return courseTitle.isEmpty() ? getFullCourseCode() : getFullCourseCode() + " - " + courseTitle;
    }

    /** Formats a multi-line detailed representation of this course without HTML tags. */
    public String toDetailedString()
    {
        StringBuilder sb = new StringBuilder();
        sb.append("------------------------------------------------------------\n");
        sb.append(toString()).append('\n');
        sb.append("Subject:        ").append(formatSubjects()).append('\n');
        sb.append("Description:    ").append(valueOrNone(courseDescription)).append('\n');
        sb.append("Extra Info:     ").append(valueOrNone(extraInfo)).append('\n');
        sb.append("Antirequisites: ").append(valueOrNone(antiReqText)).append('\n');
        sb.append("Requisites:     ").append(valueOrNone(preReqText)).append('\n');
        sb.append("------------------------------------------------------------");
        return sb.toString();
    }

    private String formatSubjects()
    {
        if (subject == null || subject.length == 0) {
            return "None";
        }
        if (subject.length == 1) {
            return subject[0];
        }
        StringBuilder aliases = new StringBuilder();
        for (int i = 1; i < subject.length; i++) {
            if (i > 1) {
                aliases.append(", ");
            }
            aliases.append(subject[i]);
        }
        return subject[0] + " (" + aliases + ")";
    }

    private static String valueOrNone(String value)
    {
        return (value == null || value.isEmpty()) ? "None" : value;
    }

    @Override
    public boolean equals(Object obj)
    {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof Course other)) {
            return false;
        }
        String thisPrimary = (subject != null && subject.length > 0) ? subject[0] : null;
        String otherPrimary = (other.subject != null && other.subject.length > 0) ? other.subject[0] : null;
        return courseCode == other.courseCode
            && Objects.equals(courseSuffix, other.courseSuffix)
            && Objects.equals(thisPrimary, otherPrimary);
    }

    @Override
    public int hashCode()
    {
        String primary = (subject != null && subject.length > 0) ? subject[0] : null;
        return Objects.hash(primary, courseCode, courseSuffix);
    }
}