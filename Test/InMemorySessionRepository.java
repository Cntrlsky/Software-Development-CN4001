package Test;

import SRC.Model.ClassSession;
import SRC.Storage.SessionRepository;
import java.util.ArrayList;
import java.util.List;

/** A SessionRepository that keeps sessions in memory. Used only by tests. */
public class InMemorySessionRepository extends InMemoryStore<ClassSession> implements SessionRepository {

    @Override
    protected int idOf(ClassSession session) {
        return session.getSessionId();
    }

    @Override
    protected ClassSession withId(ClassSession session, int newId) {
        return session.withId(newId);
    }

    @Override
    public ClassSession save(ClassSession session) {
        return saveItem(session);
    }

    @Override
    public ClassSession findById(int id) {
        return findItemById(id);
    }

    @Override
    public List<ClassSession> findAll() {
        return allItems();
    }

    @Override
    public List<ClassSession> findByTeacherId(int teacherId) {
        List<ClassSession> result = new ArrayList<>();
        for (ClassSession session : allItems()) {
            if (session.getTeacherId() == teacherId) {
                result.add(session);
            }
        }
        return result;
    }

    @Override
    public List<ClassSession> findByClassId(int classId) {
        List<ClassSession> result = new ArrayList<>();
        for (ClassSession session : allItems()) {
            if (session.getClassId() == classId) {
                result.add(session);
            }
        }
        return result;
    }
}
