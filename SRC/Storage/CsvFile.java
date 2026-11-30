package SRC.Storage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * CsvFile reads and writes ONE csv file (for example Data/students.csv).
 *
 * Every repository in this project stores its data through this class, so this is
 * the only place that knows how a csv file looks on disk.
 *
 * What a csv file is: plain text, one record per line, values separated by commas.
 * The first line is the header (the column names). Example:
 *
 *     id,name,classId
 *     1,Sara Ali,2
 *
 * Special cases we handle:
 *  - A value that contains a comma, a double quote or a line break is wrapped in
 *    double quotes, and a quote inside it is written twice:  "Smith, ""Jo"""
 *  - Files are UTF-8, so Arabic names work.
 *  - Windows (CRLF) and Linux (LF) line endings are both accepted when reading.
 *
 * Errors: problems with the file's contents or with the disk are reported as an
 * IllegalStateException whose message names the file (and the line when possible).
 */
public class CsvFile {

    private final Path path;
    private final String[] header;
    private final String name; // the path as text, used only inside error messages

    /**
     * @param path   where the file lives, for example "Data/users.csv"
     * @param header the column names the first line of the file must contain
     */
    public CsvFile(String path, String[] header) {
        if (path == null || path.trim().isEmpty()) {
            throw new IllegalArgumentException("A csv file path is required");
        }
        if (header == null || header.length == 0) {
            throw new IllegalArgumentException("A csv header is required");
        }
        this.path = Paths.get(path);
        this.header = header.clone();
        this.name = path;
    }

    /** The file path as text, handy for error messages in the repositories. */
    public String getPath() {
        return name;
    }

    /**
     * Reads every data row (the header line is not included in the result).
     * If the file does not exist yet, it is created containing only the header.
     */
    public List<String[]> readAll() {
        if (!Files.exists(path)) {
            writeAll(new ArrayList<String[]>()); // creates the folder and a header-only file
        }

        String text;
        try {
            text = new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException(name + ": cannot read the file (" + e.getMessage() + ")");
        }
        if (text.startsWith("\uFEFF")) {
            text = text.substring(1); // some editors add an invisible "byte order mark"; ignore it
        }

        List<String[]> records = new ArrayList<>();
        List<Integer> lineNumbers = new ArrayList<>(); // the line each record starts on
        parse(text, records, lineNumbers);

        if (records.isEmpty()) {
            // The file exists but is empty: treat it like a new file.
            writeAll(new ArrayList<String[]>());
            return new ArrayList<>();
        }

        if (!Arrays.equals(records.get(0), header)) {
            throw new IllegalStateException(name + " line 1: the header must be "
                    + String.join(",", header) + " but it is " + String.join(",", records.get(0)));
        }

        List<String[]> rows = new ArrayList<>();
        for (int i = 1; i < records.size(); i++) {
            String[] row = records.get(i);
            if (row.length != header.length) {
                throw new IllegalStateException(name + " line " + lineNumbers.get(i) + ": expected "
                        + header.length + " columns but found " + row.length);
            }
            rows.add(row);
        }
        return rows;
    }

    /**
     * Replaces the whole file with the header plus the given rows.
     *
     * To avoid losing data if the program stops half way, we first write a temporary
     * file in the same folder and only then move it over the real file in one step.
     */
    public void writeAll(List<String[]> rows) {
        StringBuilder text = new StringBuilder();
        appendRecord(text, header);
        for (String[] row : rows) {
            if (row.length != header.length) {
                throw new IllegalArgumentException(name + ": a row has " + row.length
                        + " columns but the header has " + header.length);
            }
            appendRecord(text, row);
        }

        Path target = path.toAbsolutePath();
        Path folder = target.getParent();
        Path temp = null;
        try {
            Files.createDirectories(folder);
            temp = Files.createTempFile(folder, "csv-", ".tmp");
            Files.write(temp, text.toString().getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING); // fallback for some file systems
            }
            temp = null; // the temp file no longer exists because it was moved
        } catch (IOException e) {
            throw new IllegalStateException(name + ": cannot write the file (" + e.getMessage() + ")");
        } finally {
            if (temp != null) { // something failed: clean up the temp file
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // nothing more we can do
                }
            }
        }
    }

    /**
     * Small helper used by the repositories: turns text from a csv cell into an int,
     * or throws an IllegalStateException that says which file and column is wrong.
     */
    public static int parseInt(String text, String where) {
        try {
            return Integer.parseInt(text.trim());
        } catch (NumberFormatException e) {
            throw new IllegalStateException(where + ": '" + text + "' is not a whole number");
        }
    }

    // ---------------------------------------------------------------------------------
    // Reading: a small hand-written csv parser (a "state machine"). It walks through the
    // text one character at a time and remembers whether it is inside quotes.
    // ---------------------------------------------------------------------------------
    private void parse(String text, List<String[]> records, List<Integer> lineNumbers) {
        List<String> fields = new ArrayList<>();      // the values of the record being read
        StringBuilder field = new StringBuilder();    // the value being read
        boolean inQuotes = false;                     // true between an opening and a closing quote
        boolean fieldIsQuoted = false;                // true if the current value started with a quote
        boolean recordHasContent = false;             // false for blank lines, which we skip
        int line = 1;                                 // the physical line we are on
        int recordStartLine = 1;                      // the line the current record began on

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"'); // two quotes in a row mean one literal quote
                        i++;
                    } else {
                        inQuotes = false;  // the closing quote
                    }
                } else {
                    field.append(c);
                    if (c == '\n') {
                        line++;            // a line break inside quotes belongs to the value
                    }
                }
            } else if (c == '"') {
                if (field.length() == 0 && !fieldIsQuoted) {
                    inQuotes = true;       // an opening quote at the start of a value
                    fieldIsQuoted = true;
                    recordHasContent = true;
                } else {
                    throw new IllegalStateException(name + " line " + line + ": unexpected quote inside a value");
                }
            } else if (c == ',') {
                fields.add(field.toString());
                field.setLength(0);
                fieldIsQuoted = false;
                recordHasContent = true;
            } else if (c == '\r') {
                // ignore: this is the first half of a Windows line ending (\r\n)
            } else if (c == '\n') {
                if (recordHasContent) {
                    fields.add(field.toString());
                    records.add(fields.toArray(new String[0]));
                    lineNumbers.add(recordStartLine);
                }
                fields = new ArrayList<>();
                field.setLength(0);
                fieldIsQuoted = false;
                recordHasContent = false;
                line++;
                recordStartLine = line;
            } else {
                field.append(c);
                recordHasContent = true;
            }
        }

        if (inQuotes) {
            throw new IllegalStateException(name + " line " + recordStartLine + ": a quoted value is never closed");
        }
        if (recordHasContent) { // the last line had no line break after it
            fields.add(field.toString());
            records.add(fields.toArray(new String[0]));
            lineNumbers.add(recordStartLine);
        }
    }

    // ---------------------------------------------------------------------------------
    // Writing helpers
    // ---------------------------------------------------------------------------------
    private static void appendRecord(StringBuilder text, String[] fields) {
        for (int i = 0; i < fields.length; i++) {
            if (i > 0) {
                text.append(',');
            }
            text.append(escape(fields[i]));
        }
        text.append('\n');
    }

    /** Wraps a value in quotes only when it has to be (comma, quote or line break inside). */
    private static String escape(String value) {
        if (value == null) {
            return "";
        }
        boolean needsQuotes = value.contains(",") || value.contains("\"")
                || value.contains("\n") || value.contains("\r");
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
}
