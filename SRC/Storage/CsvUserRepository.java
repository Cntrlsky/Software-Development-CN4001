package SRC.Storage;

import SRC.Model.Admin;
import SRC.Model.Role;
import SRC.Model.Teacher;
import SRC.Model.User;
import java.util.ArrayList;
import java.util.List;

/**
 * Stores users in a csv file. Columns: id,name,username,passwordHash,role
 * The "role" column (ADMIN or TEACHER) decides whether a row becomes an Admin or a Teacher.
 */
public class CsvUserRepository extends CsvRepository<User> implements UserRepository {

    private static final String[] HEADER = {"id", "name", "username", "passwordHash", "role"};

    public CsvUserRepository(String path) {
        super(path, HEADER);
    }

    @Override
    protected int idOf(User user) {
        return user.getId();
    }

    @Override
    protected User withId(User user, int newId) {
        return user.withId(newId);
    }

    @Override
    protected User fromRow(String[] row) {
        int id = CsvFile.parseInt(row[0], fileName() + " column id");
        String roleText = row[4].trim();
        if (roleText.equals(Role.ADMIN.name())) {
            return new Admin(id, row[1], row[2], row[3]);
        }
        if (roleText.equals(Role.TEACHER.name())) {
            return new Teacher(id, row[1], row[2], row[3]);
        }
        throw new IllegalStateException(fileName() + ": unknown role '" + roleText + "' for user " + id);
    }

    @Override
    protected String[] toRow(User user) {
        return new String[] {String.valueOf(user.getId()), user.getName(), user.getUsername(),
                user.getPasswordHash(), user.getRole().name()};
    }

    @Override
    public User save(User user) {
        return saveItem(user);
    }

    @Override
    public User findById(int id) {
        return findItemById(id);
    }

    @Override
    public User findByUsername(String username) {
        if (username == null) {
            return null;
        }
        for (User user : loadAll()) {
            if (user.getUsername().equalsIgnoreCase(username)) {
                return user;
            }
        }
        return null;
    }

    @Override
    public List<User> findAll() {
        return new ArrayList<>(loadAll());
    }
}
