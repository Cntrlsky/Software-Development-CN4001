package SRC.Storage;

import SRC.Model.ClassSession;
import java.util.List;

/** Storage for sessions. Same save(...) rules as UserRepository (id 0 = new). */
public interface SessionRepository {

    ClassSession save(ClassSession session);

    /** @return the session, or null if there is none with this id */
    ClassSession findById(int id);

    List<ClassSession> findAll();

    List<ClassSession> findByTeacherId(int teacherId);

    List<ClassSession> findByClassId(int classId);
}
