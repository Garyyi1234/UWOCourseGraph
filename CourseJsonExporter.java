import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Serializes parsed Course objects and subject metadata into a single webpage-servable JSON file.
 */
public final class CourseJsonExporter
{
    private CourseJsonExporter()
    {
    }

    /**
     * Exports all courses and active subject metadata to a UTF-8 JSON file.
     * Throws IllegalStateException if duplicate full course IDs are encountered.
     */
    public static void export(
        List<Course> courses,
        Map<String, String> subjectNames,
        Path outputPath
    ) throws IOException
    {
        if (outputPath.getParent() != null) {
            Files.createDirectories(outputPath.getParent());
        }

        Map<String, Integer> subjectCounts = countSubjects(courses);
        Set<String> seenIds = new HashSet<>();

        try (BufferedWriter writer = Files.newBufferedWriter(outputPath, StandardCharsets.UTF_8)) {
            writer.write("{\n");
            writeMetadata(writer, courses.size(), subjectCounts.size());
            writer.write(",\n");
            writeSubjects(writer, subjectCounts, subjectNames);
            writer.write(",\n");
            writeCourses(writer, courses, seenIds);
            writer.write("\n}\n");
        }
    }

    private static Map<String, Integer> countSubjects(List<Course> courses)
    {
        Map<String, Integer> counts = new TreeMap<>();
        for (Course course : courses) {
            String[] subjects = course.getSubject();
            if (subjects.length > 0) {
                counts.merge(subjects[0], 1, Integer::sum);
            }
        }
        return counts;
    }

    private static void writeMetadata(BufferedWriter writer, int totalCourses, int activeSubjects) throws IOException
    {
        writer.write("  \"metadata\": {\n");
        writer.write("    \"totalCourses\": " + totalCourses + ",\n");
        writer.write("    \"activeSubjects\": " + activeSubjects + "\n");
        writer.write("  }");
    }

    private static void writeSubjects(
        BufferedWriter writer,
        Map<String, Integer> subjectCounts,
        Map<String, String> subjectNames
    ) throws IOException
    {
        writer.write("  \"subjects\": {\n");
        int idx = 0;
        int size = subjectCounts.size();
        for (Map.Entry<String, Integer> entry : subjectCounts.entrySet()) {
            String code = entry.getKey();
            String fullName = subjectNames != null ? subjectNames.getOrDefault(code, code) : code;
            writer.write("    " + jsonString(code) + ": { ");
            writer.write("\"name\": " + jsonString(fullName) + ", ");
            writer.write("\"courseCount\": " + entry.getValue());
            writer.write(" }");
            if (++idx < size) {
                writer.write(",");
            }
            writer.write("\n");
        }
        writer.write("  }");
    }

    private static void writeCourses(
        BufferedWriter writer,
        List<Course> courses,
        Set<String> seenIds
    ) throws IOException
    {
        writer.write("  \"courses\": {\n");
        for (int i = 0; i < courses.size(); i++) {
            Course course = courses.get(i);
            String id = course.getFullCourseCode();
            if (!seenIds.add(id)) {
                throw new IllegalStateException("Duplicate course ID cannot be keyed uniquely in JSON: " + id);
            }

            String[] subjects = course.getSubject();
            String primarySubject = subjects.length > 0 ? subjects[0] : "";

            writer.write("    " + jsonString(id) + ": {\n");
            writer.write("      \"id\": " + jsonString(id) + ",\n");
            writer.write("      \"subject\": " + jsonString(primarySubject) + ",\n");
            writer.write("      \"subjectAliases\": " + jsonSubjectAliases(subjects) + ",\n");
            writer.write("      \"code\": " + course.getCourseCode() + ",\n");
            writer.write("      \"formattedCode\": " + jsonString(course.getFormattedCode()) + ",\n");
            writer.write("      \"suffix\": " + jsonString(course.getCourseSuffix()) + ",\n");
            writer.write("      \"title\": " + jsonString(course.getCourseTitle()) + ",\n");
            writer.write("      \"description\": " + jsonString(course.getCourseDescription()) + ",\n");
            writer.write("      \"extraInfo\": " + jsonString(course.getExtraInfo()) + ",\n");
            writer.write("      \"antiReqText\": " + jsonString(course.getAntiReqText()) + ",\n");
            writer.write("      \"preReqText\": " + jsonString(course.getPreReqText()) + ",\n");
            writer.write("      \"antiReqIds\": " + jsonCourseIdArray(course.getAntiReqs()) + ",\n");
            writer.write("      \"preReqIds\": " + jsonCourseIdArray(course.getPreReqs()) + "\n");
            writer.write("    }");
            if (i + 1 < courses.size()) {
                writer.write(",");
            }
            writer.write("\n");
        }
        writer.write("  }");
    }

    private static String jsonSubjectAliases(String[] subjects)
    {
        if (subjects == null || subjects.length <= 1) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 1; i < subjects.length; i++) {
            if (i > 1) {
                sb.append(", ");
            }
            sb.append(jsonString(subjects[i]));
        }
        sb.append("]");
        return sb.toString();
    }

    private static String jsonCourseIdArray(Course[] related)
    {
        if (related == null || related.length == 0) {
            return "[]";
        }
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < related.length; i++) {
            if (i > 0) {
                sb.append(", ");
            }
            sb.append(jsonString(related[i].getFullCourseCode()));
        }
        sb.append("]");
        return sb.toString();
    }

    /** Formats a Java String as a valid RFC 8259 JSON string literal. */
    static String jsonString(String value)
    {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char ch = value.charAt(i);
            switch (ch) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (ch < 0x20) {
                        sb.append(String.format("\\u%04x", (int) ch));
                    } else {
                        sb.append(ch);
                    }
                }
            }
        }
        sb.append('"');
        return sb.toString();
    }
}
