package Test;

import SRC.Model.Admin;
import SRC.Model.AttendanceRecord;
import SRC.Model.ClassGroup;
import SRC.Model.ClassSession;
import SRC.Model.Status;
import SRC.Model.Student;
import SRC.Model.Teacher;
import SRC.Model.User;
import SRC.Storage.CsvAttendanceRepository;
import SRC.Storage.CsvClassRepository;
import SRC.Storage.CsvFile;
import SRC.Storage.CsvSessionRepository;
import SRC.Storage.CsvStudentRepository;
import SRC.Storage.CsvUserRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Tests for the storage layer: CsvFile and the five csv repositories.
 * Everything happens in a temporary folder that is deleted at the end, so the real
 * Data folder is never touched.
 */
public class StorageTest {

    public static void run() {
        TestSupport.section("StorageTest (CsvFile and csv repositories)");
        Path folder = null;
        try {
            folder = Files.createTempDirectory("attendance-test");
            testMissingFileIsCreated(folder);
            testRoundTripWithAwkwardText(folder);
            testHeaderMismatch(folder);
            testWrongColumnCount(folder);
            testUnclosedQuote(folder);
            testNoTempFileLeftBehind(folder);
            testWindowsLineEndings(folder);
            testEmptyFile(folder);
            testUserRepository(folder);
            testStudentAndClassRepositories(folder);
            testSessionRepository(folder);
            testAttendanceRepository(folder);
            testCorruptRepositoryData(folder);
        } catch (IOException e) {
            TestSupport.check(false, "storage tests could not use a temp folder: " + e.getMessage());
        } finally {
            if (folder != null) {
                deleteRecursively(folder);
            }
        }
    }

    // ------------------------------------------------------------------ CsvFile tests

    private static void testMissingFileIsCreated(Path folder) throws IOException {
        String path = folder.resolve("sub").resolve("new.csv").toString();
        CsvFile file = new CsvFile(path, new String[] {"id", "name"});
        TestSupport.check(file.readAll().isEmpty(), "a missing file reads as zero rows");
        TestSupport.check(Files.exists(Paths.get(path)), "reading a missing file creates it (and its folder)");
        TestSupport.assertEquals("id,name\n", read(path), "the new file contains only the header line");
    }

    private static void testRoundTripWithAwkwardText(Path folder) {
        String path = folder.resolve("awkward.csv").toString();
        CsvFile file = new CsvFile(path, new String[] {"id", "name"});
        List<String[]> rows = new ArrayList<>();
        rows.add(new String[] {"1", "Smith, John"});               // comma
        rows.add(new String[] {"2", "Say \"hi\""});                // quotes
        rows.add(new String[] {"3", "two\nlines"});                // line break
        rows.add(new String[] {"4", "\u0645\u062D\u0645\u062F \u0623\u062D\u0645\u062F"}); // Arabic name
        rows.add(new String[] {"5", ""});                          // empty value
        file.writeAll(rows);

        List<String[]> back = new CsvFile(path, new String[] {"id", "name"}).readAll();
        TestSupport.assertEquals(5, back.size(), "five rows come back");
        TestSupport.assertEquals("Smith, John", back.get(0)[1], "a comma inside a value survives");
        TestSupport.assertEquals("Say \"hi\"", back.get(1)[1], "quotes inside a value survive");
        TestSupport.assertEquals("two\nlines", back.get(2)[1], "a line break inside a value survives");
        TestSupport.assertEquals(rows.get(3)[1], back.get(3)[1], "Arabic text survives (UTF-8)");
        TestSupport.assertEquals("", back.get(4)[1], "an empty value survives");
    }

    private static void testHeaderMismatch(Path folder) throws IOException {
        String path = folder.resolve("wrongheader.csv").toString();
        write(path, "id,title\n1,x\n");
        CsvFile file = new CsvFile(path, new String[] {"id", "name"});
        TestSupport.assertThrows(IllegalStateException.class, () -> file.readAll(), "a wrong header is rejected");
    }

    private static void testWrongColumnCount(Path folder) throws IOException {
        String path = folder.resolve("badrow.csv").toString();
        write(path, "id,name\n1,Ok\n2\n");
        CsvFile file = new CsvFile(path, new String[] {"id", "name"});
        try {
            file.readAll();
            TestSupport.check(false, "a row with the wrong number of columns is rejected");
        } catch (IllegalStateException e) {
            TestSupport.check(e.getMessage().contains("badrow.csv") && e.getMessage().contains("line 3"),
                    "the error names the file and the line (" + e.getMessage() + ")");
        }
    }

