package SRC.Storage;

import SRC.Model.ClassGroup;
import java.util.ArrayList;
import java.util.List;

/** Stores classes in a csv file. Columns: id,name */
public class CsvClassRepository extends CsvRepository<ClassGroup> implements ClassRepository {

    private static final String[] HEADER = {"id", "name"};

    public CsvClassRepository(String path) {
        super(path, HEADER);
    }

    @Override
    protected int idOf(ClassGroup classGroup) {
        return classGroup.getClassId();
    }

    @Override
    protected ClassGroup withId(ClassGroup classGroup, int newId) {
        return classGroup.withId(newId);
    }

    @Override
    protected ClassGroup fromRow(String[] row) {
        int id = CsvFile.parseInt(row[0], fileName() + " column id");
        return new ClassGroup(id, row[1]);
    }

    @Override
    protected String[] toRow(ClassGroup classGroup) {
        return new String[] {String.valueOf(classGroup.getClassId()), classGroup.getName()};
    }

    @Override
    public ClassGroup save(ClassGroup classGroup) {
        return saveItem(classGroup);
    }

    @Override
    public ClassGroup findById(int id) {
        return findItemById(id);
    }

    @Override
    public List<ClassGroup> findAll() {
        return new ArrayList<>(loadAll());
    }
}
