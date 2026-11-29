package SRC.Model;

/**
 * User is the shared parent (superclass) of Admin and Teacher.
 *
 * It is "abstract": you can never write new User(...), only new Admin(...) or
 * new Teacher(...). Everything both kinds of user have in common lives here once.
 *
 * Objects of this class are IMMUTABLE: the fields are final, so once a user is
 * created it never changes. To "change" something you create a new object.
 * That is why we have withId(...) below.
 *
 * The password is never stored here, only the passwordHash (see AuthService).
 */
public abstract class User {

    private final int id;              // 0 means "not saved yet"; the repository assigns the real id
    private final String name;         // full name, shown on screen
    private final String username;     // used to log in
    private final String passwordHash; // salted hash of the password, never the password itself
    private final Role role;           // ADMIN or TEACHER

    public User(int id, String name, String username, String passwordHash, Role role) {
        this.id = id;
        this.name = name;
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public Role getRole() {
        return role;
    }

    /**
     * Returns a copy of this user with a different id. A repository calls this when it
     * saves a brand new user (id 0) and has to give it its real id.
     * Admin and Teacher each return their own type.
     */
    public abstract User withId(int newId);

    /** What combo boxes and lists show for a user. */
    @Override
    public String toString() {
        return name + " (" + username + ")";
    }
}