    private static void testUnclosedQuote(Path folder) throws IOException {
        String path = folder.resolve("quote.csv").toString();
        write(path, "id,name\n1,\"never closed\n");
        CsvFile file = new CsvFile(path, new String[] {"id", "name"});
        TestSupport.assertThrows(IllegalStateException.class, () -> file.readAll(), "an unclosed quote is rejected");
    }

    private static void testNoTempFileLeftBehind(Path folder) throws IOException {
        Path own = Files.createDirectory(folder.resolve("tempcheck"));
        CsvFile file = new CsvFile(own.resolve("data.csv").toString(), new String[] {"id"});
        file.writeAll(new ArrayList<String[]>());
        file.writeAll(Arrays.<String[]>asList(new String[] {"1"}));
        String[] names = own.toFile().list();
        TestSupport.check(names != null && names.length == 1 && names[0].equals("data.csv"),
                "writeAll leaves only the csv file in the folder (no temp file)");
    }

    private static void testWindowsLineEndings(Path folder) throws IOException {
        String path = folder.resolve("crlf.csv").toString();
        write(path, "id,name\r\n1,Sara\r\n2,Omar\r\n");
        List<String[]> rows = new CsvFile(path, new String[] {"id", "name"}).readAll();
        TestSupport.assertEquals(2, rows.size(), "Windows line endings (CRLF) are read correctly");
        TestSupport.assertEquals("Omar", rows.get(1)[1], "no stray carriage return stays in the value");
    }

    private static void testEmptyFile(Path folder) throws IOException {
        String path = folder.resolve("empty.csv").toString();
        write(path, "");
        CsvFile file = new CsvFile(path, new String[] {"id", "name"});
        TestSupport.check(file.readAll().isEmpty(), "an empty file reads as zero rows");
        TestSupport.assertEquals("id,name\n", read(path), "an empty file gets its header written");
    }

    // ------------------------------------------------------------- repository tests

