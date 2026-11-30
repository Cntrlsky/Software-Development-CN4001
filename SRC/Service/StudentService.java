package SRC.Service;

import SRC.Model.Action;
import SRC.Model.ClassSession;
import SRC.Model.Role;
import SRC.Model.Student;
import SRC.Model.User;
import SRC.Storage.ClassRepository;
import SRC.Storage.SessionRepository;
import SRC.Storage.StudentRepository;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * StudentService: creating students and looking them up.
 *
 * Rules:
 *  - Only an admin can create a student (Action.CREATE_STUDENT). The new student is put in a class
 *    at creation time, and the class must already exist.
 *  - An admin can see every student. A teacher can see only students of their OWN classes
 *    (classes in which that teacher has a session).
 *
 * Every public method starts with auth.require(...), which throws a SecurityException when
 * nobody is logged in or the role is not allowed to do the action.
 */
public class StudentService {

    private static final int MAX_NAME_LENGTH = 100;

    private final StudentRepository students;
    private final ClassRepository classes;
    private final SessionRepository sessions;
    private final AuthService auth;

    public StudentService(StudentRepository students, ClassRepository classes,
                          SessionRepository sessions, AuthService auth) {
        this.students = students;
        this.classes = classes;
        this.sessions = sessions;
        this.auth = auth;
    }

    /** Creates a student in an existing class. */
    public Student createStudent(String name, int classId) {
        auth.require(Action.CREATE_STUDENT);
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Student name is required");
        }
        String clean = name.trim();
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Student name is too long (maximum " + MAX_NAME_LENGTH + " characters)");
        }
        if (classes.findById(classId) == null) {
            throw new IllegalArgumentException("That class does not exist");
        }
        return students.save(new Student(0, clean, classId));
    }

    /**
     * @return the student, or null if they do not exist
     * @throws SecurityException if a teacher asks for a student who is not in one of their classes
     */
    public Student getStudent(int studentId) {
        auth.require(Action.VIEW_STUDENT_RECORDS);
        Student found = students.findById(studentId);
        if (found == null) {
            return null;
        }
        if (!mayAccessClass(found.getClassId())) {
            throw new SecurityException("You can only view students of your own classes");
        }
        return found;
    }

    /**
     * The students of one class.
     * @throws SecurityException if a teacher asks about a class that is not theirs
     */
    public List<Student> getStudentsInClass(int classId) {
        auth.require(Action.VIEW_STUDENT_RECORDS);
        if (!mayAccessClass(classId)) {
            throw new SecurityException("You can only view students of your own classes");
        }
        return students.findByClassId(classId);
    }

    /** Admin: every student. Teacher: only students of their own classes. */
    public List<Student> getAllStudents() {
        auth.require(Action.VIEW_STUDENT_RECORDS);
        List<Student> result = new ArrayList<>();
        for (Student student : students.findAll()) {
            if (mayAccessClass(student.getClassId())) {
                result.add(student);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ private helper

    /** Admin: always true. Teacher: true only if they have a session in that class. */
    private boolean mayAccessClass(int classId) {
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.ADMIN) {
            return true;
        }
        Set<Integer> ownClassIds = new HashSet<>();
        for (ClassSession session : sessions.findByTeacherId(current.getId())) {
            ownClassIds.add(session.getClassId());
        }
        return ownClassIds.contains(classId);
    }
}
