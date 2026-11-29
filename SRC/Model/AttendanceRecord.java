package SRC.Model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * One attendance entry: "this student, in this session, on this date, was PRESENT/ABSENT/LATE".
 * Taking attendance for a class of 25 students creates 25 of these.
 */
public class AttendanceRecord {

    private final int recordId;   // 0 means "not saved yet"
    private final int studentId;
    private final int sessionId;
    private final LocalDate date; // LocalDate = a date without a time, e.g. 2026-11-27
    private final Status status;

    public AttendanceRecord(int recordId, int studentId, int sessionId, LocalDate date, Status status) {
        this.recordId = recordId;
        this.studentId = studentId;
        this.sessionId = sessionId;
        this.date = Objects.requireNonNull(date, "date");
        this.status = Objects.requireNonNull(status, "status");
    }

    public int getRecordId() {
        return recordId;
    }

    public int getStudentId() {
        return studentId;
    }

    public int getSessionId() {
        return sessionId;
    }

    public LocalDate getDate() {
        return date;
    }

    public Status getStatus() {
        return status;
    }

    public AttendanceRecord withId(int newId) {
        return new AttendanceRecord(newId, studentId, sessionId, date, status);
    }

    @Override
    public String toString() {
        return "Record #" + recordId + " (student " + studentId + ", session " + sessionId
                + ", " + date + ", " + status + ")";
    }
}
