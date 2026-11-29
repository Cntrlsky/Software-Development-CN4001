package Test;

/**
 * TestSupport: a tiny replacement for a testing library such as JUnit, so the project needs no
 * extra downloads. Every test calls check / assertEquals / assertThrows, which print PASS or FAIL
 * and remember the totals. RunAllTests calls finish() at the end to print the summary.
 */
public class TestSupport {

    private static int passed = 0;
    private static int failed = 0;

    /** Prints a heading so the output is easy to read. */
    public static void section(String title) {
        System.out.println();
        System.out.println("== " + title + " ==");
    }

    /** Passes when the condition is true. */
    public static void check(boolean condition, String message) {
        if (condition) {
            passed++;
            System.out.println("  PASS: " + message);
        } else {
            failed++;
            System.out.println("  FAIL: " + message);
        }
    }

    /** Passes when both values are equal (null equals null). */
    public static void assertEquals(Object expected, Object actual, String message) {
        boolean same = (expected == null) ? (actual == null) : expected.equals(actual);
        if (same) {
            passed++;
            System.out.println("  PASS: " + message);
        } else {
            failed++;
            System.out.println("  FAIL: " + message + "  (expected: " + expected + ", actual: " + actual + ")");
        }
    }

    /**
     * Passes when running the action throws an exception of the given type
     * (or a subclass of it, for example SecurityException).
     */
    public static void assertThrows(Class<? extends Throwable> type, Runnable action, String message) {
        try {
            action.run();
        } catch (Throwable thrown) {
            if (type.isInstance(thrown)) {
                passed++;
                System.out.println("  PASS: " + message);
            } else {
                failed++;
                System.out.println("  FAIL: " + message + "  (expected " + type.getSimpleName()
                        + " but got " + thrown.getClass().getSimpleName() + ": " + thrown.getMessage() + ")");
            }
            return;
        }
        failed++;
        System.out.println("  FAIL: " + message + "  (expected " + type.getSimpleName() + " but nothing was thrown)");
    }

    /** Prints the totals and ends the program with exit code 1 if anything failed. */
    public static void finish() {
        System.out.println();
        System.out.println("Passed: " + passed + "   Failed: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }
}
