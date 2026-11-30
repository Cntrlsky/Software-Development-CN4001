package Test;

import SRC.Model.AttendanceRecord;
import SRC.Model.ClassGroup;
import SRC.Model.ClassSession;
import SRC.Model.Status;
import SRC.Model.Student;
import SRC.Model.Teacher;
import SRC.Service.AttendanceService;
import SRC.Service.AuthService;
import SRC.Service.SessionService;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Tests for SessionService and AttendanceService.
 *
 * The fixture builds the data directly through the repositories (not through other services),
 * so this test file depends only on AuthService.
 *   - admin + teacher 1 + teacher 2
 *   - class A with students sara and laila, taught by teacher 1 in session 1 (Monday, period 1)
 *   - class B with student omar, taught by teacher 2 in session 2 (Tuesday, period 2)
 *   - class C with no students, taught by teacher 1 in session 3
 */
public class AttendanceSessionServiceTest {

    private static class Fixture {
        final InMemoryUserRepository users = new InMemoryUserRepository();
        final InMemoryClassRepository classRepo = new InMemoryClassRepository();
        final InMemoryStudentRepository studentRepo = new InMemoryStudentRepository();
        final InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        final InMemoryAttendanceRepository recordRepo = new InMemoryAttendanceRepository();
        final AuthService auth = new AuthService(users);
        final SessionService sessionService = new SessionService(sessionRepo, classRepo, users, auth);
        final AttendanceService attendance = new AttendanceService(recordRepo, sessionRepo, studentRepo, auth);
        final Teacher teacher1;
        final Teacher teacher2;
        final ClassGroup classA;
        final ClassGroup classB;
        final ClassGroup classC;
        final Student sara;
        final Student laila;
        final Student omar;
        final ClassSession session1;
        final ClassSession session2;
        final ClassSession session3;

        Fixture() {
            auth.createFirstAdmin("Main Admin", "admin", "adminpass1");
            auth.login("admin", "adminpass1");
            teacher1 = auth.createTeacher("Teacher One", "teacher1", "teacherpass1");
            teacher2 = auth.createTeacher("Teacher Two", "teacher2", "teacherpass2");
            classA = classRepo.save(new ClassGroup(0, "Year 5A"));
            classB = classRepo.save(new ClassGroup(0, "Year 5B"));
            classC = classRepo.save(new ClassGroup(0, "Year 5C"));
            sara = studentRepo.save(new Student(0, "Sara", classA.getClassId()));
            laila = studentRepo.save(new Student(0, "Laila", classA.getClassId()));
            omar = studentRepo.save(new Student(0, "Omar", classB.getClassId()));
            session1 = sessionService.createSession(classA.getClassId(), teacher1.getId(), DayOfWeek.MONDAY, 1);
            session2 = sessionService.createSession(classB.getClassId(), teacher2.getId(), DayOfWeek.TUESDAY, 2);
            session3 = sessionService.createSession(classC.getClassId(), teacher1.getId(), DayOfWeek.SUNDAY, 3);
        }

        void loginAsTeacher1() {
            auth.logout();
            auth.login("teacher1", "teacherpass1");
        }

        void loginAsTeacher2() {
            auth.logout();
            auth.login("teacher2", "teacherpass2");
        }

        void loginAsAdmin() {
            auth.logout();
            auth.login("admin", "adminpass1");
        }

        /** A complete set of marks for class A. */
        Map<Integer, Status> marksForClassA() {
            Map<Integer, Status> marks = new HashMap<>();
            marks.put(sara.getStudentId(), Status.PRESENT);
            marks.put(laila.getStudentId(), Status.LATE);
            return marks;
        }
    }

    public static void run() {
        TestSupport.section("AttendanceSessionServiceTest");
        testCreateSession();
        testGetSessions();
        testMarkAttendanceHappyPath();
        testMarkAttendanceRules();
        testAdminMayMark();
        testReadingRecords();
    }

