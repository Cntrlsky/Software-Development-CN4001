package Test;

import SRC.Model.Student;
import SRC.Storage.StudentRepository;
import java.util.ArrayList;
import java.util.List;

/** A StudentRepository that keeps students in memory. Used only by tests. */
public class InMemoryStudentRepository extends InMemoryStore<Student> implements StudentRepository {

    @Override
    protected int idOf(Student student) {
        return student.getStudentId();
    }

    @Override
    protected Student withId(Student student, int newId) {
        return student.withId(newId);
    }

    @Override
    public Student save(Student student) {
        return saveItem(student);
    }

    @Override
    public Student findById(int id) {
        return findItemById(id);
    }

    @Override
    public List<Student> findAll() {
        return allItems();
    }

    @Override
    public List<Student> findByClassId(int classId) {
        List<Student> result = new ArrayList<>();
        for (Student student : allItems()) {
            if (student.getClassId() == classId) {
                result.add(student);
            }
        }
        return result;
    }
}