    private static void testUserRepository(Path folder) {
        String path = folder.resolve("users.csv").toString();
        CsvUserRepository repo = new CsvUserRepository(path);
        User admin = repo.save(new Admin(0, "Mona, the Admin", "admin", "hash-a"));
        User teacher = repo.save(new Teacher(0, "Tarek", "tarek", "hash-t"));
        TestSupport.assertEquals(1, admin.getId(), "the first saved user gets id 1");
        TestSupport.assertEquals(2, teacher.getId(), "the second saved user gets id 2");

        CsvUserRepository reloaded = new CsvUserRepository(path); // a NEW object reading the same file
        TestSupport.assertEquals(2, reloaded.findAll().size(), "both users are still there after reloading");
        TestSupport.check(reloaded.findById(1) instanceof Admin, "an ADMIN row comes back as an Admin");
        TestSupport.check(reloaded.findById(2) instanceof Teacher, "a TEACHER row comes back as a Teacher");
        TestSupport.assertEquals("Mona, the Admin", reloaded.findById(1).getName(), "a name with a comma survives");
        TestSupport.assertEquals(2, reloaded.findByUsername("TAREK").getId(), "findByUsername ignores upper/lower case");
        TestSupport.assertEquals(null, reloaded.findByUsername("nobody"), "an unknown username gives null");
        TestSupport.assertEquals(null, reloaded.findById(99), "an unknown id gives null");

        reloaded.save(new Teacher(2, "Tarek Renamed", "tarek", "hash-t"));
        TestSupport.assertEquals("Tarek Renamed", new CsvUserRepository(path).findById(2).getName(),
                "saving with an existing id replaces that user");
        TestSupport.assertEquals(2, new CsvUserRepository(path).findAll().size(), "replacing does not add a row");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> reloaded.save(new Teacher(77, "Ghost", "ghost", "x")), "saving an unknown id is rejected");
    }

    private static void testStudentAndClassRepositories(Path folder) {
        CsvClassRepository classes = new CsvClassRepository(folder.resolve("classes.csv").toString());
        ClassGroup classA = classes.save(new ClassGroup(0, "Year 5A"));
        ClassGroup classB = classes.save(new ClassGroup(0, "Year 5B"));
        TestSupport.assertEquals(2, new CsvClassRepository(folder.resolve("classes.csv").toString()).findAll().size(),
                "classes survive reloading");

        String studentPath = folder.resolve("students.csv").toString();
        CsvStudentRepository students = new CsvStudentRepository(studentPath);
        students.save(new Student(0, "Sara", classA.getClassId()));
        students.save(new Student(0, "Omar", classB.getClassId()));
        students.save(new Student(0, "Laila", classA.getClassId()));
        CsvStudentRepository reloaded = new CsvStudentRepository(studentPath);
        TestSupport.assertEquals(3, reloaded.findAll().size(), "students survive reloading");
        TestSupport.assertEquals(2, reloaded.findByClassId(classA.getClassId()).size(), "findByClassId finds the right students");
        TestSupport.assertEquals("Omar", reloaded.findById(2).getName(), "findById finds a student");
    }

    private static void testSessionRepository(Path folder) {
        String path = folder.resolve("sessions.csv").toString();
        CsvSessionRepository repo = new CsvSessionRepository(path);
        repo.save(new ClassSession(0, 1, 10, DayOfWeek.MONDAY, 1));
        repo.save(new ClassSession(0, 2, 10, DayOfWeek.TUESDAY, 3));
        repo.save(new ClassSession(0, 1, 11, DayOfWeek.SUNDAY, 2));
        CsvSessionRepository reloaded = new CsvSessionRepository(path);
        TestSupport.assertEquals(3, reloaded.findAll().size(), "sessions survive reloading");
        TestSupport.assertEquals(2, reloaded.findByTeacherId(10).size(), "findByTeacherId works");
        TestSupport.assertEquals(2, reloaded.findByClassId(1).size(), "findByClassId works");
        TestSupport.assertEquals(DayOfWeek.TUESDAY, reloaded.findById(2).getDayOfWeek(), "the day of the week round-trips");
        TestSupport.assertEquals(3, reloaded.findById(2).getPeriod(), "the period round-trips");
    }

    private static void testAttendanceRepository(Path folder) {
        String path = folder.resolve("attendance.csv").toString();
        CsvAttendanceRepository repo = new CsvAttendanceRepository(path);
        LocalDate day = LocalDate.of(2026, 11, 27);
        repo.save(new AttendanceRecord(0, 1, 5, day, Status.PRESENT));
        repo.save(new AttendanceRecord(0, 2, 5, day, Status.LATE));
        repo.save(new AttendanceRecord(0, 1, 6, day.plusDays(1), Status.ABSENT));
        CsvAttendanceRepository reloaded = new CsvAttendanceRepository(path);
        TestSupport.assertEquals(3, reloaded.findAll().size(), "records survive reloading");
        TestSupport.assertEquals(2, reloaded.findBySessionId(5).size(), "findBySessionId works");
        TestSupport.assertEquals(2, reloaded.findBySessionAndDate(5, day).size(), "findBySessionAndDate works");
        TestSupport.assertEquals(0, reloaded.findBySessionAndDate(5, day.plusDays(1)).size(),
                "findBySessionAndDate respects the date");
        TestSupport.assertEquals(2, reloaded.findByStudentId(1).size(), "findByStudentId works");
        TestSupport.assertEquals(Status.LATE, reloaded.findById(2).getStatus(), "the status round-trips");
        TestSupport.assertEquals(day, reloaded.findById(1).getDate(), "the date round-trips");
    }

    private static void testCorruptRepositoryData(Path folder) throws IOException {
        String path = folder.resolve("corrupt-users.csv").toString();
        write(path, "id,name,username,passwordHash,role\n1,A,a,h,BOSS\n");
        TestSupport.assertThrows(IllegalStateException.class, () -> new CsvUserRepository(path).findAll(),
                "an unknown role in users.csv is reported as a corrupt file");

        String sessionPath = folder.resolve("corrupt-sessions.csv").toString();
        write(sessionPath, "id,classId,teacherId,dayOfWeek,period\n1,1,1,FUNDAY,1\n");
        TestSupport.assertThrows(IllegalStateException.class, () -> new CsvSessionRepository(sessionPath).findAll(),
                "an invalid day in sessions.csv is reported as a corrupt file");

        String studentPath = folder.resolve("corrupt-students.csv").toString();
        write(studentPath, "id,name,classId\nabc,Sara,1\n");
        TestSupport.assertThrows(IllegalStateException.class, () -> new CsvStudentRepository(studentPath).findAll(),
                "a non-numeric id in students.csv is reported as a corrupt file");
    }

    // ------------------------------------------------------------------ small helpers

    private static void write(String path, String text) throws IOException {
        Files.write(Paths.get(path), text.getBytes(StandardCharsets.UTF_8));
    }

    private static String read(String path) throws IOException {
        return new String(Files.readAllBytes(Paths.get(path)), StandardCharsets.UTF_8);
    }

    private static void deleteRecursively(Path path) {
        try {
            if (Files.isDirectory(path)) {
                try (java.util.stream.Stream<Path> children = Files.list(path)) {
                    for (Path child : (Iterable<Path>) children::iterator) {
                        deleteRecursively(child);
                    }
                }
            }
            Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // cleaning up a temp folder is best effort
        }
    }
}
