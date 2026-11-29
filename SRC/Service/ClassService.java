package SRC.Service;

import SRC.Model.Action;
import SRC.Model.ClassGroup;
import SRC.Model.ClassSession;
import SRC.Model.Role;
import SRC.Model.User;
import SRC.Storage.ClassRepository;
import SRC.Storage.SessionRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * ClassService: creating and looking up classes (groups of students such as "Year 5A").
 *
 * Rules:
 *  - Only an admin can create a class (Action.CREATE_CLASS).
 *  - An admin can see every class. A teacher can see only their OWN classes, meaning the
 *    classes in which that teacher has at least one session.
 *
 * Every public method starts with auth.require(...). That call throws a SecurityException
 * when nobody is logged in or the user's role is not allowed to do the action.
 * (The old enrolStudent method was removed: createStudent already puts a student in a class.)
 */
public class ClassService {

    private static final int MAX_NAME_LENGTH = 50;

    private final ClassRepository classes;
    private final SessionRepository sessions;
    private final AuthService auth;

    public ClassService(ClassRepository classes, SessionRepository sessions, AuthService auth) {
        this.classes = classes;
        this.sessions = sessions;
        this.auth = auth;
    }

    /** Creates a class. The name must be unique (upper/lower case is ignored). */
    public ClassGroup createClass(String name) {
        auth.require(Action.CREATE_CLASS);
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Class name is required");
        }
        String clean = name.trim();
        if (clean.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Class name is too long (maximum " + MAX_NAME_LENGTH + " characters)");
        }
        for (ClassGroup existing : classes.findAll()) {
            if (existing.getName().equalsIgnoreCase(clean)) {
                throw new IllegalStateException("A class called '" + existing.getName() + "' already exists");
            }
        }
        return classes.save(new ClassGroup(0, clean));
    }

    /**
     * @return the class, or null if it does not exist
     * @throws SecurityException if a teacher asks for a class that is not theirs
     */
    public ClassGroup getClassGroup(int classId) {
        auth.require(Action.VIEW_CLASS_RECORDS);
        ClassGroup found = classes.findById(classId);
        if (found == null) {
            return null;
        }
        if (!mayAccessClass(classId)) {
            throw new SecurityException("You can only view your own classes");
        }
        return found;
    }

    /** Admin: every class. Teacher: only their own classes. */
    public List<ClassGroup> getAllClasses() {
        auth.require(Action.VIEW_CLASS_RECORDS);
        List<ClassGroup> result = new ArrayList<>();
        for (ClassGroup classGroup : classes.findAll()) {
            if (mayAccessClass(classGroup.getClassId())) {
                result.add(classGroup);
            }
        }
        return result;
    }

    /**
     * The classes in which this teacher has a session, without duplicates, ordered by class id.
     * A teacher may only ask about themselves; an admin may ask about any teacher.
     */
    public List<ClassGroup> getClassesForTeacher(int teacherId) {
        auth.require(Action.VIEW_CLASS_RECORDS);
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.TEACHER && current.getId() != teacherId) {
            throw new SecurityException("You can only view your own classes");
        }
        List<ClassGroup> result = new ArrayList<>();
        for (int classId : classIdsOfTeacher(teacherId)) {
            ClassGroup found = classes.findById(classId);
            if (found != null) {
                result.add(found);
            }
        }
        return result;
    }

    // ------------------------------------------------------------------ private helpers

    /** The ids of the classes a teacher teaches. A TreeSet has no duplicates and keeps ids sorted. */
    private Set<Integer> classIdsOfTeacher(int teacherId) {
        Set<Integer> ids = new TreeSet<>();
        for (ClassSession session : sessions.findByTeacherId(teacherId)) {
            ids.add(session.getClassId());
        }
        return ids;
    }

    /** Admin: always true. Teacher: true only if the class is one of theirs. */
    private boolean mayAccessClass(int classId) {
        User current = auth.getCurrentUser();
        if (current.getRole() == Role.ADMIN) {
            return true;
        }
        return classIdsOfTeacher(current.getId()).contains(classId);
    }
}
