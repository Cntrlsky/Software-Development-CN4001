package SRC.Storage;

import SRC.Model.AttendanceRecord;
import java.time.LocalDate;
import java.util.List;

/**
 * Storage for attendance records. Same save(...) rules as UserRepository (id 0 = new).
 * This used to be an empty class; it is now an interface so CsvAttendanceRepository
 * and the in-memory test version can both be used in its place.
 */
public interface AttendanceRepository {

    AttendanceRecord save(AttendanceRecord record);

    /** @return the record, or null if there is none with this id */
    AttendanceRecord findById(int id);

    List<AttendanceRecord> findAll();

    List<AttendanceRecord> findBySessionId(int sessionId);

    List<AttendanceRecord> findBySessionAndDate(int sessionId, LocalDate date);

    List<AttendanceRecord> findByStudentId(int studentId);
}
