package SRC.Model;

import java.time.DayOfWeek;
import java.util.Objects;

/**
 * A session is one regular lesson: "teacher T teaches class C on this weekday in this period".
 *
 * The day and period are stored so they can be SHOWN, but the program does not
 * check them: a teacher may open any of their own sessions at any time on any day.
 * (The only rule is that a teacher can only open their OWN sessions.)
 */
public class ClassSession {

    private final int sessionId;      // 0 means "not saved yet"
    private final int classId;        // which ClassGroup is taught
    private final int teacherId;      // which teacher teaches it
    private final DayOfWeek dayOfWeek;
    private final int period;         // lesson number in the school day (1, 2, 3, ...)

    public ClassSession(int sessionId, int classId, int teacherId, DayOfWeek dayOfWeek, int period) {
        this.sessionId = sessionId;
        this.classId = classId;
        this.teacherId = teacherId;
        this.dayOfWeek = Objects.requireNonNull(dayOfWeek, "dayOfWeek");
        this.period = period;
    }

    public int getSessionId() {
        return sessionId;
    }

    public int getClassId() {
        return classId;
    }

    public int getTeacherId() {
        return teacherId;
    }

    public DayOfWeek getDayOfWeek() {
        return dayOfWeek;
    }

    public int getPeriod() {
        return period;
    }

    public ClassSession withId(int newId) {
        return new ClassSession(newId, classId, teacherId, dayOfWeek, period);
    }

    @Override
    public String toString() {
        return "Session #" + sessionId + " (" + dayOfWeek + ", period " + period + ")";
    }
}
