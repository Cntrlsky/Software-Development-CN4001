package SRC.Storage;

import SRC.Model.AttendanceRecord;
import SRC.Model.Status;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores attendance records in a csv file. Columns: id,studentId,sessionId,date,status
 * The date is stored as text like 2026-11-27, the status as PRESENT, ABSENT or LATE.
 */
public class CsvAttendanceRepository extends CsvRepository<AttendanceRecord> implements AttendanceRepository {

    private static final String[] HEADER = {"id", "studentId", "sessionId", "date", "status"};

    public CsvAttendanceRepository(String path) {
        super(path, HEADER);
    }

    @Override
    protected int idOf(AttendanceRecord record) {
        return record.getRecordId();
    }

    @Override
    protected AttendanceRecord withId(AttendanceRecord record, int newId) {
        return record.withId(newId);
    }

    @Override
    protected AttendanceRecord fromRow(String[] row) {
        int id = CsvFile.parseInt(row[0], fileName() + " column id");
        int studentId = CsvFile.parseInt(row[1], fileName() + " column studentId");
        int sessionId = CsvFile.parseInt(row[2], fileName() + " column sessionId");
        LocalDate date;
        try {
            date = LocalDate.parse(row[3].trim());
        } catch (DateTimeParseException e) {
            throw new IllegalStateException(fileName() + ": '" + row[3] + "' is not a date like 2026-11-27 (record " + id + ")");
        }
        Status status;
        try {
            status = Status.valueOf(row[4].trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException(fileName() + ": '" + row[4] + "' is not a valid status (record " + id + ")");
        }
        return new AttendanceRecord(id, studentId, sessionId, date, status);
    }

    @Override
    protected String[] toRow(AttendanceRecord record) {
        return new String[] {String.valueOf(record.getRecordId()), String.valueOf(record.getStudentId()),
                String.valueOf(record.getSessionId()), record.getDate().toString(), record.getStatus().name()};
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
        return new ArrayList<>(loadAll());
    }

    @Override
    public List<AttendanceRecord> findBySessionId(int sessionId) {
        List<AttendanceRecord> result = new ArrayList<>();
        for (AttendanceRecord record : loadAll()) {
            if (record.getSessionId() == sessionId) {
                result.add(record);
            }
        }
        return result;
    }

    @Override
    public List<AttendanceRecord> findBySessionAndDate(int sessionId, LocalDate date) {
        List<AttendanceRecord> result = new ArrayList<>();
        for (AttendanceRecord record : loadAll()) {
            if (record.getSessionId() == sessionId && record.getDate().equals(date)) {
                result.add(record);
            }
        }
        return result;
    }

    @Override
    public List<AttendanceRecord> findByStudentId(int studentId) {
        List<AttendanceRecord> result = new ArrayList<>();
        for (AttendanceRecord record : loadAll()) {
            if (record.getStudentId() == studentId) {
                result.add(record);
            }
        }
        return result;
    }
}
