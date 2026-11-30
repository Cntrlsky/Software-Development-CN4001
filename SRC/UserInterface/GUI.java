package SRC.UserInterface;

import SRC.Model.AttendanceRecord;
import SRC.Model.ClassGroup;
import SRC.Model.ClassSession;
import SRC.Model.Role;
import SRC.Model.Status;
import SRC.Model.Student;
import SRC.Model.Teacher;
import SRC.Model.User;
import SRC.Service.AttendanceService;
import SRC.Service.AuthService;
import SRC.Service.ClassService;
import SRC.Service.SessionService;
import SRC.Service.StudentService;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.Timer;
import javax.swing.table.DefaultTableModel;

/**
 * GUI: the whole graphical interface, built with Swing (the window toolkit that comes with Java).
 *
 * HOW SWING WORKS, in short
 *  - A JFrame is the window. We put a "panel" (JPanel) inside it and swap panels to change screens.
 *  - Panels contain components: JLabel (text), JTextField (typing), JButton, JComboBox (drop-down),
 *    JTable (a grid of rows).
 *  - A "layout" decides where components sit (BorderLayout: north/south/east/west/center;
 *    FlowLayout: in a row; GridLayout: in a grid).
 *  - Buttons do things through listeners: button.addActionListener(e -> { ... }) runs the code in
 *    the braces when the button is clicked. The "e -> ..." form is called a lambda.
 *
 * HOW THIS CLASS IS ORGANISED
 *  - The GUI contains NO rules. Every decision (who may do what, what is valid) is made by the
 *    services. The GUI only collects input, calls a service, and shows the result or the error.
 *  - Services signal problems by throwing exceptions (SecurityException, IllegalArgumentException,
 *    IllegalStateException). The method guard(...) catches them and shows the message in a dialog.
 *  - Screens: first-run admin setup, login, then a main screen with tabs. The tabs depend on the
 *    role: an admin manages teachers/classes/students/sessions and views records; a teacher sees
 *    their own sessions, takes attendance and views records.
 */
public class GUI {

    private static final int MAX_LOGIN_ATTEMPTS = 3;
    private static final int LOCK_SECONDS = 10;

    private final AuthService auth;
    private final StudentService students;
    private final ClassService classes;
    private final SessionService sessions;
    private final AttendanceService attendance;

    private JFrame frame;
    private int failedLogins = 0;

    public GUI(AuthService auth, StudentService students, ClassService classes,
               SessionService sessions, AttendanceService attendance) {
        this.auth = auth;
        this.students = students;
        this.classes = classes;
        this.sessions = sessions;
        this.attendance = attendance;
    }

    /** Opens the window. Call this once, on the Swing thread (Main does that). */
    public void show() {
        frame = new JFrame("Repton Attendance System");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(950, 620);
        frame.setLocationRelativeTo(null); // centre on screen

        // First run: there is no administrator yet, so nobody could ever log in. Create one.
        if (!auth.hasAdmin() && !runFirstAdminSetup()) {
            System.exit(0); // the user cancelled the setup
        }
        showLogin();
        frame.setVisible(true);
    }

    // =====================================================================================
    // Screen 1: first-run administrator setup
    // =====================================================================================

    /** @return true when the admin was created, false if the user cancelled */
    private boolean runFirstAdminSetup() {
        JTextField nameField = new JTextField(20);
        JTextField userField = new JTextField(20);
        JPasswordField passField = new JPasswordField(20);
        JPasswordField confirmField = new JPasswordField(20);
        JPanel form = formPanel("Full name", nameField, "Username", userField,
                "Password (8+ characters)", passField, "Repeat password", confirmField);

        while (true) {
            int answer = JOptionPane.showConfirmDialog(null, form,
                    "First run: create the administrator account",
                    JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);
            if (answer != JOptionPane.OK_OPTION) {
                return false;
            }
            String password = new String(passField.getPassword());
            if (!password.equals(new String(confirmField.getPassword()))) {
                JOptionPane.showMessageDialog(null, "The two passwords do not match.", "Check your details",
                        JOptionPane.WARNING_MESSAGE);
                continue; // show the form again
            }
            try {
                auth.createFirstAdmin(nameField.getText(), userField.getText(), password);
                JOptionPane.showMessageDialog(null, "Administrator created. You can now log in.");
                return true;
            } catch (RuntimeException e) {
                JOptionPane.showMessageDialog(null, e.getMessage(), "Check your details",
                        JOptionPane.WARNING_MESSAGE);
            }
        }
    }

    // =====================================================================================
    // Screen 2: login
    // =====================================================================================

