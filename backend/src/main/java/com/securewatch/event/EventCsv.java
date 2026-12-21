package com.securewatch.event;

import com.securewatch.common.IpAddresses;
import com.securewatch.common.Severity;
import com.securewatch.event.EventDtos.NewEvent;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVParser;
import org.apache.commons.csv.CSVPrinter;
import org.apache.commons.csv.CSVRecord;

/** Reads and writes security events as CSV. */
public final class EventCsv {

    static final int MAX_ROWS = 2000;
    private static final String[] REQUIRED = {"event_time", "source_ip", "event_type", "severity", "description"};
    private static final CSVFormat READ = CSVFormat.DEFAULT.builder()
            .setHeader().setSkipHeaderRecord(true).setIgnoreHeaderCase(true).setTrim(true)
            .setIgnoreEmptyLines(true).get();

    private EventCsv() {}

    public record Parsed(List<NewEvent> events, List<String> errors) {}

    /** Bad rows are reported by line number and skipped; good rows are kept. */
    public static Parsed read(Reader reader) throws IOException {
        List<NewEvent> events = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        try (CSVParser parser = CSVParser.parse(reader, READ)) {
            for (String column : REQUIRED) {
                if (parser.getHeaderNames().stream().noneMatch(column::equalsIgnoreCase)) {
                    return new Parsed(List.of(), List.of("Missing column: " + column));
                }
            }
            for (CSVRecord row : parser) {
                if (row.getRecordNumber() > MAX_ROWS) {
                    errors.add("Only the first " + MAX_ROWS + " rows were read.");
                    break;
                }
                try {
                    events.add(toEvent(row));
                } catch (IllegalArgumentException e) {
                    errors.add("Line " + parser.getCurrentLineNumber() + ": " + e.getMessage());
                }
            }
        } catch (IllegalArgumentException | IllegalStateException | UncheckedIOException e) {
            errors.add("The file is not valid CSV.");
        }
        return new Parsed(events, errors);
    }

    private static NewEvent toEvent(CSVRecord row) {
        if (!row.isConsistent()) {
            throw new IllegalArgumentException("wrong number of columns");
        }
        Instant time;
        try {
            time = Instant.parse(row.get("event_time"));
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("event_time must look like 2026-12-20T10:15:00Z");
        }
        if (time.isAfter(Instant.now())) {
            throw new IllegalArgumentException("event_time is in the future");
        }
        String ip = IpAddresses.normalize(row.get("source_ip"))
                .orElseThrow(() -> new IllegalArgumentException("source_ip is not a valid address"));
        String description = row.get("description");
        if (description.isBlank()) {
            throw new IllegalArgumentException("description is empty");
        }
        return new NewEvent(time, ip,
                parse(EventType.class, row.get("event_type"), "event_type"),
                parse(Severity.class, row.get("severity"), "severity"),
                optional(row, "username"), optional(row, "endpoint"), description);
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String column) {
        try {
            return Enum.valueOf(type, value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(column + " has an unknown value");
        }
    }

    private static String optional(CSVRecord row, String column) {
        return row.isSet(column) ? row.get(column) : null;
    }

    public static void write(Appendable out, List<SecurityEvent> events) throws IOException {
        CSVFormat format = CSVFormat.DEFAULT.builder().setHeader("id", "event_time", "source_ip", "event_type",
                "severity", "status", "username", "endpoint", "description", "notes").get();
        CSVPrinter printer = new CSVPrinter(out, format);
        for (SecurityEvent e : events) {
            printer.printRecord(e.getId(), e.getEventTime(), e.getSourceIp(), e.getEventType(), e.getSeverity(),
                    e.getStatus(), safe(e.getUsername()), safe(e.getEndpoint()), safe(e.getDescription()),
                    safe(e.getNotes()));
        }
        printer.flush();
    }

    /**
     * Event text comes from attackers. A cell such as "=HYPERLINK(...)" would run as a formula when the
     * export is opened in a spreadsheet, so those cells are prefixed with an apostrophe.
     */
    static String safe(String cell) {
        return cell != null && !cell.isEmpty() && "=+-@\t\r".indexOf(cell.charAt(0)) >= 0 ? "'" + cell : cell;
    }
}
