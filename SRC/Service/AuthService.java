package SRC.Service;

import SRC.Model.Action;
import SRC.Model.Admin;
import SRC.Model.Role;
import SRC.Model.Teacher;
import SRC.Model.User;
import SRC.Storage.UserRepository;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * AuthService handles three related jobs:
 *   1. LOGIN / LOGOUT: who is using the program right now (the "current user").
 *   2. PERMISSIONS: canDo(...) says which Actions each role may perform, and
 *      require(...) is the guard every other service calls first.
 *   3. ACCOUNTS: creating the first admin and creating teachers.
 *
 * Passwords are NEVER stored. We store a salted hash made with PBKDF2 (a slow,
 * standard password-hashing method built into Java):
 *   - "salt" = random bytes added to the password, so two users with the same
 *     password get different hashes and pre-computed tables are useless.
 *   - "slow" (210,000 repetitions) = guessing passwords becomes expensive for an attacker.
 * The stored text looks like  iterations:salt:hash  (the last two are Base64 text).
 *
 * This class prints nothing and reads no input; the user interface does that.
 */
public class AuthService {

    private static final int ITERATIONS = 210000;      // how many times PBKDF2 repeats its work
    private static final int HASH_BITS = 256;          // length of the resulting hash
    private static final int SALT_BYTES = 16;          // length of the random salt
    private static final int MIN_PASSWORD_LENGTH = 8;
    private static final int MAX_NAME_LENGTH = 100;
    private static final int MAX_USERNAME_LENGTH = 30;

    private static final SecureRandom RANDOM = new SecureRandom(); // a cryptographically strong random generator
    private static String dummyHash;                               // see login(...)

    private final UserRepository users;
    private User currentUser; // null while nobody is logged in

    public AuthService(UserRepository users) {
        this.users = users;
    }

    // ------------------------------------------------------------------ login / logout

    /**
     * Tries to log in.
     * @return the user on success (and remembers them as the current user), or null if the
     *         username or password is wrong. The caller cannot tell WHICH one was wrong,
     *         so an attacker cannot use the program to find out which usernames exist.
     */
    public User login(String username, String password) {
        String cleanName = (username == null) ? "" : username.trim();
        String cleanPassword = (password == null) ? "" : password;

        User user = cleanName.isEmpty() ? null : users.findByUsername(cleanName);
        if (user == null) {
            // Unknown user: still do a full password check against a dummy hash, so a wrong
            // username takes as long as a wrong password (otherwise the timing would leak it).
            verifyPassword(cleanPassword, getDummyHash());
            return null;
        }
        if (!verifyPassword(cleanPassword, user.getPasswordHash())) {
            return null;
        }
        currentUser = user;
        return user;
    }

    public void logout() {
        currentUser = null;
    }

    /** @return the logged-in user, or null if nobody is logged in */
    public User getCurrentUser() {
        return currentUser;
    }

    // ------------------------------------------------------------------ permissions

    /**
     * The permission table in one place.
     *   ADMIN   : every Action.
     *   TEACHER : only MARK_ATTENDANCE, VIEW_CLASS_RECORDS and VIEW_STUDENT_RECORDS.
     * (A teacher is further limited to their OWN classes; the services check that part.)
     */
    public boolean canDo(User user, Action action) {
        if (user == null || action == null) {
            return false;
        }
        if (user.getRole() == Role.ADMIN) {
            return true;
        }
        if (user.getRole() == Role.TEACHER) {
            return action == Action.MARK_ATTENDANCE
                    || action == Action.VIEW_CLASS_RECORDS
                    || action == Action.VIEW_STUDENT_RECORDS;
        }
        return false;
    }

    /**
     * The guard used by all other services: call it first thing in every method.
     * @throws SecurityException if nobody is logged in or the current user may not do this.
     */
    public void require(Action action) {
        if (currentUser == null) {
            throw new SecurityException("Not logged in");
        }
        if (!canDo(currentUser, action)) {
            throw new SecurityException("Not allowed");
        }
    }

    // ------------------------------------------------------------------ accounts

