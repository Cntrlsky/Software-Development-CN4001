package SRC.Storage;

import SRC.Model.ClassSession;
import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores sessions in a csv file. Columns: id,classId,teacherId,dayOfWeek,period
 * The day is stored as its English name in capitals, for example MONDAY.
 */
public class CsvSessionRepository extends CsvRepository<ClassSession> implements SessionRepository {

    private static final String[] HEADER = {"id", "classId", "teacherId", "dayOfWeek", "period"};

    public CsvSessionRepository(String path) {
        super(path, HEADER);
    }

    @Override
    protected int idOf(ClassSession session) {
        return session.getSessionId();
    }

    @Override
    protected ClassSession withId(ClassSession session, int newId) {
        return session.withId(newId);
    }

    @Override
    protected ClassSession fromRow(String[] row) {
        int id = CsvFile.parseInt(row[0], fileName() + " column id");
        int classId = CsvFile.parseInt(row[1], fileName() + " column classId");
        int teacherId = CsvFile.parseInt(row[2], fileName() + " column teacherId");
        int period = CsvFile.parseInt(row[4], fileName() + " column period");
        DayOfWeek day;
        try {
            day = DayOfWeek.valueOf(row[3].trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(fileName() + ": '" + row[3] + "' is not a day of the week (session " + id + ")");
        }
        return new ClassSession(id, classId, teacherId, day, period);
    }

    @Override
    protected String[] toRow(ClassSession session) {
        return new String[] {String.valueOf(session.getSessionId()), String.valueOf(session.getClassId()),
                String.valueOf(session.getTeacherId()), session.getDayOfWeek().name(),
                String.valueOf(session.getPeriod())};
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
        return new ArrayList<>(loadAll());
    }

    @Override
    public List<ClassSession> findByTeacherId(int teacherId) {
        List<ClassSession> result = new ArrayList<>();
        for (ClassSession session : loadAll()) {
            if (session.getTeacherId() == teacherId) {
                result.add(session);
            }
        }
        return result;
    }

    @Override
    public List<ClassSession> findByClassId(int classId) {
        List<ClassSession> result = new ArrayList<>();
        for (ClassSession session : loadAll()) {
            if (session.getClassId() == classId) {
                result.add(session);
            }
        }
        return result;
    }
}
