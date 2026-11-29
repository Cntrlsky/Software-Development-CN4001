package SRC.Model;

/**
 * A teacher. Teachers can only mark attendance and view records, and only for the
 * classes where they have a session (see AuthService.canDo and the services).
 */
public class Teacher extends User {

    public Teacher(int id, String name, String username, String passwordHash) {
        super(id, name, username, passwordHash, Role.TEACHER);
    }

    @Override
    public Teacher withId(int newId) {
        return new Teacher(newId, getName(), getUsername(), getPasswordHash());
    }
}
