package Test;

import SRC.Model.User;
import SRC.Storage.UserRepository;
import java.util.List;

/** A UserRepository that keeps users in memory. Used only by tests. */
public class InMemoryUserRepository extends InMemoryStore<User> implements UserRepository {

    @Override
    protected int idOf(User user) {
        return user.getId();
    }

    @Override
    protected User withId(User user, int newId) {
        return user.withId(newId);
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
        for (User user : allItems()) {
            if (user.getUsername().equalsIgnoreCase(username)) {
                return user;
            }
        }
        return null;
    }

    @Override
    public List<User> findAll() {
        return allItems();
    }
}
