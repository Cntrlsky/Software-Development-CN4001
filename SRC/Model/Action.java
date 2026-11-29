package SRC.Model;

/**
 * Everything a user can ask the system to do. AuthService.canDo(user, action) says whether a role
 * may do an action, and every service starts with auth.require(action).
 * (This file already exists in the repository; only the comments are new.)
 */
public enum Action {
    CREATE_TEACHER,
    CREATE_STUDENT,
    CREATE_CLASS,
    CREATE_SESSION,
    MARK_ATTENDANCE,
    VIEW_CLASS_RECORDS,
    VIEW_STUDENT_RECORDS
}
