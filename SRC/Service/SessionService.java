package SRC.Service;

import SRC.Model.Action;
import SRC.Model.ClassSession;
import SRC.Model.Role;
import SRC.Model.User;
import SRC.Storage.ClassRepository;
import SRC.Storage.SessionRepository;
import SRC.Storage.UserRepository;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * SessionService: creating sessions and looking them up.
 *
 * A session is one regular lesson: "teacher T teaches class C on a weekday in a given period".
 * The day and period are stored for display only. They are NOT used to block anyone: a teacher
 * may open any of their own sessions at any time on any day. The one rule is ownership: a teacher
 * can only see and open their OWN sessions.
 *
 * Every public method starts with auth.require(...), which throws a SecurityException when nobody
 * is logged in or the role is not allowed to do the action.
 */
public class SessionService {

    /** The lowest and highest lesson number we accept. */
    public static final int MIN_PERIOD = 1;
    public static final int MAX_PERIOD = 10;

    private final SessionRepository sessions;
    private final ClassRepository classes;
    private final UserRepository users;
    private final AuthService auth;

    public SessionService(SessionRepository sessions, ClassRepository classes,
                          UserRepository users, AuthService auth) {
        this.sessions = sessions;
        this.classes = classes;
        this.users = users;
        this.auth = auth;
    }

    /** Creates a session. Only an admin can (Action.CREATE_SESSION). */
    public ClassSession createSession(int classId, int teacherId, DayOfWeek day, int period) {
        auth.require(Action.CREATE_SESSION);
        if (classes.findById(classId) == null) {
            throw new IllegalArgumentException("That class does not exist");
        }
        User teacher = users.findById(teacherId);
        if (teacher == null || teacher.getRole() != Role.TEACHER) {
            throw new IllegalArgumentException("That teacher does not exist");
        }
        if (day == null) {
            throw new IllegalArgumentException("A day of the week is required");
        }
        if (period < MIN_PERIOD || period > MAX_PERIOD) {
            throw new IllegalArgumentException("Period must be between " + MIN_PERIOD + " and " + MAX_PERIOD);
        }
        return sessions.save(new ClassSession(0, classId, teacherId, day, period));
    }

    /**
     * @return the session, or null if it does not exist
     * @throws SecurityException if a teacher asks for somebody else's session
     */
    public ClassSession getSession(int sessionId) {
        auth.require(Action.MARK_ATTENDANCE);
        ClassSession found = sessions.findById(sessionId);
        if (found == null) {
            return null;
        }
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.TEACHER && found.getTeacherId() != current.getId()) {
            throw new SecurityException("You can only open your own sessions");
        }
        return found;
    }

    /**
     * A teacher's sessions, ordered by day of the week and then period.
     * The week starts on Sunday (the first school day in Egypt): Sunday, Monday, ... Saturday.
     * A teacher may only ask about themselves; an admin may ask about any teacher.
     */
    public List<ClassSession> getSessionsForTeacher(int teacherId) {
        auth.require(Action.MARK_ATTENDANCE);
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.TEACHER && current.getId() != teacherId) {
            throw new SecurityException("You can only view your own sessions");
        }
        List<ClassSession> result = new ArrayList<>(sessions.findByTeacherId(teacherId));
        // DayOfWeek.getValue() is 1 (Monday) to 7 (Sunday). "% 7" turns Sunday into 0, so Sunday sorts first.
        result.sort(Comparator.comparingInt((ClassSession s) -> s.getDayOfWeek().getValue() % 7)
                .thenComparingInt(ClassSession::getPeriod)
                .thenComparingInt(ClassSession::getSessionId));
        return result;
    }
}
