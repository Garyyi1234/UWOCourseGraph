import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Loads all UWO courses from courseLists/ into an ArrayList<Course> and provides
 * a command-line interface to browse subjects, inspect courses by number, and view random courses.
 */
public class BuildCourses
{
    private static final String DEFAULT_COURSE_LISTS_DIR = "courseLists";
    private static final String DEFAULT_RAW_IDS_FILE = "allCourseIDs_Raw.txt";
    private static final String DEFAULT_JSON_OUTPUT = "courses.json";

    private static final Pattern COURSE_HEADER_PATTERN =
        Pattern.compile("^([A-Z0-9]+)\\s+(\\d+)([A-Z]?)\\s+-\\s+(.+)$");
    private static final Pattern OPTION_SUBJECT_PATTERN =
        Pattern.compile("value=\"([^\"]+)\"[^>]*>\\s*(.+?)\\s*$");
    private static final Pattern HTML_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern WHITESPACE_PATTERN = Pattern.compile("\\s+");
    private static final Pattern DIGITS_PATTERN = Pattern.compile("^\\d{1,4}$");

    private static final String DESC_PREFIX = "Course Description:";
    private static final String EXTRA_PREFIX = "Extra Information:";
    private static final String REQUISITES_PREFIX = "REQUISITES:";
    private static final String PREREQS_TYPO_PREFIX = "Prerequisites(s):";
    private static final String ANTIREQ_TOKEN = "Antirequisite(s)";

    public static void main(String[] args) throws IOException
    {
        Path courseListsDir = Paths.get(DEFAULT_COURSE_LISTS_DIR);
        Path rawIdsFile = Paths.get(DEFAULT_RAW_IDS_FILE);

        Map<String, String> subjectNames = loadSubjectNames(rawIdsFile);
        ArrayList<Course> courseList = loadAllCourses(courseListsDir, subjectNames);

        int activeSubjects = countCoursesBySubject(courseList).size();
        System.out.println("Loaded " + courseList.size() + " courses across " + activeSubjects + " subjects.");

        if (courseList.isEmpty()) {
            System.out.println("No courses found in '" + courseListsDir + "'. Exiting.");
            return;
        }

        if (args.length > 0 && "--export-json".equals(args[0])) {
            Path outputPath = Paths.get(args.length > 1 ? args[1] : DEFAULT_JSON_OUTPUT);
            CourseJsonExporter.export(courseList, subjectNames, outputPath);
            System.out.println("Exported " + courseList.size() + " courses to " + outputPath.toAbsolutePath());
            return;
        }

        runCli(courseList, subjectNames);
    }

    /**
     * Parses subject code -> full name mappings from allCourseIDs_Raw.txt.
     * Returns an empty map if the file does not exist.
     */
    public static Map<String, String> loadSubjectNames(Path rawIdsFile) throws IOException
    {
        Map<String, String> subjectNames = new LinkedHashMap<>();
        if (rawIdsFile == null || !Files.exists(rawIdsFile)) {
            return subjectNames;
        }

        try (BufferedReader reader = Files.newBufferedReader(rawIdsFile, StandardCharsets.UTF_8)) {
            String line;
            while ((line = reader.readLine()) != null) {
                Matcher matcher = OPTION_SUBJECT_PATTERN.matcher(line);
                if (matcher.find()) {
                    String code = matcher.group(1).trim();
                    String fullName = normalizeWhitespace(matcher.group(2));
                    if (!code.isEmpty() && !fullName.isEmpty()) {
                        subjectNames.put(code, fullName);
                    }
                }
            }
        }
        return subjectNames;
    }

    /**
     * Loads every .txt file in courseListsDir (in sorted filename order) into an ArrayList<Course>.
     */
    public static ArrayList<Course> loadAllCourses(Path courseListsDir, Map<String, String> subjectNames) throws IOException
    {
        ArrayList<Course> courseList = new ArrayList<>();
        if (courseListsDir == null || !Files.isDirectory(courseListsDir)) {
            throw new IOException("Course lists directory not found: " + courseListsDir);
        }

        List<Path> files;
        try (Stream<Path> stream = Files.list(courseListsDir)) {
            files = stream
                .filter(Files::isRegularFile)
                .filter(p -> p.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".txt"))
                .sorted(Comparator.comparing(p -> p.getFileName().toString()))
                .toList();
        }

