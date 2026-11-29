package SRC.Storage;

import SRC.Model.Student;
import java.util.ArrayList;
import java.util.List;

/** Stores students in a csv file. Columns: id,name,classId */
public class CsvStudentRepository extends CsvRepository<Student> implements StudentRepository {

    private static final String[] HEADER = {"id", "name", "classId"};

    public CsvStudentRepository(String path) {
        super(path, HEADER);
    }

    @Override
    protected int idOf(Student student) {
        return student.getStudentId();
    }

    @Override
    protected Student withId(Student student, int newId) {
        return student.withId(newId);
    }

    @Override
    protected Student fromRow(String[] row) {
        int id = CsvFile.parseInt(row[0], fileName() + " column id");
        int classId = CsvFile.parseInt(row[2], fileName() + " column classId");
        return new Student(id, row[1], classId);
    }

    @Override
    protected String[] toRow(Student student) {
        return new String[] {String.valueOf(student.getStudentId()), student.getName(),
                String.valueOf(student.getClassId())};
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
        return new ArrayList<>(loadAll());
    }

    @Override
    public List<Student> findByClassId(int classId) {
        List<Student> result = new ArrayList<>();
        for (Student student : loadAll()) {
            if (student.getClassId() == classId) {
                result.add(student);
            }
        }
        return result;
    }
}
