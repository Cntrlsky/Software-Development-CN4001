package SRC.Storage;

import SRC.Model.User;
import java.util.List;

/**
 * A repository is "the place where objects are stored". Services only talk to this
 * INTERFACE, never to a csv file directly, so storage could be swapped (for example
 * for a database, or for the in-memory version the tests use) without touching the rules.
 *
 * save(...): a user with id 0 is NEW. The repository gives it the next free id
 * (highest existing id + 1, starting at 1) and returns a copy carrying that id.
 * A user with a non-zero id REPLACES the stored user with that id
 * (IllegalArgumentException if no such user exists).
 */
public interface UserRepository {

    User save(User user);

    /** @return the user, or null if there is none with this id */
    User findById(int id);

    /** Case-insensitive: "Admin" finds "admin". @return the user, or null */
    User findByUsername(String username);

    List<User> findAll();
}