        for (Path file : files) {
            try (BufferedReader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                loadCourses(courseList, reader, subjectNames);
            }
        }
        return courseList;
    }

    /** Backward-compatible overload without subject alias metadata. */
    public static void loadCourses(ArrayList<Course> courseList, BufferedReader f) throws IOException
    {
        loadCourses(courseList, f, Collections.emptyMap());
    }

    /**
     * Reads all course blocks delimited by <h4> headers from a single reader and appends parsed Course objects.
     */
    public static void loadCourses(
        ArrayList<Course> courseList,
        BufferedReader f,
        Map<String, String> subjectNames
    ) throws IOException
    {
        List<String> currentBlock = new ArrayList<>();
        String line;

        while ((line = f.readLine()) != null) {
            String trimmed = line.trim();
            if (trimmed.startsWith("<h4>")) {
                if (!currentBlock.isEmpty()) {
                    Course parsed = parseCourseBlock(currentBlock, subjectNames);
                    if (parsed != null) {
                        courseList.add(parsed);
                    }
                    currentBlock.clear();
                }
                currentBlock.add(trimmed);
            } else if (!currentBlock.isEmpty() && !trimmed.isEmpty()) {
                currentBlock.add(trimmed);
            }
        }

        if (!currentBlock.isEmpty()) {
            Course parsed = parseCourseBlock(currentBlock, subjectNames);
            if (parsed != null) {
                courseList.add(parsed);
            }
        }
    }

    private static Course parseCourseBlock(List<String> blockLines, Map<String, String> subjectNames)
    {
        String headerText = stripHtmlAndNormalize(blockLines.get(0));
        Matcher headerMatcher = COURSE_HEADER_PATTERN.matcher(headerText);
        if (!headerMatcher.matches()) {
            System.err.println("Warning: skipping unrecognized course header: " + blockLines.get(0));
            return null;
        }

        String subjectCode = headerMatcher.group(1);
        int courseCode = Integer.parseInt(headerMatcher.group(2));
        String suffix = headerMatcher.group(3);
        String title = headerMatcher.group(4).trim();

        String[] subjects = buildSubjectArray(subjectCode, subjectNames);

        String description = "";
        List<String> extraParts = new ArrayList<>();
        List<String> antiReqParts = new ArrayList<>();
        List<String> preReqParts = new ArrayList<>();

        for (int i = 1; i < blockLines.size(); i++) {
            String cleaned = stripHtmlAndNormalize(blockLines.get(i));
            if (cleaned.isEmpty()) {
                continue;
            }

            if (cleaned.startsWith(DESC_PREFIX)) {
                description = parseDescriptionLine(cleaned, description, extraParts);
            } else if (cleaned.startsWith(EXTRA_PREFIX)) {
                addUniquePart(extraParts, stripPrefix(cleaned, EXTRA_PREFIX));
            } else if (cleaned.startsWith(REQUISITES_PREFIX) || cleaned.startsWith(PREREQS_TYPO_PREFIX)) {
                addUniquePart(preReqParts, normalizeRequisiteLine(cleaned));
            } else if (cleaned.contains(ANTIREQ_TOKEN)) {
                parseAntirequisiteLine(cleaned, extraParts, antiReqParts);
            } else {
                // Preserve any unexpected notes rather than dropping them silently.
                addUniquePart(extraParts, cleaned);
            }
        }

        String extraInfo = String.join(" ", extraParts);
        String antiReqText = String.join(" | ", antiReqParts);
        String preReqText = String.join(" | ", preReqParts);

        return new Course(
            courseCode,
            suffix,
            subjects,
            title,
            description,
            extraInfo,
            antiReqText,
            preReqText,
            null,
            null
        );
    }

    private static String[] buildSubjectArray(String subjectCode, Map<String, String> subjectNames)
    {
        if (subjectNames != null) {
            String fullName = subjectNames.get(subjectCode);
            if (fullName != null && !fullName.isEmpty() && !fullName.equalsIgnoreCase(subjectCode)) {
                return new String[] { subjectCode, fullName };
            }
        }
        return new String[] { subjectCode };
    }

    private static String parseDescriptionLine(String cleaned, String existingDescription, List<String> extraParts)
    {
        String rest = cleaned;
        while (rest.startsWith(DESC_PREFIX)) {
            rest = rest.substring(DESC_PREFIX.length()).trim();
        }

        int extraIdx = rest.indexOf(EXTRA_PREFIX);
        if (extraIdx >= 0) {
            String descPart = rest.substring(0, extraIdx).trim();
            String extraPart = rest.substring(extraIdx + EXTRA_PREFIX.length()).trim();
            addUniquePart(extraParts, extraPart);
            return existingDescription.isEmpty() ? descPart : existingDescription;
        }

        return existingDescription.isEmpty() && !rest.isEmpty() ? rest : existingDescription;
    }

    private static void parseAntirequisiteLine(String cleaned, List<String> extraParts, List<String> antiReqParts)
    {
        int antiIdx = cleaned.indexOf(ANTIREQ_TOKEN);
        if (antiIdx > 0) {
            String leadingNote = cleaned.substring(0, antiIdx).trim();
            addUniquePart(extraParts, leadingNote);
        }

        String antiPart = cleaned.substring(antiIdx).trim();
        String normalizedAnti = antiPart.replaceFirst("^Antirequisite\\(s\\)\\s*[:;]?\\s*", "").trim();
        if (normalizedAnti.isEmpty()) {
            return;
        }

        if (normalizedAnti.equalsIgnoreCase("None")) {
            if (antiReqParts.isEmpty()) {
                antiReqParts.add("None");
            }
            return;
        }

        // Some scraped blocks had a synthetic "None" inserted before a real antirequisite line.
        if (antiReqParts.size() == 1 && "None".equalsIgnoreCase(antiReqParts.get(0))) {
            antiReqParts.clear();
        }
        addUniquePart(antiReqParts, normalizedAnti);
    }

    private static String normalizeRequisiteLine(String cleaned)
    {
        if (cleaned.startsWith(REQUISITES_PREFIX)) {
            return stripPrefix(cleaned, REQUISITES_PREFIX);
        }
        if (cleaned.startsWith(PREREQS_TYPO_PREFIX)) {
            String rest = stripPrefix(cleaned, PREREQS_TYPO_PREFIX);
            return rest.equalsIgnoreCase("None") ? "None" : "Prerequisite(s): " + rest;
        }
        return cleaned;
    }

    private static String stripPrefix(String text, String prefix)
    {
        return text.substring(prefix.length()).trim();
    }

    private static void addUniquePart(List<String> parts, String value)
    {
        if (value != null && !value.isEmpty() && !parts.contains(value)) {
            parts.add(value);
        }
    }

    private static String stripHtmlAndNormalize(String raw)
    {
        String withoutTags = HTML_TAG_PATTERN.matcher(raw).replaceAll("");
        return normalizeWhitespace(withoutTags);
    }

    private static String normalizeWhitespace(String raw)
    {
        return WHITESPACE_PATTERN.matcher(raw.replace('\u00A0', ' ')).replaceAll(" ").trim();
    }

    /** Returns all courses matching a subject code or full subject name (case-insensitive). */
    public static List<Course> findCoursesBySubject(List<Course> courses, String subjectQuery)
    {
        List<Course> matches = new ArrayList<>();
        if (courses == null || subjectQuery == null || subjectQuery.trim().isEmpty()) {
            return matches;
        }
        for (Course course : courses) {
            if (course.matchesSubject(subjectQuery)) {
                matches.add(course);
            }
        }
        return matches;
    }

    /** Returns all courses matching a numeric course code across all subjects and suffixes. */
    public static List<Course> findCoursesByNumber(List<Course> courses, int code)
    {
        List<Course> matches = new ArrayList<>();
        if (courses == null) {
            return matches;
        }
        for (Course course : courses) {
            if (course.getCourseCode() == code) {
                matches.add(course);
            }
        }
        return matches;
    }

    /** Returns all courses matching both subject (code or name) and course number. */
    public static List<Course> findCourse(List<Course> courses, String subject, int code)
    {
        List<Course> matches = new ArrayList<>();
        if (courses == null || subject == null) {
            return matches;
        }
        for (Course course : courses) {
            if (course.getCourseCode() == code && course.matchesSubject(subject)) {
                matches.add(course);
            }
        }
        return matches;
    }

    /** Returns a random course from the list, or null if empty. */
    public static Course getRandomCourse(List<Course> courses, Random random)
    {
        if (courses == null || courses.isEmpty()) {
            return null;
        }
        return courses.get(random.nextInt(courses.size()));
    }

    private static Map<String, Integer> countCoursesBySubject(List<Course> courses)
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

    private static void runCli(ArrayList<Course> courses, Map<String, String> subjectNames)
    {
        Random random = new Random();
        try (Scanner scanner = new Scanner(System.in, StandardCharsets.UTF_8)) {
            while (true) {
                printMenu();
                if (!scanner.hasNextLine()) {
                    break;
                }
                String choice = scanner.nextLine().trim();

                switch (choice) {
                    case "1" -> printAvailableSubjects(courses, subjectNames);
                    case "2" -> handleFacultyLookup(scanner, courses, subjectNames);
                    case "3" -> handleCourseNumberLookup(scanner, courses);
                    case "4" -> handleRandomCourse(courses, random);
                    case "5" -> handleJsonExport(scanner, courses, subjectNames);
                    case "0", "q", "Q", "exit", "quit" -> {
                        System.out.println("Goodbye!");
                        return;
                    }
                    default -> System.out.println("Invalid option. Please choose 1, 2, 3, 4, 5, or 0.");
                }
            }
        }
    }

    private static void printMenu()
    {
        System.out.println();
        System.out.println("=== UWO Course Graph CLI ===");
        System.out.println("1. List all available subjects / faculties");
        System.out.println("2. Print all courses in a subject / faculty (full detail)");
        System.out.println("3. Choose a course by its number");
        System.out.println("4. Show a random course");
        System.out.println("5. Export all courses to JSON (" + DEFAULT_JSON_OUTPUT + ")");
        System.out.println("0. Exit");
        System.out.print("Select an option: ");
    }

    private static void printAvailableSubjects(List<Course> courses, Map<String, String> subjectNames)
    {
        Map<String, Integer> counts = countCoursesBySubject(courses);
        System.out.println();
        System.out.println("Available subjects (" + counts.size() + "):");
        for (Map.Entry<String, Integer> entry : counts.entrySet()) {
            String code = entry.getKey();
            String fullName = subjectNames.getOrDefault(code, code);
            System.out.printf("  %-10s - %-34s (%d courses)%n", code, fullName, entry.getValue());
        }
    }

    private static void handleFacultyLookup(
        Scanner scanner,
        List<Course> courses,
        Map<String, String> subjectNames
    )
    {
        System.out.print("Enter subject / faculty code or name (e.g., COMPSCI or Computer Science): ");
        if (!scanner.hasNextLine()) {
            return;
        }
        String query = scanner.nextLine().trim();
        if (query.isEmpty()) {
            System.out.println("Subject cannot be empty.");
            return;
        }

        List<Course> matches = findCoursesBySubject(courses, query);
        if (matches.isEmpty()) {
            System.out.println("No courses found for '" + query + "'.");
            printSubjectSuggestions(courses, subjectNames, query);
            return;
        }

        System.out.println();
        System.out.println("Found " + matches.size() + " course(s) for '" + query + "':");
        for (Course course : matches) {
            System.out.println(course.toDetailedString());
        }
        System.out.println("Displayed " + matches.size() + " course(s).");
    }

    private static void printSubjectSuggestions(
        List<Course> courses,
        Map<String, String> subjectNames,
        String query
    )
    {
        String lowerQuery = query.toLowerCase(Locale.ROOT);
        Map<String, Integer> counts = countCoursesBySubject(courses);
        List<String> suggestions = new ArrayList<>();

        for (String code : counts.keySet()) {
            String fullName = subjectNames.getOrDefault(code, "");
            if (code.toLowerCase(Locale.ROOT).contains(lowerQuery)
                || fullName.toLowerCase(Locale.ROOT).contains(lowerQuery)) {
                String label = fullName.isEmpty() || fullName.equalsIgnoreCase(code)
                    ? code
                    : code + " (" + fullName + ")";
                suggestions.add(label);
            }
        }

        if (!suggestions.isEmpty()) {
            System.out.println("Did you mean: " + String.join(", ", suggestions));
        }
    }

    private static void handleCourseNumberLookup(Scanner scanner, List<Course> courses)
    {
        System.out.print("Enter 4-digit course number (e.g., 1026 or 0109): ");
        if (!scanner.hasNextLine()) {
            return;
        }
        String rawInput = scanner.nextLine().trim();
        if (!DIGITS_PATTERN.matcher(rawInput).matches()) {
            System.out.println("Invalid course number '" + rawInput + "'. Please enter digits only (e.g., 1026).");
            return;
        }

        int number = Integer.parseInt(rawInput);
        List<Course> matches = findCoursesByNumber(courses, number);
        if (matches.isEmpty()) {
            System.out.println("No courses found with number " + String.format("%04d", number) + ".");
            return;
        }

        System.out.println();
        System.out.println("Found " + matches.size() + " course(s) with number " + String.format("%04d", number) + ":");
        for (Course course : matches) {
            System.out.println(course.toDetailedString());
        }
    }

    private static void handleRandomCourse(List<Course> courses, Random random)
    {
        Course picked = getRandomCourse(courses, random);
        if (picked == null) {
            System.out.println("No courses loaded.");
            return;
        }
        System.out.println();
        System.out.println("Random course (from " + courses.size() + " total courses):");
        System.out.println(picked.toDetailedString());
    }

    private static void handleJsonExport(
        Scanner scanner,
        List<Course> courses,
        Map<String, String> subjectNames
    )
    {
        System.out.print("Output file path [press Enter for " + DEFAULT_JSON_OUTPUT + "]: ");
        if (!scanner.hasNextLine()) {
            return;
        }
        String input = scanner.nextLine().trim();
        Path outputPath = Paths.get(input.isEmpty() ? DEFAULT_JSON_OUTPUT : input);
        try {
            CourseJsonExporter.export(courses, subjectNames, outputPath);
            System.out.println("Exported " + courses.size() + " courses to " + outputPath + ".");
        } catch (IOException e) {
            System.out.println("Failed to export JSON: " + e.getMessage());
        }
    }
}
