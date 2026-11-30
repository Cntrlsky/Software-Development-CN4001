package SRC.Model;

/**
 * A student. In this project a student belongs to exactly one class (classId).
 * Immutable: the fields are final. withId(...) returns a copy with a new id.
 */
public class Student {

    private final int studentId; // 0 means "not saved yet"
    private final String name;
    private final int classId;   // id of the ClassGroup this student is in

    public Student(int studentId, String name, int classId) {
        this.studentId = studentId;
        this.name = name;
        this.classId = classId;
    }

    public int getStudentId() {
        return studentId;
    }

    public String getName() {
        return name;
    }

    public int getClassId() {
        return classId;
    }

    public Student withId(int newId) {
        return new Student(newId, name, classId);
    }

    @Override
    public String toString() {
        return name;
    }
}