    private static void testCreateSession() {
        Fixture f = new Fixture();
        f.loginAsAdmin();
        TestSupport.check(f.session1.getSessionId() > 0, "an admin can create a session");
        TestSupport.assertEquals(DayOfWeek.MONDAY, f.session1.getDayOfWeek(), "the day is stored");
        TestSupport.assertEquals(1, f.session1.getPeriod(), "the period is stored");
        int classId = f.classA.getClassId();
        int teacherId = f.teacher1.getId();
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.createSession(999, teacherId, DayOfWeek.MONDAY, 1), "an unknown class is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.createSession(classId, 999, DayOfWeek.MONDAY, 1), "an unknown teacher is rejected");
        int adminId = f.auth.getCurrentUser().getId();
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.createSession(classId, adminId, DayOfWeek.MONDAY, 1),
                "an admin account cannot be used as the teacher of a session");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.createSession(classId, teacherId, DayOfWeek.MONDAY, 0), "period 0 is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.createSession(classId, teacherId, DayOfWeek.MONDAY, 11), "period 11 is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.sessionService.createSession(classId, teacherId, null, 1), "a missing day is rejected");
        TestSupport.check(f.sessionService.createSession(classId, teacherId, DayOfWeek.MONDAY, 10) != null,
                "period 10 is accepted");
        TestSupport.check(f.sessionService.createSession(classId, teacherId, DayOfWeek.MONDAY, 1) != null,
                "the same slot can be used twice (there are no clash checks)");
        f.loginAsTeacher1();
        TestSupport.assertThrows(SecurityException.class,
                () -> f.sessionService.createSession(classId, teacherId, DayOfWeek.MONDAY, 2),
                "a teacher cannot create a session");
    }

    private static void testGetSessions() {
        Fixture f = new Fixture();
        f.loginAsTeacher1();
        TestSupport.assertEquals(f.session1.getSessionId(), f.sessionService.getSession(f.session1.getSessionId()).getSessionId(),
                "a teacher can get their own session");
        TestSupport.assertThrows(SecurityException.class, () -> f.sessionService.getSession(f.session2.getSessionId()),
                "a teacher cannot get another teacher's session");
        TestSupport.assertEquals(null, f.sessionService.getSession(999), "an unknown session gives null");
        List<ClassSession> mine = f.sessionService.getSessionsForTeacher(f.teacher1.getId());
        TestSupport.assertEquals(2, mine.size(), "a teacher sees their own two sessions");
        TestSupport.assertEquals(f.session3.getSessionId(), mine.get(0).getSessionId(),
                "sessions are ordered with Sunday first (session 3 is on Sunday, session 1 on Monday)");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.sessionService.getSessionsForTeacher(f.teacher2.getId()),
                "a teacher cannot list another teacher's sessions");
        f.loginAsAdmin();
        TestSupport.assertEquals(1, f.sessionService.getSessionsForTeacher(f.teacher2.getId()).size(),
                "an admin can list any teacher's sessions");
    }

    private static void testMarkAttendanceHappyPath() {
        Fixture f = new Fixture();
        f.loginAsTeacher1();
        LocalDate today = LocalDate.now();
        int sessionId = f.session1.getSessionId();
        TestSupport.check(!f.attendance.isAlreadyMarked(sessionId, today), "before marking, the session is not marked");
        f.attendance.markAttendance(f.teacher1.getId(), sessionId, today, f.marksForClassA());
        TestSupport.check(f.attendance.isAlreadyMarked(sessionId, today), "after marking, the session is marked");
        List<AttendanceRecord> saved = f.recordRepo.findBySessionAndDate(sessionId, today);
        TestSupport.assertEquals(2, saved.size(), "one record is saved per student");
        TestSupport.assertEquals(Status.PRESENT, f.recordRepo.findByStudentId(f.sara.getStudentId()).get(0).getStatus(),
                "Sara was saved as PRESENT");
        TestSupport.assertEquals(Status.LATE, f.recordRepo.findByStudentId(f.laila.getStudentId()).get(0).getStatus(),
                "Laila was saved as LATE");
        TestSupport.check(!f.attendance.isAlreadyMarked(sessionId, today.minusDays(1)),
                "yesterday is still not marked");
        TestSupport.check(!f.attendance.isAlreadyMarked(999, today), "an unknown session is not marked");
    }

    private static void testMarkAttendanceRules() {
        Fixture f = new Fixture();
        f.loginAsTeacher1();
        LocalDate today = LocalDate.now();
        int sessionId = f.session1.getSessionId();
        int teacherId = f.teacher1.getId();

        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today.minusDays(1), f.marksForClassA()),
                "yesterday is rejected (today only)");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today.plusDays(1), f.marksForClassA()),
                "tomorrow is rejected (today only)");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, null, f.marksForClassA()),
                "a missing date is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, 999, today, f.marksForClassA()),
                "an unknown session is rejected");

        Map<Integer, Status> missingOne = new HashMap<>();
        missingOne.put(f.sara.getStudentId(), Status.PRESENT);
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today, missingOne),
                "marks that leave out a student are rejected");

        Map<Integer, Status> withNullStatus = f.marksForClassA();
        withNullStatus.put(f.laila.getStudentId(), null);
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today, withNullStatus),
                "a student without a status is rejected");

        Map<Integer, Status> withExtra = f.marksForClassA();
        withExtra.put(f.omar.getStudentId(), Status.PRESENT); // Omar is in another class
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today, withExtra),
                "marks for a student from another class are rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today, null),
                "missing marks are rejected");
        TestSupport.assertEquals(0, f.recordRepo.findAll().size(), "none of the rejected attempts saved anything");

        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.attendance.markAttendance(teacherId, f.session3.getSessionId(), today, new HashMap<Integer, Status>()),
                "a class with no students cannot be marked");

        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.markAttendance(f.teacher2.getId(), f.session2.getSessionId(), today,
                        marksForOmar(f)),
                "a teacher cannot mark another teacher's session");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.markAttendance(f.teacher2.getId(), sessionId, today, f.marksForClassA()),
                "giving the wrong teacher id is rejected");

        f.attendance.markAttendance(teacherId, sessionId, today, f.marksForClassA());
        TestSupport.assertThrows(IllegalStateException.class,
                () -> f.attendance.markAttendance(teacherId, sessionId, today, f.marksForClassA()),
                "marking the same session twice on the same day is rejected");
        TestSupport.assertEquals(2, f.recordRepo.findAll().size(), "the second attempt did not add records");

        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.isAlreadyMarked(f.session2.getSessionId(), today),
                "a teacher cannot check another teacher's session");

        f.auth.logout();
        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.markAttendance(teacherId, f.session3.getSessionId(), today, f.marksForClassA()),
                "nobody logged in cannot mark attendance");
    }

    private static Map<Integer, Status> marksForOmar(Fixture f) {
        Map<Integer, Status> marks = new HashMap<>();
        marks.put(f.omar.getStudentId(), Status.PRESENT);
        return marks;
    }

    private static void testAdminMayMark() {
        Fixture f = new Fixture();
        f.loginAsAdmin();
        LocalDate today = LocalDate.now();
        f.attendance.markAttendance(f.teacher2.getId(), f.session2.getSessionId(), today, marksForOmar(f));
        TestSupport.assertEquals(1, f.recordRepo.findBySessionAndDate(f.session2.getSessionId(), today).size(),
                "an admin can mark any session");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.markAttendance(f.teacher1.getId(), f.session2.getSessionId(), today, marksForOmar(f)),
                "even an admin must give the session's own teacher id");
    }

    private static void testReadingRecords() {
        Fixture f = new Fixture();
        // Put some history in directly so the sorting can be tested.
        LocalDate today = LocalDate.now();
        f.recordRepo.save(new AttendanceRecord(0, f.sara.getStudentId(), f.session1.getSessionId(), today.minusDays(7), Status.ABSENT));
        f.recordRepo.save(new AttendanceRecord(0, f.sara.getStudentId(), f.session1.getSessionId(), today.minusDays(14), Status.PRESENT));
        f.recordRepo.save(new AttendanceRecord(0, f.omar.getStudentId(), f.session2.getSessionId(), today.minusDays(7), Status.LATE));

        f.loginAsTeacher1();
        List<AttendanceRecord> classRecords = f.attendance.getRecordsForClass(f.classA.getClassId());
        TestSupport.assertEquals(2, classRecords.size(), "a teacher sees the records of their own class");
        TestSupport.assertEquals(today.minusDays(14), classRecords.get(0).getDate(), "class records are sorted oldest first");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.getRecordsForClass(f.classB.getClassId()),
                "a teacher cannot read another teacher's class records");
        TestSupport.assertEquals(0, f.attendance.getRecordsForClass(f.classC.getClassId()).size(),
                "a class with no records gives an empty list");

        List<AttendanceRecord> studentRecords = f.attendance.getRecordsForStudent(f.sara.getStudentId());
        TestSupport.assertEquals(2, studentRecords.size(), "a teacher sees the records of a student in their class");
        TestSupport.assertEquals(today.minusDays(14), studentRecords.get(0).getDate(), "student records are sorted oldest first");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.attendance.getRecordsForStudent(f.omar.getStudentId()),
                "a teacher cannot read records of a student in another class");
        TestSupport.assertEquals(0, f.attendance.getRecordsForStudent(999).size(), "an unknown student gives an empty list");
        TestSupport.assertThrows(SecurityException.class, () -> f.attendance.getRecordsForClass(999),
                "a teacher asking about a class that is not theirs is refused, even if it does not exist");

        f.loginAsAdmin();
        TestSupport.assertEquals(3, f.attendance.getRecordsForClass(f.classA.getClassId()).size() + f.attendance.getRecordsForClass(f.classB.getClassId()).size(),
                "an admin can read the records of any class");
        TestSupport.assertEquals(0, f.attendance.getRecordsForClass(999).size(), "an unknown class gives an empty list for an admin");
        TestSupport.assertEquals(1, f.attendance.getRecordsForStudent(f.omar.getStudentId()).size(),
                "an admin can read the records of any student");
    }
}
