package SRC.Service;

import SRC.Model.Action;
import SRC.Model.AttendanceRecord;
import SRC.Model.ClassSession;
import SRC.Model.Role;
import SRC.Model.Status;
import SRC.Model.Student;
import SRC.Model.User;
import SRC.Storage.AttendanceRepository;
import SRC.Storage.SessionRepository;
import SRC.Storage.StudentRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * AttendanceService: taking attendance and reading attendance records.
 *
 * The rules (each one is enforced below and covered by a test):
 *  - Attendance is taken for ONE session on ONE date, for the WHOLE class at once.
 *  - Only the session's own teacher may take it (an admin may too).
 *  - The date must be today.
 *  - A session can be marked only once per date, and records cannot be edited afterwards.
 *  - Every student of the class must get a status (PRESENT, ABSENT or LATE), and nobody else.
 *  - A teacher can only read records of their OWN classes.
 *
 * Every public method starts with auth.require(...), which throws a SecurityException when nobody
 * is logged in or the role is not allowed to do the action.
 */
public class AttendanceService {

    private final AttendanceRepository records;
    private final SessionRepository sessions;
    private final StudentRepository students;
    private final AuthService auth;

    public AttendanceService(AttendanceRepository records, SessionRepository sessions,
                             StudentRepository students, AuthService auth) {
        this.records = records;
        this.sessions = sessions;
        this.students = students;
        this.auth = auth;
    }

    /**
     * Saves attendance for a whole class.
     *
     * @param teacherId the teacher who owns the session
     * @param sessionId the session being marked
     * @param date      must be today
     * @param marks     student id -> status, with exactly one entry for every student in the class
     */
    public void markAttendance(int teacherId, int sessionId, LocalDate date, Map<Integer, Status> marks) {
        auth.require(Action.MARK_ATTENDANCE);

        ClassSession session = sessions.findById(sessionId);
        if (session == null) {
            throw new IllegalArgumentException("That session does not exist");
        }

        // Ownership: the teacherId given must be the session's teacher, and a logged-in teacher
        // must be that same person. (An admin may mark any session, but must give its teacher's id.)
        User current = auth.getCurrentUser();
        if (session.getTeacherId() != teacherId) {
            throw new SecurityException("That session belongs to another teacher");
        }
        if (current.getRole() == Role.TEACHER && current.getId() != teacherId) {
            throw new SecurityException("You can only take attendance for your own sessions");
        }

        if (date == null || !date.equals(LocalDate.now())) {
            throw new IllegalArgumentException("Attendance can only be taken for today");
        }
        if (!records.findBySessionAndDate(sessionId, date).isEmpty()) {
            throw new IllegalStateException("Attendance for this session was already taken on " + date);
        }

        // Check the marks BEFORE saving anything, so a mistake never leaves half the class saved.
        List<Student> classStudents = students.findByClassId(session.getClassId());
        if (classStudents.isEmpty()) {
            throw new IllegalArgumentException("This class has no students");
        }
        if (marks == null) {
            throw new IllegalArgumentException("Attendance marks are required");
        }
        Set<Integer> expectedIds = new HashSet<>();
        for (Student student : classStudents) {
            expectedIds.add(student.getStudentId());
        }
        for (Integer markedId : marks.keySet()) {
            if (!expectedIds.contains(markedId)) {
                throw new IllegalArgumentException("Student " + markedId + " is not in this class");
            }
        }
        for (Student student : classStudents) {
            if (marks.get(student.getStudentId()) == null) {
                throw new IllegalArgumentException("Every student needs a status (missing: " + student.getName() + ")");
            }
        }

        // All checks passed: save one record per student, in student id order.
        List<Student> ordered = new ArrayList<>(classStudents);
        ordered.sort(Comparator.comparingInt(Student::getStudentId));
        for (Student student : ordered) {
            records.save(new AttendanceRecord(0, student.getStudentId(), sessionId, date,
                    marks.get(student.getStudentId())));
        }
    }

    /**
     * @return true if attendance was already taken for this session on this date
     * @throws SecurityException if a teacher asks about somebody else's session
     */
    public boolean isAlreadyMarked(int sessionId, LocalDate date) {
        auth.require(Action.MARK_ATTENDANCE);
        ClassSession session = sessions.findById(sessionId);
        if (session == null) {
            return false;
        }
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.TEACHER && session.getTeacherId() != current.getId()) {
            throw new SecurityException("You can only check your own sessions");
        }
        return !records.findBySessionAndDate(sessionId, date).isEmpty();
    }

    /**
     * All records for a class (every session of that class), oldest date first.
     * An unknown class gives an empty list.
     * @throws SecurityException if a teacher asks about a class that is not theirs
     */
    public List<AttendanceRecord> getRecordsForClass(int classId) {
        auth.require(Action.VIEW_CLASS_RECORDS);
        if (!mayAccessClass(classId)) {
            throw new SecurityException("You can only view records of your own classes");
        }
        List<AttendanceRecord> result = new ArrayList<>();
        for (ClassSession session : sessions.findByClassId(classId)) {
            result.addAll(records.findBySessionId(session.getSessionId()));
        }
        result.sort(Comparator.comparing(AttendanceRecord::getDate)
                .thenComparingInt(AttendanceRecord::getSessionId)
                .thenComparingInt(AttendanceRecord::getStudentId));
        return result;
    }

    /**
     * All records of one student, oldest date first. An unknown student gives an empty list.
     * @throws SecurityException if a teacher asks about a student who is not in one of their classes
     */
    public List<AttendanceRecord> getRecordsForStudent(int studentId) {
        auth.require(Action.VIEW_STUDENT_RECORDS);
        Student student = students.findById(studentId);
        if (student == null) {
            return new ArrayList<>();
        }
        if (!mayAccessClass(student.getClassId())) {
            throw new SecurityException("You can only view records of students in your own classes");
        }
        List<AttendanceRecord> result = new ArrayList<>(records.findByStudentId(studentId));
        result.sort(Comparator.comparing(AttendanceRecord::getDate)
                .thenComparingInt(AttendanceRecord::getSessionId));
        return result;
    }

    // ------------------------------------------------------------------ private helper

    /** Admin: always true. Teacher: true only if they have a session in that class. */
    private boolean mayAccessClass(int classId) {
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.ADMIN) {
            return true;
        }
        for (ClassSession session : sessions.findByTeacherId(current.getId())) {
            if (session.getClassId() == classId) {
                return true;
            }
        }
        return false;
    }
}
