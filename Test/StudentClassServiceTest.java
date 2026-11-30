package Test;

import SRC.Model.ClassGroup;
import SRC.Model.ClassSession;
import SRC.Model.Student;
import SRC.Model.Teacher;
import SRC.Service.AuthService;
import SRC.Service.ClassService;
import SRC.Service.StudentService;
import java.time.DayOfWeek;
import java.util.List;

/**
 * Tests for StudentService and ClassService.
 * The fixture (the starting situation) is built fresh for each group of tests:
 *   - one admin, two teachers
 *   - class A (taught by teacher 1) with two students, class B (taught by teacher 2) with one
 */
public class StudentClassServiceTest {

    /** Everything a test needs, built in one place. */
    private static class Fixture {
        final InMemoryUserRepository users = new InMemoryUserRepository();
        final InMemoryClassRepository classRepo = new InMemoryClassRepository();
        final InMemoryStudentRepository studentRepo = new InMemoryStudentRepository();
        final InMemorySessionRepository sessionRepo = new InMemorySessionRepository();
        final AuthService auth = new AuthService(users);
        final ClassService classService = new ClassService(classRepo, sessionRepo, auth);
        final StudentService studentService = new StudentService(studentRepo, classRepo, sessionRepo, auth);
        final Teacher teacher1;
        final Teacher teacher2;
        final ClassGroup classA;
        final ClassGroup classB;
        final Student sara;   // in class A
        final Student laila;  // in class A
        final Student omar;   // in class B

        Fixture() {
            auth.createFirstAdmin("Main Admin", "admin", "adminpass1");
            auth.login("admin", "adminpass1");
            teacher1 = auth.createTeacher("Teacher One", "teacher1", "teacherpass1");
            teacher2 = auth.createTeacher("Teacher Two", "teacher2", "teacherpass2");
            classA = classService.createClass("Year 5A");
            classB = classService.createClass("Year 5B");
            sara = studentService.createStudent("Sara", classA.getClassId());
            laila = studentService.createStudent("Laila", classA.getClassId());
            omar = studentService.createStudent("Omar", classB.getClassId());
            // Sessions decide which classes a teacher "owns": teacher 1 teaches A (twice), teacher 2 teaches B.
            sessionRepo.save(new ClassSession(0, classA.getClassId(), teacher1.getId(), DayOfWeek.MONDAY, 1));
            sessionRepo.save(new ClassSession(0, classA.getClassId(), teacher1.getId(), DayOfWeek.TUESDAY, 2));
            sessionRepo.save(new ClassSession(0, classB.getClassId(), teacher2.getId(), DayOfWeek.MONDAY, 3));
        }

        void loginAsTeacher1() {
            auth.logout();
            auth.login("teacher1", "teacherpass1");
        }

        void loginAsAdmin() {
            auth.logout();
            auth.login("admin", "adminpass1");
        }
    }

    public static void run() {
        TestSupport.section("StudentClassServiceTest");
        Fixture f = new Fixture();
        testCreateClass(f);
        testCreateStudent(f);
        testAdminSeesEverything(f);
        testTeacherSeesOnlyOwn(f);
        testTeacherCannotCreate(f);
        testNotLoggedIn(f);
    }

    private static void testCreateClass(Fixture f) {
        f.loginAsAdmin();
        TestSupport.check(f.classA.getClassId() > 0, "an admin can create a class");
        TestSupport.assertThrows(IllegalStateException.class, () -> f.classService.createClass("year 5a"),
                "a duplicate class name is rejected (case ignored)");
        TestSupport.assertThrows(IllegalArgumentException.class, () -> f.classService.createClass("   "),
                "a blank class name is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class, () -> f.classService.createClass(null),
                "a missing class name is rejected");
        String tooLong = new String(new char[51]).replace('\0', 'x');
        TestSupport.assertThrows(IllegalArgumentException.class, () -> f.classService.createClass(tooLong),
                "a class name over 50 characters is rejected");
        TestSupport.assertEquals("Year 6", f.classService.createClass("  Year 6  ").getName(),
                "spaces around a class name are trimmed");
    }

