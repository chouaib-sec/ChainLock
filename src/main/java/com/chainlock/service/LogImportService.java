package com.chainlock.service;

import com.chainlock.db.*;
import com.chainlock.model.LogEvent;
import com.opencsv.CSVReader;
import com.opencsv.CSVReaderBuilder;
import com.opencsv.RFC4180ParserBuilder;
import com.opencsv.exceptions.CsvValidationException;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.sql.*;
import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.regex.*;

public final class LogImportService {
    public record ImportResult(int imported, int duplicates, int skipped, List<String> reasons) {
        public ImportResult { reasons = List.copyOf(reasons); }
    }
    private final Database db;
    private final EventDao events;
    private final HashService hashes;
    public LogImportService(Database db, HashService hashes) {
        this.db = db; this.events = new EventDao(db); this.hashes = hashes;
    }
    public ImportResult importCsv(long caseId, Path file) throws IOException, SQLException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return importCsv(caseId, reader);
        }
    }
    /** Does not close the caller's reader. The import commits as one transaction. */
    public ImportResult importCsv(long caseId, Reader input) throws IOException, SQLException {
        RecordReader records = new RecordReader(input);
        String header = records.next();
        while (header != null && header.isBlank()) header = records.next();
        if (header == null) throw new IOException("CSV has no header.");
        String[] columns;
        try { columns = parse(header); }
        catch (CsvValidationException | IOException e) { throw new IOException("Invalid CSV header.", e); }
        Map<String, Integer> index = new HashMap<>();
        for (int i = 0; i < columns.length; i++) index.put(columns[i].strip().toLowerCase(Locale.ROOT), i);
        for (String required : List.of("timecreated", "id", "message"))
            if (!index.containsKey(required)) throw new IOException("Missing CSV column: " + required);
        int imported = 0, duplicates = 0, skipped = 0, row = 1;
        List<String> reasons = new ArrayList<>();
        try (Connection c = db.open()) {
            c.setAutoCommit(false);
            try {
                String raw;
                while ((raw = records.next()) != null) {
                    row++;
                    if (raw.isBlank()) continue;
                    LogEvent event;
                    try {
                        String[] fields = parse(raw);
                        String date = field(fields, index, "timecreated");
                        int id = Integer.parseInt(field(fields, index, "id").strip());
                        if (id != 4624 && id != 4625 && id != 4720) throw new IllegalArgumentException("unsupported event ID " + id);
                        String message = field(fields, index, "message");
                        if (message.isBlank()) throw new IllegalArgumentException("empty message");
                        String system = field(fields, index, "machinename").strip();
                        if (system.isEmpty()) system = label(message, "Computer(?: Name)?");
                        String source = field(fields, index, "providername").strip();
                        if (source.isEmpty()) source = "Security";
                        event = new LogEvent(0, caseId, parseTime(date), id, source, username(id, message),
                            message, raw, hashes.sha256(raw), false, "", system);
                    } catch (IllegalArgumentException | CsvValidationException | IOException e) {
                        skipped++;
                        if (reasons.size() < 5) reasons.add("Record " + row + ": " + e.getMessage());
                        continue;
                    }
                    if (events.addIfAbsent(c, event)) imported++; else duplicates++;
                }
                c.commit();
            } catch (IOException | SQLException | RuntimeException e) { c.rollback(); throw e; }
        }
        return new ImportResult(imported, duplicates, skipped, reasons);
    }
    private static String field(String[] fields, Map<String, Integer> index, String name) {
        Integer i = index.get(name);
        return i == null || i >= fields.length || fields[i] == null ? "" : fields[i];
    }
    private static String[] parse(String raw) throws IOException, CsvValidationException {
        try (CSVReader csv = new CSVReaderBuilder(new StringReader(raw))
                .withCSVParser(new RFC4180ParserBuilder().build()).build()) {
            String[] fields = csv.readNext();
            if (fields == null || csv.readNext() != null) throw new IOException("invalid CSV record");
            return fields;
        }
    }
    private static final List<DateTimeFormatter> LOCAL = List.of(
        DateTimeFormatter.ISO_LOCAL_DATE_TIME,
        formatter("M/d/uuuu h:mm:ss a"), formatter("M/d/uuuu H:mm:ss"),
        formatter("d/M/uuuu H:mm:ss"), formatter("d/M/uuuu h:mm:ss a"));
    private static DateTimeFormatter formatter(String pattern) {
        return new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern(pattern)
            .toFormatter(Locale.US).withResolverStyle(ResolverStyle.STRICT);
    }
    /** Dates without an offset are interpreted as UTC. Ambiguous slash dates prefer US order. */
    public static Instant parseTime(String value) {
        String s = value.strip();
        try { return Instant.parse(s); } catch (DateTimeParseException ignored) {}
        try { return OffsetDateTime.parse(s).toInstant(); } catch (DateTimeParseException ignored) {}
        for (var format : LOCAL) {
            try { return LocalDateTime.parse(s, format).toInstant(ZoneOffset.UTC); }
            catch (DateTimeParseException ignored) {}
        }
        throw new IllegalArgumentException("unrecognized date: " + s);
    }
    public static String username(int id, String message) {
        List<String> headings = switch (id) {
            case 4624 -> List.of("New Logon", "Nouvelle ouverture de session");
            case 4625 -> List.of("Account For Which Logon Failed", "Compte pour lequel l'ouverture de session a échoué");
            case 4720 -> List.of("New Account", "Nouveau compte");
            default -> List.of();
        };
        if (headings.isEmpty()) return "";
        String[] lines = message.split("\\R");
        boolean inSection = false;
        for (String line : lines) {
            String trimmed = line.strip();
            String headingText = trimmed.replace("’", "'").replaceFirst(":$", "").strip();
            if (headings.stream().anyMatch(h -> h.equalsIgnoreCase(headingText))) {
                inSection = true; continue;
            }
            if (!inSection || trimmed.isEmpty()) continue;
            String name = accountValue(trimmed);
            if (name != null && !name.isBlank() && !name.equals("-")) return name;
            if (trimmed.endsWith(":") || (!line.isEmpty() && !Character.isWhitespace(line.charAt(0)))) inSection = false;
        }
        List<String> names = Arrays.stream(lines).map(LogImportService::accountValue)
            .filter(Objects::nonNull).filter(LogImportService::validAccount).toList();
        int position = id == 4720 ? 0 : 1;
        return names.size() > position ? names.get(position) : "";
    }
    private static String accountValue(String line) {
        int colon = line.indexOf(':');
        if (colon < 0) return null;
        String label = line.substring(0, colon).strip();
        return label.equalsIgnoreCase("Account Name") || label.equalsIgnoreCase("Nom du compte")
            ? line.substring(colon + 1).strip() : null;
    }
    private static boolean validAccount(String name) {
        return !name.isBlank() && !name.equals("-") && !name.endsWith("$");
    }
    private static String label(String message, String name) {
        Matcher m = Pattern.compile("(?im)^\\s*" + name + ":\\s*([^\\r\\n]+)").matcher(message);
        return m.find() ? m.group(1).strip() : "";
    }
    /** Retains the decoded original record verbatim, excluding its terminating CR/LF.
     * Quoted CR/LF and doubled quotes remain unchanged in the stored text and hash.
     * A leading UTF-8 BOM is consumed before the header. */
    private static final class RecordReader {
        private final PushbackReader in;
        RecordReader(Reader reader) throws IOException {
            in = new PushbackReader(new BufferedReader(reader), 1);
            int first = in.read();
            if (first != -1 && first != 0xfeff) in.unread(first);
        }
        String next() throws IOException {
            StringBuilder raw = new StringBuilder();
            boolean quoted = false, fieldStart = true;
            int ch;
            while ((ch = in.read()) != -1) {
                if (quoted) {
                    raw.append((char) ch);
                    if (ch == '"') {
                        int next = in.read();
                        if (next == '"') raw.append('"');
                        else { quoted = false; if (next != -1) in.unread(next); }
                    }
                } else {
                    if (ch == '\r' || ch == '\n') {
                        if (ch == '\r') {
                            int next = in.read();
                            if (next != '\n' && next != -1) in.unread(next);
                        }
                        return raw.toString();
                    }
                    raw.append((char) ch);
                    if (ch == '"' && fieldStart) quoted = true;
                    fieldStart = ch == ',';
                }
            }
            return raw.isEmpty() ? null : raw.toString();
        }
    }
}
