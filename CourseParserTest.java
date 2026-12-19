import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Automated verification tests for Course, BuildCourses parsing, queries, and CLI flow.
 * Run with: java -ea CourseParserTest
 */
public class CourseParserTest
{
    public static void main(String[] args) throws IOException
    {
        Map<String, String> subjectNames = BuildCourses.loadSubjectNames(Paths.get("allCourseIDs_Raw.txt"));
        assert subjectNames.size() == 144 : "Expected 144 subject entries, got " + subjectNames.size();
        assert "Computer Science".equals(subjectNames.get("COMPSCI"));
        assert "Human Rights Studies".equals(subjectNames.get("HUMANRS"));

        ArrayList<Course> courses = BuildCourses.loadAllCourses(Paths.get("courseLists"), subjectNames);
        assert courses.size() == 3199 : "Expected 3199 courses, got " + courses.size();

        verifyNoRemainingHtmlTags(courses);
        verifyActiveSubjectCount(courses);
        verifyEdgeCases(courses);
        verifyQueriesAndRandom(courses);
        verifyJsonExport(courses, subjectNames);
        verifyCliSmokeRun();

        System.out.println("All CourseParserTest checks passed (" + courses.size() + " courses verified).");
    }

    private static void verifyNoRemainingHtmlTags(List<Course> courses)
    {
        for (Course course : courses) {
            String[] fields = {
                course.getFullCourseCode(),
                course.getCourseTitle(),
                course.getCourseDescription(),
                course.getExtraInfo(),
                course.getAntiReqText(),
                course.getPreReqText(),
                course.toDetailedString()
            };
            for (String field : fields) {
                assert !field.contains("<") && !field.contains(">")
                    : "Unstripped HTML tag character in " + course.getFullCourseCode() + ": " + field;
            }
        }
    }

    private static void verifyActiveSubjectCount(List<Course> courses)
    {
        Set<String> subjects = new HashSet<>();
        for (Course course : courses) {
            assert course.getSubject().length >= 1;
            subjects.add(course.getSubject()[0]);
        }
        assert subjects.size() == 141 : "Expected 141 active subjects, got " + subjects.size();
    }

    private static void verifyEdgeCases(List<Course> courses)
    {
        Course ca3050f = requireSingle(BuildCourses.findCourse(courses, "CA", 3050), "CA 3050F");
        assert "SPECIAL TOPICS IN CAP".equals(ca3050f.getCourseTitle());
        assert ca3050f.getCourseDescription().isEmpty()
            : "Expected empty description for CA 3050F, got: " + ca3050f.getCourseDescription();
        assert "3 lecture hours.".equals(ca3050f.getExtraInfo())
            : "Unexpected extra info for CA 3050F: " + ca3050f.getExtraInfo();

        Course biochem3392g = requireSingle(BuildCourses.findCourse(courses, "BIOCHEM", 3392), "BIOCHEM 3392G");
        assert "3 lecture hours.".equals(biochem3392g.getExtraInfo());
        assert biochem3392g.getPreReqText().contains("Biochemistry 2280A");

        Course math0109a = requireSingle(BuildCourses.findCourse(courses, "MATH", 109), "MATH 0109A");
        assert "0109A".equals(math0109a.getFormattedCode());
        assert "MATH 0109A".equals(math0109a.getFullCourseCode());

        Course econ2163a = requireSingle(BuildCourses.findCourse(courses, "ECONOMIC", 2163), "ECONOMIC 2163A");
        assert econ2163a.getAntiReqText().contains("Economics 2167A/B")
            : "Synthetic None should not hide real antirequisites: " + econ2163a.getAntiReqText();

        Course english2299f = requireSingle(BuildCourses.findCourse(courses, "ENGLISH", 2299), "ENGLISH 2299F");
        assert !english2299f.getCourseDescription().startsWith("Course Description:")
            : "Duplicate Course Description prefix not stripped: " + english2299f.getCourseDescription();

        Course healtsci3255g = requireSingle(BuildCourses.findCourse(courses, "HEALTSCI", 3255), "HEALTSCI 3255G");
        assert countOccurrences(healtsci3255g.getExtraInfo(), "PRIORITY TO STUDENTS") == 1
            : "Duplicate priority line in HEALTSCI 3255G: " + healtsci3255g.getExtraInfo();
        assert countOccurrences(healtsci3255g.getPreReqText(), "Faculty of Health Sciences") == 1
            : "Duplicate requisite line in HEALTSCI 3255G: " + healtsci3255g.getPreReqText();

        Course humanrsCourse = BuildCourses.findCoursesBySubject(courses, "Human Rights Studies").get(0);
        assert "HUMANRS".equals(humanrsCourse.getSubject()[0]);
    }

