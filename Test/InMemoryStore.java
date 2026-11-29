package Test;

import java.util.ArrayList;
import java.util.List;

/**
 * InMemoryStore<T> is the shared logic of the "fake" repositories used by the tests.
 * They keep their data in a normal list instead of a csv file, so tests run fast and
 * leave nothing on disk. They follow the same save(...) rules as the real csv repositories
 * (id 0 = new item gets highest id + 1; a non-zero id replaces that item).
 */
abstract class InMemoryStore<T> {

    private final List<T> items = new ArrayList<>();

    protected abstract int idOf(T item);

    protected abstract T withId(T item, int newId);

    protected T saveItem(T item) {
        if (idOf(item) == 0) {
            int highest = 0;
            for (T existing : items) {
                highest = Math.max(highest, idOf(existing));
            }
            T saved = withId(item, highest + 1);
            items.add(saved);
            return saved;
        }
        for (int i = 0; i < items.size(); i++) {
            if (idOf(items.get(i)) == idOf(item)) {
                items.set(i, item);
                return item;
            }
        }
        throw new IllegalArgumentException("Nothing with id " + idOf(item) + " exists, so it cannot be updated");
    }

    protected T findItemById(int id) {
        for (T item : items) {
            if (idOf(item) == id) {
                return item;
            }
        }
        return null;
    }

    /** A copy of the list, so callers cannot change the stored data by accident. */
    protected List<T> allItems() {
        return new ArrayList<>(items);
    }
}