    private void showLogin() {
        JTextField userField = new JTextField(18);
        JPasswordField passField = new JPasswordField(18);
        JButton loginButton = new JButton("Log in");

        JLabel title = new JLabel("Repton Attendance System", SwingConstants.CENTER);
        title.setFont(title.getFont().deriveFont(Font.BOLD, 24f));

        JPanel box = new JPanel(new BorderLayout(10, 14));
        box.add(title, BorderLayout.NORTH);
        box.add(formPanel("Username", userField, "Password", passField), BorderLayout.CENTER);
        box.add(loginButton, BorderLayout.SOUTH);

        JPanel centred = new JPanel(new GridBagLayout()); // GridBagLayout centres a single child
        centred.add(box);
        setScreen(centred);
        frame.getRootPane().setDefaultButton(loginButton); // pressing Enter clicks "Log in"

        loginButton.addActionListener(e -> {
            User user;
            try {
                user = auth.login(userField.getText(), new String(passField.getPassword()));
            } catch (RuntimeException ex) {
                warn(frame, ex.getMessage());
                return;
            }
            if (user == null) {
                failedLogins++;
                passField.setText("");
                if (failedLogins >= MAX_LOGIN_ATTEMPTS) {
                    lockLoginButton(loginButton);
                } else {
                    warn(frame, "Wrong username or password. Attempts left: " + (MAX_LOGIN_ATTEMPTS - failedLogins));
                }
                return;
            }
            failedLogins = 0;
            showMainScreen(user);
        });
    }

    /** After too many wrong attempts, disable the button for a few seconds (slows down guessing). */
    private void lockLoginButton(JButton loginButton) {
        loginButton.setEnabled(false);
        warn(frame, "Too many wrong attempts. Please wait " + LOCK_SECONDS + " seconds.");
        Timer timer = new Timer(LOCK_SECONDS * 1000, e -> {
            loginButton.setEnabled(true);
            failedLogins = 0;
        });
        timer.setRepeats(false); // run once
        timer.start();
    }

    // =====================================================================================
    // Screen 3: the main screen (tabs depend on the role)
    // =====================================================================================

