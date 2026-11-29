package SRC.Model;

/**
 * Everything a user can ask the system to do. AuthService.canDo(user, action) says whether a role
 * may do an action, and every service starts with auth.require(action).
 * (This file already exists in the repository; only the comments are new.)
 */
public enum Action {
    Create_Teacher,
    Create_Student,
    Create_Class,
    Enrol_Student,
    Create_Session,
    Mark_Attendance,
    View_Class_Attendance,
    View_Student_Records
}
