package SRC;

import SRC.Service.AttendanceService;
import SRC.Service.AuthService;
import SRC.Service.ClassService;
import SRC.Service.SessionService;
import SRC.Service.StudentService;
import SRC.Storage.CsvAttendanceRepository;
import SRC.Storage.CsvClassRepository;
import SRC.Storage.CsvSessionRepository;
import SRC.Storage.CsvStudentRepository;
import SRC.Storage.CsvUserRepository;
import SRC.Storage.UserRepository;
import SRC.UserInterface.GUI;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

/**
 * Main is where the program starts. Its only job is WIRING: it creates the objects and connects
 * them, from the bottom layer to the top:
 *
 *     csv repositories (storage)  ->  services (the rules)  ->  GUI (what the user sees)
 *
 * No rules live here. If you want to know how something works, look in the service classes.
 *
 * Run it from the repository root (so the "Data" folder is found):
 *     java -cp out SRC.Main
 */
public class Main {

    /** The folder holding the csv files. The files are created automatically if they are missing. */
    private static final String DATA_FOLDER = "Data/";

    public static void main(String[] args) {
        // Swing programs must build their windows on a special thread (the "event dispatch thread").
        SwingUtilities.invokeLater(Main::start);
    }

    private static void start() {
        try {
            // 1. Storage: one repository per csv file.
            UserRepository users = new CsvUserRepository(DATA_FOLDER + "users.csv");
            CsvStudentRepository students = new CsvStudentRepository(DATA_FOLDER + "students.csv");
            CsvClassRepository classes = new CsvClassRepository(DATA_FOLDER + "classes.csv");
            CsvSessionRepository sessions = new CsvSessionRepository(DATA_FOLDER + "sessions.csv");
            CsvAttendanceRepository records = new CsvAttendanceRepository(DATA_FOLDER + "attendance.csv");

            // 2. Services. AuthService comes first because every other service asks it for permission.
            AuthService auth = new AuthService(users);
            StudentService studentService = new StudentService(students, classes, sessions, auth);
            ClassService classService = new ClassService(classes, sessions, auth);
            SessionService sessionService = new SessionService(sessions, classes, users, auth);
            AttendanceService attendanceService = new AttendanceService(records, sessions, students, auth);

            // 3. The user interface gets the services (and nothing else).
            new GUI(auth, studentService, classService, sessionService, attendanceService).show();
        } catch (IllegalStateException e) {
            // Thrown for example when a csv file is damaged. Show it clearly instead of crashing.
            JOptionPane.showMessageDialog(null, "The program could not start:\n" + e.getMessage(),
                    "Startup error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }
}
