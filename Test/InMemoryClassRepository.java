package Test;

import SRC.Model.ClassGroup;
import SRC.Storage.ClassRepository;
import java.util.List;

/** A ClassRepository that keeps classes in memory. Used only by tests. */
public class InMemoryClassRepository extends InMemoryStore<ClassGroup> implements ClassRepository {

    @Override
    protected int idOf(ClassGroup classGroup) {
        return classGroup.getClassId();
    }

    @Override
    protected ClassGroup withId(ClassGroup classGroup, int newId) {
        return classGroup.withId(newId);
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
        return allItems();
    }
}
