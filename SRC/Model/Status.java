package SRC.Model;

/**
 * The three things a teacher can record for a student.
 * An enum is a fixed list of allowed values, so a typo like "Prsent" cannot compile.
 */
public enum Status {
    PRESENT,
    ABSENT,
    LATE
}