    /** @return true if at least one administrator account exists */
    public boolean hasAdmin() {
        for (User user : users.findAll()) {
            if (user.getRole() == Role.ADMIN) {
                return true;
            }
        }
        return false;
    }

    /**
     * Creates the very first administrator. It needs no login (nobody can log in yet), so it
     * is only allowed while NO admin exists. This avoids shipping a default password in the code.
     */
    public Admin createFirstAdmin(String name, String username, String password) {
        if (hasAdmin()) {
            throw new IllegalStateException("An administrator already exists");
        }
        String cleanName = requireText(name, "Name", MAX_NAME_LENGTH);
        String cleanUsername = checkNewUsername(username);
        checkPassword(password);
        User saved = users.save(new Admin(0, cleanName, cleanUsername, hashPassword(password)));
        return (Admin) saved;
    }

    /** Creates a teacher account. Only an admin may do this (Action.CREATE_TEACHER). */
    public Teacher createTeacher(String name, String username, String password) {
        require(Action.CREATE_TEACHER);
        String cleanName = requireText(name, "Name", MAX_NAME_LENGTH);
        String cleanUsername = checkNewUsername(username);
        checkPassword(password);
        User saved = users.save(new Teacher(0, cleanName, cleanUsername, hashPassword(password)));
        return (Teacher) saved;
    }

    /**
     * All teacher accounts (the admin needs this list to create sessions).
     * Uses Action.CREATE_SESSION, which only an admin has.
     */
    public List<Teacher> getAllTeachers() {
        require(Action.CREATE_SESSION);
        List<Teacher> teachers = new ArrayList<>();
        for (User user : users.findAll()) {
            if (user.getRole() == Role.TEACHER) {
                teachers.add((Teacher) user);
            }
        }
        return teachers;
    }

    // ------------------------------------------------------------------ validation helpers

    /** Trims the text and checks it is not empty or too long. */
    private static String requireText(String value, String field, int maxLength) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(field + " is required");
        }
        String trimmed = value.trim();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(field + " is too long (maximum " + maxLength + " characters)");
        }
        return trimmed;
    }

    /** Checks a username is valid and not taken (upper/lower case does not matter). */
    private String checkNewUsername(String username) {
        String clean = requireText(username, "Username", MAX_USERNAME_LENGTH);
        if (clean.contains(" ")) {
            throw new IllegalArgumentException("Username cannot contain spaces");
        }
        if (users.findByUsername(clean) != null) {
            throw new IllegalStateException("Username '" + clean + "' is already taken");
        }
        return clean;
    }

    private static void checkPassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
    }

    // ------------------------------------------------------------------ password hashing

    /** Turns a password into  iterations:salt:hash  text that is safe to store. */
    private static String hashPassword(String password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt); // a new random salt for every password
        byte[] hash = pbkdf2(password.toCharArray(), salt, ITERATIONS);
        return ITERATIONS + ":" + Base64.getEncoder().encodeToString(salt)
                + ":" + Base64.getEncoder().encodeToString(hash);
    }

    /** Checks a password against stored  iterations:salt:hash  text. */
    private static boolean verifyPassword(String password, String stored) {
        String[] parts = stored.split(":");
        if (parts.length != 3) {
            return false; // not in our format
        }
        try {
            int iterations = Integer.parseInt(parts[0]);
            byte[] salt = Base64.getDecoder().decode(parts[1]);
            byte[] expected = Base64.getDecoder().decode(parts[2]);
            byte[] actual = pbkdf2(password.toCharArray(), salt, iterations);
            // MessageDigest.isEqual compares in "constant time": it does not stop at the first
            // different byte, so the time taken does not reveal how much of the hash matched.
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false; // the stored text was damaged (bad number or bad Base64)
        }
    }

    /** The actual PBKDF2 calculation, provided by Java itself (no library needed). */
    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            return factory.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Password hashing is not available: " + e.getMessage());
        } finally {
            spec.clearPassword(); // wipe the password copy held by the spec
        }
    }

    /** A hash of a throw-away password, made once and reused (see login). */
    private static synchronized String getDummyHash() {
        if (dummyHash == null) {
            dummyHash = hashPassword("not-a-real-password");
        }
        return dummyHash;
    }
}
