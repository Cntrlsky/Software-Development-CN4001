package Test;

/**
 * Runs every test class and prints a summary.
 *
 * How to run (from the repository root, after compiling into the "out" folder):
 *     java -cp out Test.RunAllTests
 * The program ends with exit code 1 if any check failed, so it also works in scripts.
 */
public class RunAllTests {

    public static void main(String[] args) {
        StorageTest.run();
        AuthServiceTest.run();
        StudentClassServiceTest.run();
        AttendanceSessionServiceTest.run();
        TestSupport.finish();
    }
}