    private void showMainScreen(User user) {
        JPanel root = new JPanel(new BorderLayout());

        JLabel who = new JLabel("  Logged in as: " + user.getName() + " (" + user.getRole() + ")");
        JButton logout = new JButton("Log out");
        logout.addActionListener(e -> {
            auth.logout();
            showLogin();
        });
        JPanel topBar = new JPanel(new BorderLayout());
        topBar.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        topBar.add(who, BorderLayout.WEST);
        topBar.add(logout, BorderLayout.EAST);

        // Each tab registers a "refresh" action here. It runs when the tab is opened, so lists and
        // drop-downs always show up-to-date data (for example a class created in another tab).
        Map<Component, Runnable> refreshers = new HashMap<>();
        JTabbedPane tabs = new JTabbedPane();
        if (user.getRole() == Role.ADMIN) {
            tabs.addTab("Teachers", buildTeachersTab(refreshers));
            tabs.addTab("Classes", buildClassesTab(refreshers));
            tabs.addTab("Students", buildStudentsTab(refreshers));
            tabs.addTab("Sessions", buildSessionsTab(refreshers));
            tabs.addTab("Records", buildRecordsTab(refreshers));
        } else {
            tabs.addTab("My sessions", buildMySessionsTab(user, refreshers));
            tabs.addTab("Records", buildRecordsTab(refreshers));
        }
        tabs.addChangeListener(e -> {
            Runnable refresh = refreshers.get(tabs.getSelectedComponent());
            if (refresh != null) {
                guard(frame, refresh);
            }
        });

        root.add(topBar, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        setScreen(root);
    }

    // ------------------------------------------------------------------ admin: Teachers tab

    private JPanel buildTeachersTab(Map<Component, Runnable> refreshers) {
        JTextField nameField = new JTextField(14);
        JTextField userField = new JTextField(10);
        JPasswordField passField = new JPasswordField(10);
        JButton createButton = new JButton("Create teacher");
        DefaultTableModel model = newTableModel("ID", "Name", "Username");

        Runnable refresh = () -> {
            model.setRowCount(0); // clear the table
            for (Teacher teacher : auth.getAllTeachers()) {
                model.addRow(new Object[] {teacher.getId(), teacher.getName(), teacher.getUsername()});
            }
        };
        createButton.addActionListener(e -> guard(frame, () -> {
            auth.createTeacher(nameField.getText(), userField.getText(), new String(passField.getPassword()));
            nameField.setText("");
            userField.setText("");
            passField.setText("");
            refresh.run();
        }));

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Name:"));
        form.add(nameField);
        form.add(new JLabel("Username:"));
        form.add(userField);
        form.add(new JLabel("Password (8+):"));
        form.add(passField);
        form.add(createButton);
        return tabPanel(form, new JTable(model), refresh, refreshers);
    }

    // ------------------------------------------------------------------ admin: Classes tab

    private JPanel buildClassesTab(Map<Component, Runnable> refreshers) {
        JTextField nameField = new JTextField(16);
        JButton createButton = new JButton("Create class");
        DefaultTableModel model = newTableModel("ID", "Class name");

        Runnable refresh = () -> {
            model.setRowCount(0);
            for (ClassGroup classGroup : classes.getAllClasses()) {
                model.addRow(new Object[] {classGroup.getClassId(), classGroup.getName()});
            }
        };
        createButton.addActionListener(e -> guard(frame, () -> {
            classes.createClass(nameField.getText());
            nameField.setText("");
            refresh.run();
        }));

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Class name:"));
        form.add(nameField);
        form.add(createButton);
        return tabPanel(form, new JTable(model), refresh, refreshers);
    }

    // ------------------------------------------------------------------ admin: Students tab

    private JPanel buildStudentsTab(Map<Component, Runnable> refreshers) {
        JTextField nameField = new JTextField(16);
        JComboBox<ClassGroup> classBox = new JComboBox<>();
        JButton createButton = new JButton("Create student");
        DefaultTableModel model = newTableModel("ID", "Name", "Class");

        Runnable refresh = () -> {
            fillClassBox(classBox);
            Map<Integer, String> classNames = classNames();
            model.setRowCount(0);
            for (Student student : students.getAllStudents()) {
                model.addRow(new Object[] {student.getStudentId(), student.getName(),
                        classNames.get(student.getClassId())});
            }
        };
        createButton.addActionListener(e -> guard(frame, () -> {
            ClassGroup chosen = (ClassGroup) classBox.getSelectedItem();
            if (chosen == null) {
                throw new IllegalArgumentException("Create a class first");
            }
            students.createStudent(nameField.getText(), chosen.getClassId());
            nameField.setText("");
            refresh.run();
        }));

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Student name:"));
        form.add(nameField);
        form.add(new JLabel("Class:"));
        form.add(classBox);
        form.add(createButton);
        return tabPanel(form, new JTable(model), refresh, refreshers);
    }

    // ------------------------------------------------------------------ admin: Sessions tab

    private JPanel buildSessionsTab(Map<Component, Runnable> refreshers) {
        JComboBox<ClassGroup> classBox = new JComboBox<>();
        JComboBox<Teacher> teacherBox = new JComboBox<>();
        JComboBox<DayOfWeek> dayBox = new JComboBox<>(DayOfWeek.values());
        JSpinner periodSpinner = new JSpinner(new SpinnerNumberModel(
                SessionService.MIN_PERIOD, SessionService.MIN_PERIOD, SessionService.MAX_PERIOD, 1));
        JButton createButton = new JButton("Create session");
        DefaultTableModel model = newTableModel("ID", "Class", "Teacher", "Day", "Period");

        Runnable refresh = () -> {
            fillClassBox(classBox);
            teacherBox.removeAllItems();
            Map<Integer, String> classNames = classNames();
            model.setRowCount(0);
            for (Teacher teacher : auth.getAllTeachers()) {
                teacherBox.addItem(teacher);
                for (ClassSession session : sessions.getSessionsForTeacher(teacher.getId())) {
                    model.addRow(new Object[] {session.getSessionId(), classNames.get(session.getClassId()),
                            teacher.getName(), session.getDayOfWeek(), session.getPeriod()});
                }
            }
        };
        createButton.addActionListener(e -> guard(frame, () -> {
            ClassGroup chosenClass = (ClassGroup) classBox.getSelectedItem();
            Teacher chosenTeacher = (Teacher) teacherBox.getSelectedItem();
            if (chosenClass == null) {
                throw new IllegalArgumentException("Create a class first");
            }
            if (chosenTeacher == null) {
                throw new IllegalArgumentException("Create a teacher first");
            }
            sessions.createSession(chosenClass.getClassId(), chosenTeacher.getId(),
                    (DayOfWeek) dayBox.getSelectedItem(), (Integer) periodSpinner.getValue());
            refresh.run();
        }));

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Class:"));
        form.add(classBox);
        form.add(new JLabel("Teacher:"));
        form.add(teacherBox);
        form.add(new JLabel("Day:"));
        form.add(dayBox);
        form.add(new JLabel("Period:"));
        form.add(periodSpinner);
        form.add(createButton);
        return tabPanel(form, new JTable(model), refresh, refreshers);
    }

    // ------------------------------------------------------------------ teacher: My sessions tab

    private JPanel buildMySessionsTab(User teacher, Map<Component, Runnable> refreshers) {
        DefaultTableModel model = newTableModel("Session", "Class", "Day", "Period");
        JTable table = new JTable(model);
        JButton takeButton = new JButton("Take attendance for the selected session");
        List<ClassSession> shown = new ArrayList<>(); // row number -> session

        Runnable refresh = () -> {
            shown.clear();
            model.setRowCount(0);
            for (ClassSession session : sessions.getSessionsForTeacher(teacher.getId())) {
                ClassGroup classGroup = classes.getClassGroup(session.getClassId());
                String className = (classGroup == null) ? "?" : classGroup.getName();
                shown.add(session);
                model.addRow(new Object[] {session.getSessionId(), className, session.getDayOfWeek(), session.getPeriod()});
            }
        };
        takeButton.addActionListener(e -> guard(frame, () -> {
            int row = table.getSelectedRow();
            if (row < 0) {
                throw new IllegalArgumentException("Select a session in the table first");
            }
            openAttendanceDialog(teacher, shown.get(row), String.valueOf(model.getValueAt(row, 1)));
        }));

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(takeButton);
        return tabPanel(form, table, refresh, refreshers);
    }

    /** The pop-up where the teacher picks a status for every student, then saves. */
    private void openAttendanceDialog(User teacher, ClassSession session, String className) {
        LocalDate today = LocalDate.now();
        if (attendance.isAlreadyMarked(session.getSessionId(), today)) {
            JOptionPane.showMessageDialog(frame, "Attendance for this session was already taken today.");
            return;
        }
        List<Student> classStudents = students.getStudentsInClass(session.getClassId());
        if (classStudents.isEmpty()) {
            warn(frame, "This class has no students yet.");
            return;
        }

        JDialog dialog = new JDialog(frame, "Attendance: " + className + " (" + today + ")", true); // true = modal
        JPanel rows = new JPanel(new GridLayout(0, 2, 8, 6));
        rows.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        Map<Integer, JComboBox<Status>> boxes = new LinkedHashMap<>(); // student id -> their drop-down
        for (Student student : classStudents) {
            JComboBox<Status> box = new JComboBox<>(Status.values());
            box.setSelectedItem(Status.PRESENT); // most students are present, so start there
            boxes.put(student.getStudentId(), box);
            rows.add(new JLabel(student.getName()));
            rows.add(box);
        }

        JButton saveButton = new JButton("Save attendance");
        JButton cancelButton = new JButton("Cancel");
        saveButton.addActionListener(e -> guard(dialog, () -> {
            Map<Integer, Status> marks = new LinkedHashMap<>();
            for (Map.Entry<Integer, JComboBox<Status>> entry : boxes.entrySet()) {
                marks.put(entry.getKey(), (Status) entry.getValue().getSelectedItem());
            }
            attendance.markAttendance(teacher.getId(), session.getSessionId(), today, marks);
            JOptionPane.showMessageDialog(dialog, "Attendance saved.");
            dialog.dispose();
        }));
        cancelButton.addActionListener(e -> dialog.dispose());

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(cancelButton);
        buttons.add(saveButton);
        dialog.add(new JScrollPane(rows), BorderLayout.CENTER);
        dialog.add(buttons, BorderLayout.SOUTH);
        dialog.setSize(420, Math.min(120 + 36 * classStudents.size(), 560));
        dialog.setLocationRelativeTo(frame);
        dialog.setVisible(true); // blocks here until the dialog is closed
    }

    // ------------------------------------------------------------------ both roles: Records tab

    private JPanel buildRecordsTab(Map<Component, Runnable> refreshers) {
        JComboBox<ClassGroup> classBox = new JComboBox<>();
        JComboBox<Student> studentBox = new JComboBox<>();
        JButton classButton = new JButton("Show class records");
        JButton studentButton = new JButton("Show student records");
        DefaultTableModel model = newTableModel("Date", "Student", "Session", "Status");

        // When another class is chosen, reload the student drop-down for that class.
        Runnable loadStudents = () -> {
            studentBox.removeAllItems();
            ClassGroup chosen = (ClassGroup) classBox.getSelectedItem();
            if (chosen != null) {
                for (Student student : students.getStudentsInClass(chosen.getClassId())) {
                    studentBox.addItem(student);
                }
            }
        };
        classBox.addActionListener(e -> guard(frame, loadStudents));

        Runnable refresh = () -> {
            fillClassBox(classBox); // choosing the first item also triggers loadStudents
            loadStudents.run();
            model.setRowCount(0);
        };

        classButton.addActionListener(e -> guard(frame, () -> {
            ClassGroup chosen = (ClassGroup) classBox.getSelectedItem();
            if (chosen == null) {
                throw new IllegalArgumentException("There are no classes to show");
            }
            Map<Integer, String> studentNames = new HashMap<>();
            for (Student student : students.getStudentsInClass(chosen.getClassId())) {
                studentNames.put(student.getStudentId(), student.getName());
            }
            showRecords(model, attendance.getRecordsForClass(chosen.getClassId()), studentNames);
        }));
        studentButton.addActionListener(e -> guard(frame, () -> {
            Student chosen = (Student) studentBox.getSelectedItem();
            if (chosen == null) {
                throw new IllegalArgumentException("Choose a student first");
            }
            Map<Integer, String> studentNames = new HashMap<>();
            studentNames.put(chosen.getStudentId(), chosen.getName());
            showRecords(model, attendance.getRecordsForStudent(chosen.getStudentId()), studentNames);
        }));

        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT));
        form.add(new JLabel("Class:"));
        form.add(classBox);
        form.add(classButton);
        form.add(new JLabel("   Student:"));
        form.add(studentBox);
        form.add(studentButton);
        return tabPanel(form, new JTable(model), refresh, refreshers);
    }

    /** Fills the table with attendance records. */
    private void showRecords(DefaultTableModel model, List<AttendanceRecord> records, Map<Integer, String> studentNames) {
        model.setRowCount(0);
        for (AttendanceRecord record : records) {
            String name = studentNames.get(record.getStudentId());
            model.addRow(new Object[] {record.getDate(), (name == null) ? "?" : name,
                    "Session #" + record.getSessionId(), record.getStatus()});
        }
        if (records.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "There are no attendance records yet.");
        }
    }

    // =====================================================================================
    // Small helpers shared by the screens
    // =====================================================================================

    /** Swaps the window's content to a new screen. */
    private void setScreen(JComponent screen) {
        frame.setContentPane(screen);
        frame.revalidate(); // recalculate the layout
        frame.repaint();    // redraw
    }

    /**
     * Runs an action and, if a service throws an exception, shows its message instead of crashing.
     * The exceptions are our own "business rule" errors, so the message is written for the user.
     */
    private void guard(Component parent, Runnable action) {
        try {
            action.run();
        } catch (SecurityException | IllegalArgumentException | IllegalStateException e) {
            warn(parent, e.getMessage());
        } catch (RuntimeException e) {
            warn(parent, "Something unexpected went wrong: " + e);
        }
    }

    private void warn(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "Please check", JOptionPane.WARNING_MESSAGE);
    }

    /** A two-column "label: field" form. Pass label, field, label, field, ... */
    private JPanel formPanel(Object... labelsAndFields) {
        JPanel panel = new JPanel(new GridLayout(0, 2, 8, 8));
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            panel.add(new JLabel((String) labelsAndFields[i]));
            panel.add((JComponent) labelsAndFields[i + 1]);
        }
        return panel;
    }

    /** A table whose cells the user cannot edit by typing in them. */
    private DefaultTableModel newTableModel(String... columns) {
        return new DefaultTableModel(columns, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    /** A tab: the form on top and the table below. Also registers (and runs) the tab's refresh. */
    private JPanel tabPanel(JPanel form, JTable table, Runnable refresh, Map<Component, Runnable> refreshers) {
        JPanel panel = new JPanel(new BorderLayout(8, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        panel.add(form, BorderLayout.NORTH);
        panel.add(new JScrollPane(table), BorderLayout.CENTER);
        refreshers.put(panel, refresh);
        guard(frame, refresh); // fill the tab with data now
        return panel;
    }

    /** Reloads a class drop-down with the classes the current user may see. */
    private void fillClassBox(JComboBox<ClassGroup> box) {
        box.removeAllItems();
        for (ClassGroup classGroup : classes.getAllClasses()) {
            box.addItem(classGroup);
        }
    }

    /** class id -> class name, used to show names instead of numbers in tables. */
    private Map<Integer, String> classNames() {
        Map<Integer, String> names = new HashMap<>();
        for (ClassGroup classGroup : classes.getAllClasses()) {
            names.put(classGroup.getClassId(), classGroup.getName());
        }
        return names;
    }
}