    private static void verifyQueriesAndRandom(List<Course> courses)
    {
        List<Course> csByCode = BuildCourses.findCoursesBySubject(courses, "compsci");
        List<Course> csByName = BuildCourses.findCoursesBySubject(courses, "Computer Science");
        assert !csByCode.isEmpty() && csByCode.size() == csByName.size()
            : "Expected identical counts for COMPSCI and Computer Science";

        List<Course> code1026 = BuildCourses.findCoursesByNumber(courses, 1026);
        assert code1026.size() >= 2 : "Expected multiple 1026 courses, got " + code1026.size();

        List<Course> code1020 = BuildCourses.findCoursesByNumber(courses, 1020);
        assert code1020.size() > 2 : "Expected cross-subject matches for 1020, got " + code1020.size();

        assert BuildCourses.findCoursesBySubject(courses, "NONEXISTENT").isEmpty();
        assert BuildCourses.findCoursesByNumber(courses, 9999).isEmpty();

        Course randomCourse = BuildCourses.getRandomCourse(courses, new Random(42));
        assert randomCourse != null && courses.contains(randomCourse);
    }

    private static void verifyJsonExport(List<Course> courses, Map<String, String> subjectNames) throws IOException
    {
        assert "\"a\\\"b\\\\c\\n\\t\\u0001\"".equals(CourseJsonExporter.jsonString("a\"b\\c\n\t\u0001"))
            : "JSON escaping failed";

        Path tempJson = Files.createTempFile("uwo-courses-test-", ".json");
        try {
            CourseJsonExporter.export(courses, subjectNames, tempJson);
            String json = Files.readString(tempJson, StandardCharsets.UTF_8);
            assert json.contains("\"totalCourses\": 3199");
            assert json.contains("\"activeSubjects\": 141");
            assert json.contains("\"COMPSCI 1020A\":");
            assert json.contains("\"MATH 0109A\":");
            assert json.contains("\"ICC 2200F\":");
        } finally {
            Files.deleteIfExists(tempJson);
        }
    }

    private static void verifyCliSmokeRun() throws IOException
    {
        String simulatedInput = String.join(
            System.lineSeparator(),
            "1",
            "2",
            "CA",
            "3",
            "1026",
            "4",
            "0"
        ) + System.lineSeparator();

        InputStream originalIn = System.in;
        PrintStream originalOut = System.out;
        ByteArrayOutputStream captured = new ByteArrayOutputStream();

        try {
            System.setIn(new ByteArrayInputStream(simulatedInput.getBytes(StandardCharsets.UTF_8)));
            System.setOut(new PrintStream(captured, true, StandardCharsets.UTF_8));
            BuildCourses.main(new String[0]);
        } finally {
            System.setIn(originalIn);
            System.setOut(originalOut);
        }

        String output = captured.toString(StandardCharsets.UTF_8);
        assert output.contains("Loaded 3199 courses across 141 subjects.");
        assert output.contains("Available subjects (141):");
        assert output.contains("Found 10 course(s) for 'CA':");
        assert output.contains("CA 1020A - INTRODUCTION TO CREATIVE ARTS");
        assert output.contains("Description:    Students will be introduced to critical ways");
        assert output.contains("COMPSCI 1026A - COMP SCI FUNDAMENTALS I");
        assert output.contains("COMPSCI 1026B - COMP SCI FUNDAMENTALS I");
        assert output.contains("Random course (from 3199 total courses):");
        assert output.contains("Goodbye!");
    }

    private static Course requireSingle(List<Course> matches, String label)
    {
        assert matches.size() == 1 : "Expected 1 match for " + label + ", found " + matches.size();
        return matches.get(0);
    }

    private static int countOccurrences(String haystack, String needle)
    {
        int count = 0;
        int idx = 0;
        while ((idx = haystack.indexOf(needle, idx)) >= 0) {
            count++;
            idx += needle.length();
        }
        return count;
    }
}
