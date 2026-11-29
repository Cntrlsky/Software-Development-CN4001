package SRC.Storage;

import SRC.Model.ClassGroup;
import java.util.List;

/** Storage for classes. Same save(...) rules as UserRepository (id 0 = new). */
public interface ClassRepository {

    ClassGroup save(ClassGroup classGroup);

    /** @return the class, or null if there is none with this id */
    ClassGroup findById(int id);

    List<ClassGroup> findAll();
}
