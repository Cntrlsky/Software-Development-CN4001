package Test;

import SRC.Model.AttendanceRecord;
import SRC.Storage.AttendanceRepository;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** An AttendanceRepository that keeps records in memory. Used only by tests. */
public class InMemoryAttendanceRepository extends InMemoryStore<AttendanceRecord> implements AttendanceRepository {

    @Override
    protected int idOf(AttendanceRecord record) {
        return record.getRecordId();
    }

    @Override
    protected AttendanceRecord withId(AttendanceRecord record, int newId) {
        return record.withId(newId);
    }

    @Override
    public AttendanceRecord save(AttendanceRecord record) {
        return saveItem(record);
    }

    @Override
    public AttendanceRecord findById(int id) {
        return findItemById(id);
    }

    @Override
    public List<AttendanceRecord> findAll() {
        return allItems();
    }

    @Override
    public List<AttendanceRecord> findBySessionId(int sessionId) {
        List<AttendanceRecord> result = new ArrayList<>();
        for (AttendanceRecord record : allItems()) {
            if (record.getSessionId() == sessionId) {
                result.add(record);
            }
        }
        return result;
    }

    @Override
    public List<AttendanceRecord> findBySessionAndDate(int sessionId, LocalDate date) {
        List<AttendanceRecord> result = new ArrayList<>();
        for (AttendanceRecord record : allItems()) {
            if (record.getSessionId() == sessionId && record.getDate().equals(date)) {
                result.add(record);
            }
        }
        return result;
    }

    @Override
    public List<AttendanceRecord> findByStudentId(int studentId) {
        List<AttendanceRecord> result = new ArrayList<>();
        for (AttendanceRecord record : allItems()) {
            if (record.getStudentId() == studentId) {
                result.add(record);
            }
        }
        return result;
    }
}
