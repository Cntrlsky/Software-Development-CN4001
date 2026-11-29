package SRC.Storage;

import java.util.ArrayList;
import java.util.List;

/**
 * CsvRepository<T> holds the logic that EVERY csv repository shares, so it is written once.
 *
 * "<T>" is a generic type: it stands for the kind of object stored (User, Student, ...).
 * A concrete repository (for example CsvStudentRepository) extends this class and only
 * explains four small things about its own type: how to read its id, how to copy it
 * with a new id, how to turn a csv row into an object, and an object into a csv row.
 * This idea is called the "template method" pattern.
 *
 * The class is package-private (no "public"): only the repositories in SRC.Storage use it.
 */
abstract class CsvRepository<T> {

    private final CsvFile file;

    protected CsvRepository(String path, String[] header) {
        this.file = new CsvFile(path, header);
    }

    // --- the four things each concrete repository must provide ------------------------
    protected abstract int idOf(T item);

    protected abstract T withId(T item, int newId);

    /** Builds an object from one csv row. Throw IllegalStateException if the row is invalid. */
    protected abstract T fromRow(String[] row);

    protected abstract String[] toRow(T item);

    // --- shared behaviour ---------------------------------------------------------------

    /** The file name, for error messages. */
    protected String fileName() {
        return file.getPath();
    }

    /** Reads the whole file and converts every row into an object. */
    protected List<T> loadAll() {
        List<T> items = new ArrayList<>();
        for (String[] row : file.readAll()) {
            items.add(fromRow(row));
        }
        return items;
    }

    /**
     * The common save(...) logic:
     *  - id 0  -> insert as new, with id = highest existing id + 1 (first item gets 1)
     *  - id != 0 -> replace the stored item with that id (IllegalArgumentException if missing)
     * Returns the item as stored (so a new item comes back WITH its id).
     */
    protected T saveItem(T item) {
        List<T> all = loadAll();
        T saved;
        if (idOf(item) == 0) {
            int highest = 0;
            for (T existing : all) {
                highest = Math.max(highest, idOf(existing));
            }
            saved = withId(item, highest + 1);
            all.add(saved);
        } else {
            int index = -1;
            for (int i = 0; i < all.size(); i++) {
                if (idOf(all.get(i)) == idOf(item)) {
                    index = i;
                }
            }
            if (index < 0) {
                throw new IllegalArgumentException("Nothing with id " + idOf(item) + " exists, so it cannot be updated");
            }
            saved = item;
            all.set(index, saved);
        }

        List<String[]> rows = new ArrayList<>();
        for (T each : all) {
            rows.add(toRow(each));
        }
        file.writeAll(rows);
        return saved;
    }

    /** @return the item with this id, or null */
    protected T findItemById(int id) {
        for (T item : loadAll()) {
            if (idOf(item) == id) {
                return item;
            }
        }
        return null;
    }
}
