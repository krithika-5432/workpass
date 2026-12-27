package org.drda.passport.summary;

import java.util.List;
import java.util.stream.Collectors;

/** Writes a table as CSV text that opens correctly in a spreadsheet. */
final class CsvWriter {

    // Tells spreadsheet programs that the file is UTF-8, so Tamil text is shown correctly.
    private static final String UTF8_MARK = "\uFEFF";

    private CsvWriter() {
    }

    static String write(SummaryTable table) {
        StringBuilder csv = new StringBuilder(UTF8_MARK).append(line(table.headers()));
        table.rows().forEach(row -> csv.append(line(row)));
        return csv.toString();
    }

    private static String line(List<String> cells) {
        return cells.stream().map(CsvWriter::cell).collect(Collectors.joining(",")) + "\r\n";
    }

    /** A cell starting with = + - or @ could run as a formula, so it gets a leading quote. */
    private static String cell(String value) {
        String safe = !value.isEmpty() && "=+-@\t\r".indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        return "\"" + safe.replace("\"", "\"\"") + "\"";
    }
}
