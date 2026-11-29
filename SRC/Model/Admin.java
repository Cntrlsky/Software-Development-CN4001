package SRC.Model;

/**
 * An administrator. Admins may do every Action (see AuthService.canDo).
 * "extends User" means an Admin IS a User: it inherits all of User's fields and
 * methods, and only has to say what makes it special (its role is always ADMIN).
 */
public class Admin extends User {

    public Admin(int id, String name, String username, String passwordHash) {
        super(id, name, username, passwordHash, Role.ADMIN);
    }

    @Override
    public Admin withId(int newId) {
        return new Admin(newId, getName(), getUsername(), getPasswordHash());
    }
}
