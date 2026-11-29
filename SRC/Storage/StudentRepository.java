package SRC.Storage;

import SRC.Model.Student;
import java.util.List;

/** Storage for students. Same save(...) rules as UserRepository (id 0 = new). */
public interface StudentRepository {

    Student save(Student student);

    /** @return the student, or null if there is none with this id */
    Student findById(int id);

    List<Student> findAll();

    List<Student> findByClassId(int classId);
}
