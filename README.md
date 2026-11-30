# Repton Attendance System (CN4001)

A Java desktop application for taking attendance at Repton school (Egypt). Teachers log in, open their own sessions and record who is present, absent or late. Admins manage teachers, classes, students and sessions, and can view everything.

It has a simple graphical interface (Java Swing), needs no database and no external libraries, and stores its data in plain CSV files.

---

## 1. Quick start

**You need:** a JDK (Java Development Kit), version 17 or newer recommended. The code compiles on Java 8 and up and was tested with Java 21. Check with `javac -version`.

**Run everything from the repository root** (the folder that contains `SRC`, `Test` and `Data`). The program looks for the `Data` folder relative to where you start it.

### Windows (PowerShell)
```powershell
javac -d out (Get-ChildItem -Recurse SRC,Test -Filter *.java).FullName
java -cp out Test.RunAllTests
java -cp out SRC.Main
```

### Mac / Linux
```bash
javac -d out $(find SRC Test -name '*.java')
java -cp out Test.RunAllTests
java -cp out SRC.Main
```

1. The first command compiles everything into a folder called `out`.
2. The second runs the automatic tests. It should end with `Failed: 0`.
3. The third starts the application.

Windows helper scripts (double-click): `build-and-test.bat` (compile, test, then optionally start), `run-app.bat` (start only) and `reset-data.bat` (delete all data).

---

## 2. Logins

The repository ships with sample data (all names are made up), so you can log in straight away.

| Role | Username | Password |
|---|---|---|
| **Administrator** | `admin` | `adminadmin` |
| Teacher | `mona.adel` | `12345678` |
| Teacher | `karim.hassan` | `12345678` |
| Teacher | `nour.salem` | `12345678` |
| Teacher | `omar.fathy` | `12345678` |
| Teacher | `laila.mostafa` | `12345678` |
| Teacher | `youssef.nabil` | `12345678` |

Usernames are not case sensitive. Passwords are.

These are **demo credentials** and are weak on purpose. Do not use them for real data. To start with your own administrator instead, delete `Data/users.csv` (or run `reset-data.bat`): the next launch asks you to create the first administrator.

### Which classes each teacher teaches (sample data)

| Teacher | Classes |
|---|---|
| Mona Adel | Year 7A, Year 7B |
| Karim Hassan | Year 7B, Year 8A |
| Nour Salem | Year 8A, Year 8B |
| Omar Fathy | Year 8B, Year 9A |
| Laila Mostafa | Year 9A, Year 9B |
| Youssef Nabil | Year 7A, Year 9B |

Each teacher has 6 sessions (Sunday to Thursday). A teacher only ever sees their own classes, so logging in as two different teachers is a quick way to see the access rules working.

### What the sample data contains
- 1 administrator and 6 teachers
- 6 classes (Year 7A to Year 9B), 8 students in each, 48 in total (four names are in Arabic script)
- 36 sessions, Sunday to Thursday, periods 1 to 6, with no teacher or class double-booked
- No attendance records yet. Attendance is created by using the app.

---

## 3. How to use it

### First launch with no data
If no administrator exists, a dialog asks you to create one (full name, username, a password of at least 8 characters, entered twice). Cancel to exit.

### Logging in
Type the username and password and press Enter or click **Log in**. After 3 wrong attempts the button is disabled for 10 seconds. **Log out** (top right) returns to the login screen.

### Administrator
The admin sees five tabs:

| Tab | What you can do |
|---|---|
| **Teachers** | Create a teacher (name, username, password of 8+ characters). Lists all teachers. |
| **Classes** | Create a class. Lists all classes. Class names must be unique. |
| **Students** | Create a student and choose their class. Lists all students. |
| **Sessions** | Create a session: pick a class, a teacher, a day and a period (1 to 10). Lists all sessions. |
| **Records** | View attendance by class or by student. |

Create things in this order: teacher, class, student, session. The drop-downs refresh when you open a tab, so a class you just created is available in the Students and Sessions tabs.

### Teacher
A teacher sees two tabs:

| Tab | What you can do |
|---|---|
| **My sessions** | Lists your sessions (Sunday first). Select one and click **Take attendance for the selected session**. A window lists every student in the class, all set to PRESENT. Change anyone to ABSENT or LATE, then **Save attendance**. |
| **Records** | Pick one of your classes, then **Show class records**, or pick a student and **Show student records**. |

### Attendance rules
- One session can be marked **once per day**, for the **whole class at once**. If it was already done, the app says so.
- Attendance can only be taken for **today**.
- Records **cannot be edited or deleted** afterwards.
- Every student needs a status: PRESENT, ABSENT or LATE.
- Only the session's own teacher can take it. A session's day and period are shown for information only. A teacher can open any of their own sessions at any time.

### Permissions

| Action | Admin | Teacher |
|---|---|---|
| Create teacher | Yes | No |
| Create student | Yes | No |
| Create class | Yes | No |
| Create session | Yes | No |
| Take attendance | Yes (in the services; the screen offers it to teachers) | Own sessions only |
| View class records | All classes | Own classes only |
| View student records | All students | Students in own classes only |

"Own classes" means the classes in which that teacher has at least one session.

---

## 4. Data files

The app stores everything in CSV files in the `Data` folder. They are created automatically if missing, and the files are updated every time you change something.

| File | Columns |
|---|---|
| `users.csv` | id, name, username, passwordHash, role (ADMIN or TEACHER) |
| `students.csv` | id, name, classId |
| `classes.csv` | id, name |
| `sessions.csv` | id, classId, teacherId, dayOfWeek (for example SUNDAY), period |
| `attendance.csv` | id, studentId, sessionId, date (yyyy-MM-dd), status |

