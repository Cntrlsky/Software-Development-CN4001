package Test;

import SRC.Model.Action;
import SRC.Model.Admin;
import SRC.Model.Teacher;
import SRC.Model.User;
import SRC.Service.AuthService;
import java.util.List;

/**
 * Tests for AuthService (login, permissions and account creation).
 * It uses InMemoryUserRepository so nothing is written to disk.
 */
public class AuthServiceTest {

    public static void run() {
        TestSupport.section("AuthServiceTest");
        testFirstAdmin();
        testLogin();
        testPasswordsAreHashed();
        testLogoutAndRequire();
        testCreateTeacherRules();
        testTeacherCannotCreateAccounts();
        testPermissionTable();
        testGetAllTeachers();
    }

    /** A fresh service with an empty repository. */
    private static AuthService newService() {
        return new AuthService(new InMemoryUserRepository());
    }

    /** A service that already has an admin called "admin" (password "adminpass1") logged in. */
    private static AuthService serviceWithAdminLoggedIn() {
        AuthService auth = newService();
        auth.createFirstAdmin("Main Admin", "admin", "adminpass1");
        auth.login("admin", "adminpass1");
        return auth;
    }

    private static void testFirstAdmin() {
        AuthService auth = newService();
        TestSupport.check(!auth.hasAdmin(), "a new system has no admin");
        Admin admin = auth.createFirstAdmin("Main Admin", "admin", "adminpass1");
        TestSupport.check(auth.hasAdmin(), "after createFirstAdmin there is an admin");
        TestSupport.check(admin.getId() > 0, "the new admin has an id");
        TestSupport.assertThrows(IllegalStateException.class,
                () -> auth.createFirstAdmin("Second", "admin2", "adminpass2"),
                "createFirstAdmin cannot be used a second time");
        AuthService other = newService();
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> other.createFirstAdmin("Main Admin", "admin", "short"),
                "the first admin also needs a password of 8+ characters");
    }

    private static void testLogin() {
        AuthService auth = newService();
        auth.createFirstAdmin("Main Admin", "admin", "adminpass1");
        TestSupport.assertEquals(null, auth.getCurrentUser(), "nobody is logged in at the start");
        TestSupport.assertEquals(null, auth.login("admin", "wrongpass"), "a wrong password returns null");
        TestSupport.assertEquals(null, auth.getCurrentUser(), "a failed login logs nobody in");
        TestSupport.assertEquals(null, auth.login("nobody", "adminpass1"), "an unknown user returns null");
        TestSupport.assertEquals(null, auth.login("", ""), "empty details return null");
        TestSupport.assertEquals(null, auth.login(null, null), "null details return null");
        User user = auth.login("admin", "adminpass1");
        TestSupport.check(user != null, "the right username and password log in");
        TestSupport.assertEquals(user, auth.getCurrentUser(), "the logged-in user becomes the current user");
        TestSupport.check(auth.login("ADMIN", "adminpass1") != null, "the username is not case sensitive");
        TestSupport.check(auth.login("  admin  ", "adminpass1") != null, "spaces around the username are ignored");
    }

    private static void testPasswordsAreHashed() {
        InMemoryUserRepository repo = new InMemoryUserRepository();
        AuthService auth = new AuthService(repo);
        auth.createFirstAdmin("Main Admin", "admin", "adminpass1");
        auth.login("admin", "adminpass1");
        auth.createTeacher("Teacher One", "teacher1", "samepass123");
        auth.createTeacher("Teacher Two", "teacher2", "samepass123");

        String stored = repo.findByUsername("admin").getPasswordHash();
        TestSupport.check(!stored.contains("adminpass1"), "the stored value does not contain the password");
        TestSupport.check(stored.startsWith("210000:") && stored.split(":").length == 3,
                "the stored value has the form iterations:salt:hash");
        TestSupport.check(!repo.findByUsername("teacher1").getPasswordHash()
                        .equals(repo.findByUsername("teacher2").getPasswordHash()),
                "two users with the same password get different hashes (random salt)");
    }

    private static void testLogoutAndRequire() {
        AuthService auth = serviceWithAdminLoggedIn();
        auth.require(Action.CREATE_TEACHER); // must not throw while an admin is logged in
        auth.logout();
        TestSupport.assertEquals(null, auth.getCurrentUser(), "logout clears the current user");
        TestSupport.assertThrows(SecurityException.class, () -> auth.require(Action.CREATE_TEACHER),
                "require fails when nobody is logged in");
    }

    private static void testCreateTeacherRules() {
        AuthService auth = serviceWithAdminLoggedIn();
        Teacher teacher = auth.createTeacher("Teacher One", "teacher1", "teacherpass1");
        TestSupport.check(teacher.getId() > 0, "an admin can create a teacher");
        TestSupport.assertThrows(IllegalStateException.class,
                () -> auth.createTeacher("Other", "TEACHER1", "teacherpass1"),
                "a duplicate username is rejected, whatever the case");
        TestSupport.assertThrows(IllegalStateException.class,
                () -> auth.createTeacher("Other", "admin", "teacherpass1"),
                "a teacher cannot reuse the admin's username");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> auth.createTeacher("Other", "other", "short"), "a short password is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> auth.createTeacher("  ", "other", "teacherpass1"), "a blank name is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> auth.createTeacher("Other", "has space", "teacherpass1"), "a username with a space is rejected");
        TestSupport.assertThrows(IllegalArgumentException.class,
                () -> auth.createTeacher("Other", "", "teacherpass1"), "a blank username is rejected");
        TestSupport.check(auth.login("teacher1", "teacherpass1") != null, "the new teacher can log in");
    }

    private static void testTeacherCannotCreateAccounts() {
        AuthService auth = serviceWithAdminLoggedIn();
        auth.createTeacher("Teacher One", "teacher1", "teacherpass1");
        auth.logout();
        TestSupport.assertThrows(SecurityException.class,
                () -> auth.createTeacher("X", "x1", "password123"), "nobody logged in cannot create a teacher");
        auth.login("teacher1", "teacherpass1");
        TestSupport.assertThrows(SecurityException.class,
                () -> auth.createTeacher("X", "x1", "password123"), "a teacher cannot create a teacher");
    }

    private static void testPermissionTable() {
        AuthService auth = serviceWithAdminLoggedIn();
        User admin = auth.getCurrentUser();
        Teacher teacher = auth.createTeacher("Teacher One", "teacher1", "teacherpass1");

        boolean adminCanDoAll = true;
        for (Action action : Action.values()) {
            adminCanDoAll = adminCanDoAll && auth.canDo(admin, action);
        }
        TestSupport.check(adminCanDoAll, "an admin can do every action");

        TestSupport.check(auth.canDo(teacher, Action.MARK_ATTENDANCE), "a teacher can mark attendance");
        TestSupport.check(auth.canDo(teacher, Action.VIEW_CLASS_RECORDS), "a teacher can view class records");
        TestSupport.check(auth.canDo(teacher, Action.VIEW_STUDENT_RECORDS), "a teacher can view student records");
        TestSupport.check(!auth.canDo(teacher, Action.CREATE_TEACHER), "a teacher cannot create teachers");
        TestSupport.check(!auth.canDo(teacher, Action.CREATE_STUDENT), "a teacher cannot create students");
        TestSupport.check(!auth.canDo(teacher, Action.CREATE_CLASS), "a teacher cannot create classes");
        TestSupport.check(!auth.canDo(teacher, Action.CREATE_SESSION), "a teacher cannot create sessions");
        TestSupport.check(!auth.canDo(null, Action.MARK_ATTENDANCE), "no user means no permission");
        TestSupport.check(!auth.canDo(admin, null), "no action means no permission");
    }

    private static void testGetAllTeachers() {
        AuthService auth = serviceWithAdminLoggedIn();
        auth.createTeacher("Teacher One", "teacher1", "teacherpass1");
        auth.createTeacher("Teacher Two", "teacher2", "teacherpass2");
        List<Teacher> teachers = auth.getAllTeachers();
        TestSupport.assertEquals(2, teachers.size(), "getAllTeachers lists teachers only (not the admin)");
        auth.logout();
        auth.login("teacher1", "teacherpass1");
        TestSupport.assertThrows(SecurityException.class, () -> auth.getAllTeachers(),
                "a teacher cannot list all teachers");
    }
}
