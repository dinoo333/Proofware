package io.proofware.acceptance.office;

import io.proofware.check.Main;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * One run of the checker's command line: its exit status, its text output, and the rows of the
 * machine report at the path it printed on stderr.
 *
 * @param status the exit status
 * @param text what the checker printed on stdout
 * @param errors what the checker printed on stderr
 * @param report the machine report path printed on stderr; null when none was printed
 * @param rows the decoded rows of the machine report; empty when no path was printed
 */
record CheckRun(int status, String text, String errors, Path report,
    List<List<String>> rows) {
  /** The start of the stderr line that names the machine report. */
  static final String REPORT_LINE = "machine report: ";

  /** Runs {@code Main.run(args, …)} and reads the machine report the run printed on stderr. */
  static CheckRun of(String... args) throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ByteArrayOutputStream err = new ByteArrayOutputStream();
    int status = Main.run(args, new PrintStream(out, true, StandardCharsets.UTF_8),
        new PrintStream(err, true, StandardCharsets.UTF_8));
    String errors = err.toString(StandardCharsets.UTF_8);
    List<String> named = errors.lines().filter(line -> line.startsWith(REPORT_LINE)).toList();
    if (named.size() > 1) {
      throw new IllegalStateException("the checker named more than one machine report: " + errors);
    }
    Path report = named.isEmpty() ? null
        : Path.of(named.getFirst().substring(REPORT_LINE.length()));
    List<List<String>> rows = report == null ? List.of()
        : rows(Files.readString(report, StandardCharsets.UTF_8));
    return new CheckRun(status, out.toString(StandardCharsets.UTF_8), errors, report, rows);
  }

  /** Returns the fields after the kind of every row of {@code kind}, in file order. */
  List<List<String>> all(String kind) {
    return rows.stream().filter(row -> row.getFirst().equals(kind))
        .map(row -> row.subList(1, row.size())).toList();
  }

  /** Returns the first field after the kind of every row of {@code kind}, in file order. */
  List<String> values(String kind) {
    return all(kind).stream().map(List::getFirst).toList();
  }

  /** Returns the decoded rows of machine report {@code text}. */
  static List<List<String>> rows(String text) {
    if (!text.isEmpty() && !text.endsWith("\n")) {
      throw new IllegalArgumentException("a machine report row does not end with a line feed");
    }
    List<List<String>> rows = new ArrayList<>();
    for (String line : text.lines().toList()) {
      rows.add(fields(line));
    }
    return rows;
  }

  /** Splits {@code line} at each unescaped comma and decodes each field. */
  static List<String> fields(String line) {
    List<String> fields = new ArrayList<>();
    StringBuilder field = new StringBuilder();
    for (int i = 0; i < line.length(); i++) {
      char c = line.charAt(i);
      if (c == ',') {
        fields.add(field.toString());
        field.setLength(0);
      } else if (c == '\\') {
        if (++i == line.length()) {
          throw new IllegalArgumentException("a field ends inside an escape: " + line);
        }
        field.append(switch (line.charAt(i)) {
          case ',' -> ',';
          case '\\' -> '\\';
          case 'n' -> '\n';
          case 'r' -> '\r';
          default -> throw new IllegalArgumentException("unknown escape in: " + line);
        });
      } else {
        field.append(c);
      }
    }
    fields.add(field.toString());
    return fields;
  }
}