    private static void testCreateStudent(Fixture f) {
        f.loginAsAdmin();
        TestSupport.check(f.sara.getStudentId() > 0, "an admin can create a student");
        TestSupport.assertEquals(f.classA.getClassId(), f.sara.getClassId(), "the student is in the chosen class");
        TestSupport.assertThrows(IllegalArgumentException.class, () -> f.studentService.createStudent("Nora", 999),
                "a student cannot be created in a class that does not exist");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.studentService.createStudent("  ", f.classA.getClassId()), "a blank student name is rejected");
        String tooLong = new String(new char[101]).replace('\0', 'x');
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> f.studentService.createStudent(tooLong, f.classA.getClassId()),
                "a student name over 100 characters is rejected");
        Student arabic = f.studentService.createStudent("\u0645\u062D\u0645\u062F", f.classA.getClassId());
        TestSupport.assertEquals("\u0645\u062D\u0645\u062F", arabic.getName(), "an Arabic name is accepted");
    }

    private static void testAdminSeesEverything(Fixture f) {
        f.loginAsAdmin();
        TestSupport.check(f.classService.getAllClasses().size() >= 2, "an admin sees all classes");
        TestSupport.assertEquals(f.classA.getName(), f.classService.getClassGroup(f.classA.getClassId()).getName(),
                "an admin can read any class");
        TestSupport.assertEquals(null, f.classService.getClassGroup(999), "an unknown class gives null");
        TestSupport.assertEquals(null, f.studentService.getStudent(999), "an unknown student gives null");
        TestSupport.assertEquals(f.omar.getName(), f.studentService.getStudent(f.omar.getStudentId()).getName(),
                "an admin can read any student");
        TestSupport.assertEquals(1, f.studentService.getStudentsInClass(f.classB.getClassId()).size(),
                "an admin sees the students of any class");
        TestSupport.assertEquals(0, f.studentService.getStudentsInClass(999).size(),
                "an unknown class has no students");
        List<ClassGroup> forTeacher1 = f.classService.getClassesForTeacher(f.teacher1.getId());
        TestSupport.assertEquals(1, forTeacher1.size(), "getClassesForTeacher has no duplicates (two sessions, one class)");
        TestSupport.assertEquals(f.classA.getClassId(), forTeacher1.get(0).getClassId(),
                "getClassesForTeacher returns the right class");
        TestSupport.assertEquals(0, f.classService.getClassesForTeacher(999).size(),
                "an unknown teacher has no classes");
    }

    private static void testTeacherSeesOnlyOwn(Fixture f) {
        f.loginAsTeacher1();
        List<ClassGroup> visible = f.classService.getAllClasses();
        TestSupport.assertEquals(1, visible.size(), "a teacher sees only their own classes");
        TestSupport.assertEquals(f.classA.getClassId(), visible.get(0).getClassId(), "...and it is the right one");
        TestSupport.assertEquals(f.classA.getName(), f.classService.getClassGroup(f.classA.getClassId()).getName(),
                "a teacher can read their own class");
        TestSupport.assertThrows(SecurityException.class, () -> f.classService.getClassGroup(f.classB.getClassId()),
                "a teacher cannot read another teacher's class");
        TestSupport.assertEquals(null, f.classService.getClassGroup(999),
                "an unknown class still gives null for a teacher");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.studentService.getStudentsInClass(f.classB.getClassId()),
                "a teacher cannot list students of another teacher's class");
        TestSupport.check(f.studentService.getStudentsInClass(f.classA.getClassId()).size() >= 2,
                "a teacher can list students of their own class");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.studentService.getStudent(f.omar.getStudentId()),
                "a teacher cannot read a student from another class");
        TestSupport.assertEquals(f.sara.getName(), f.studentService.getStudent(f.sara.getStudentId()).getName(),
                "a teacher can read a student from their own class");
        for (Student student : f.studentService.getAllStudents()) {
            TestSupport.assertEquals(f.classA.getClassId(), student.getClassId(),
                    "getAllStudents only returns students of the teacher's own classes (" + student.getName() + ")");
        }
        TestSupport.assertEquals(1, f.classService.getClassesForTeacher(f.teacher1.getId()).size(),
                "a teacher can ask for their own classes");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.classService.getClassesForTeacher(f.teacher2.getId()),
                "a teacher cannot ask for another teacher's classes");
    }

    private static void testTeacherCannotCreate(Fixture f) {
        f.loginAsTeacher1();
        TestSupport.assertThrows(SecurityException.class, () -> f.classService.createClass("Year 9"),
                "a teacher cannot create a class");
        TestSupport.assertThrows(SecurityException.class,
                () -> f.studentService.createStudent("Nora", f.classA.getClassId()),
                "a teacher cannot create a student");
    }

    private static void testNotLoggedIn(Fixture f) {
        f.auth.logout();
        TestSupport.assertThrows(SecurityException.class, () -> f.classService.getAllClasses(),
                "nobody logged in cannot list classes");
        TestSupport.assertThrows(SecurityException.class, () -> f.studentService.getAllStudents(),
                "nobody logged in cannot list students");
        TestSupport.assertThrows(SecurityException.class, () -> f.classService.createClass("Year 7"),
                "nobody logged in cannot create a class");
    }
}