- Files are UTF-8, so Arabic names work. Values containing commas or quotes are quoted automatically.
- A damaged file is reported with the file name and the line number instead of crashing the program.
- **Resetting:** run `reset-data.bat`, or delete the CSV files in `Data`. This deletes every account and record. Keep a copy of the sample data if you want it back.
- **Before you commit:** using the app changes the CSV files. Run `git restore Data` before committing so test attendance is not committed.

---

## 5. How the code is organised

```
SRC/
  Main.java                      starts the program and connects the layers
  Model/                         plain data classes
    User, Admin, Teacher, Student, ClassGroup, ClassSession,
    AttendanceRecord, Status, Role, Action
  Service/                       the rules
    AuthService, StudentService, ClassService, SessionService, AttendanceService
  Storage/                       saving and loading
    CsvFile, CsvRepository, five repository interfaces, five Csv...Repository classes
  UserInterface/
    GUI.java                     the Swing windows
    ConsoleMenu.java             unused placeholder
Test/                            automatic tests and fake in-memory repositories
Data/                            the CSV files
```

The layers only call the one below them:

```
GUI  ->  Services  ->  Repositories  ->  CSV files
```

- **The GUI contains no rules.** It collects input, calls a service and shows the result or the error message.
- **Services make every decision** (who may do what, what is valid). Each method starts with `auth.require(...)`, which refuses the call if nobody is logged in or the role is not allowed. Services never print and never read input.
- **Repositories** are interfaces, so storage can be swapped (the tests use in-memory versions). All CSV reading and writing goes through `CsvFile`.
- **`Main` only wires things together**: repositories into services into the GUI. Each class receives what it needs in its constructor.
- **Models are immutable** (final fields). IDs are whole numbers; a new object has id 0 and the repository gives it the next id (highest + 1).

### Error convention
| Situation | What happens |
|---|---|
| A lookup finds nothing | returns `null` (one object) or an empty list |
| Not logged in, or not allowed | `SecurityException` |
| Bad input | `IllegalArgumentException` |
| Duplicate, already marked, or a damaged data file | `IllegalStateException` |

The GUI catches these in one place and shows the message in a dialog.

---

## 6. Security

- Passwords are **never stored**. Each is hashed with **PBKDF2 (HMAC-SHA256)**, 210,000 repetitions, a random 16-byte salt per user, and a 256-bit result. The stored form is `iterations:salt:hash`.
- Passwords are compared in **constant time**, and an unknown username still costs a full hash check, so response time does not reveal which usernames exist.
- A wrong username and a wrong password give the **same message**.
- After 3 wrong attempts the login button locks for 10 seconds. This only slows guessing inside one running window. The slow password hash is the real protection.
- The program has **no hard-coded default password**. The sample logins above come from the sample data files, not from the code.
- Permissions are enforced in the services, not by hiding buttons.
- All sample data is invented. No real student or staff information is in the repository.

---

## 7. Testing

**Automatic:** `java -cp out Test.RunAllTests` runs about 190 checks on the storage layer, login and permissions, students and classes, and sessions and attendance. It uses a small test helper (no JUnit) and in-memory fake repositories, so nothing is written to `Data`. It ends with the number of passes and failures, and exits with code 1 if anything failed.

**Manual:** `TESTING-CHECKLIST.md` lists the steps for the screens (first launch, login lock, admin and teacher flows, one teacher not seeing another's class, persistence, damaged files, reset).

---

## 8. Team and ownership

| Part | Person | Branch |
|---|---|---|
| 1. Users and login (`AuthService`) | Yasser Amgad | `Yasser-Amgad` |
| 2. Students and classes (`StudentService`, `ClassService`) | Adham Ahmed | `Adham-Ahmed` |
| 3. Sessions and attendance (`SessionService`, `AttendanceService`) | Mohanned Elharjy | `Mohanned-Elharjy` |
| 4. Storage layer, models and tests (`CsvFile`, repositories, test helpers) | Davied George | `Davied-George` |
| 5. App flow, GUI and integration (`Main`, `GUI`, README) | Hamza Amr | `Hamza-Amr` |

**AI assistance:** parts of the code were generated with an AI assistant, as permitted by the module. Every team member has reviewed their part and can explain it.

### Working rules
- One branch per person. Open a pull request into `main`. Never push to `main` and never force push.
- Only edit your own files. Ask the owner for changes to anyone else's.
- Compile and run the tests before every pull request. The Problems panel should show no errors.
- Commit messages say what changed.

---

## 9. Troubleshooting

| Problem | What to do |
|---|---|
| `javac` is not recognised | Install a JDK and make sure its `bin` folder is on your PATH. |
| The app opens but shows no data, or creates empty files | You started it from the wrong folder. Run it from the repository root. |
| "The program could not start" with a file name and line | A CSV file is damaged. Fix that line, or delete the file (data in it is lost). |
| A warning names `students.csv` (or another file) after login | Same cause. Fix or delete that file. |
| "Too many wrong attempts" | Wait 10 seconds. |
| Forgot the administrator password | Run `reset-data.bat` (deletes all data), then create a new administrator. |
| Arabic text looks wrong in an editor | Open the CSV as UTF-8. |

---

## 10. Known limitations
- Attendance can only be taken for today, once per session per day, and cannot be edited or deleted.
- An admin cannot take attendance from the screen (the service allows it, the interface does not offer it).
- There is no password change, password recovery, or deleting of users, classes, students or sessions.
- A session's day and period are shown but not enforced.
- A student belongs to exactly one class.
- Data lives in CSV files, which is fine for one school's data on one computer but not for several users at once.

## 11. Ideas for future work
- Correcting attendance with an audit trail (who changed what, and when)
- Changing passwords, and a "must change password" flag on first login
- A subject name on each session
- A database instead of CSV files
- Reports and export (for example monthly absence totals per student)