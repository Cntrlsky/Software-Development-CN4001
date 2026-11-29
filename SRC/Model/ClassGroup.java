package SRC.Model;

/**
 * A group of students that is taught together, for example "Year 5A".
 * (It is called ClassGroup because "Class" is already a Java keyword/type.)
 */
public class ClassGroup {

    private final int classId; // 0 means "not saved yet"
    private final String name;

    public ClassGroup(int classId, String name) {
        this.classId = classId;
        this.name = name;
    }

    public int getClassId() {
        return classId;
    }

    public String getName() {
        return name;
    }

    public ClassGroup withId(int newId) {
        return new ClassGroup(newId, name);
    }

    @Override
    public String toString() {
        return name;
    }
}
