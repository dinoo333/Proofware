package io.proofware.check;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Writes the machine report: the Report of one check and its exit status, as CSV rows.
 *
 * <p>Each row ends with a line feed. Fields are separated by a comma. In a field, a comma is
 * written {@code \,}, a backslash {@code \\}, a line feed {@code \n} and a carriage return
 * {@code \r}. No other character is escaped.
 */
final class MachineReport {
  /** The end of the name of every machine report. */
  static final String SUFFIX = "-report.csv";

  private static final DateTimeFormatter TIME =
      DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS").withZone(ZoneOffset.UTC);

  /** The last millisecond used in a name, per reports directory, in this JVM. */
  private static final Map<Path, Long> LAST = new HashMap<>();

  private MachineReport() {}

  /** Returns the rows of a check that produced {@code report} and ends with {@code status}. */
  static List<List<String>> rows(Report report, int status) {
    List<List<String>> rows = new ArrayList<>();
    rows.add(List.of("exit status", Integer.toString(status)));
    rows.add(List.of("trace", report.closed() ? "closed" : "not closed"));
    rows.add(List.of("worlds", Integer.toString(report.worlds())));
    if (report.closed()) {
      rows.add(List.of("facts dropped outside a world", Integer.toString(report.dropped())));
      rows.add(List.of("probe failures", Integer.toString(report.probeFailures())));
    }
    report.faults().forEach(fault -> rows.add(List.of("recorder fault", fault)));
    report.bound().forEach(symbol -> rows.add(List.of("bound symbol", symbol)));
    report.neverTrue().forEach(symbol -> rows.add(List.of("bound symbol never true", symbol)));
    report.segments().entrySet().stream().sorted(Map.Entry.comparingByKey()).forEach(segment ->
        rows.add(List.of("segment", Integer.toString(segment.getKey()),
            Report.numbers(segment.getValue()))));
    for (Verdict verdict : Verdict.values()) {
      rows.add(List.of("verdict count", verdict.label(), Long.toString(report.count(verdict))));
    }
    rows.add(List.of("violation found", Boolean.toString(report.violated())));
    rows.add(List.of("result unreliable", Boolean.toString(report.unreliable())));
    for (Report.Entry entry : report.entries()) {
      List<String> row = new ArrayList<>(List.of("axiom", entry.id(), entry.verdict().label()));
      row.addAll(entry.lines());
      rows.add(row);
    }
    return rows;
  }

  /** Returns the rows of a check whose input cannot be used: the cause and exit status 2. */
  static List<List<String>> rows(String cause) {
    return List.of(List.of("exit status", Integer.toString(Main.UNREADABLE)),
        List.of("cause", cause));
  }

  /** Returns the rows as CSV text. */
  static String csv(List<List<String>> rows) {
    StringBuilder text = new StringBuilder();
    for (List<String> row : rows) {
      for (int i = 0; i < row.size(); i++) {
        if (i > 0) {
          text.append(',');
        }
        text.append(escape(row.get(i)));
      }
      text.append('\n');
    }
    return text.toString();
  }

  static String escape(String field) {
    StringBuilder text = new StringBuilder(field.length());
    for (char c : field.toCharArray()) {
      switch (c) {
        case '\\' -> text.append("\\\\");
        case ',' -> text.append("\\,");
        case '\n' -> text.append("\\n");
        case '\r' -> text.append("\\r");
        default -> text.append(c);
      }
    }
    return text.toString();
  }

  /** Returns the file name for {@code millis} and {@code pid}. */
  static String name(long millis, long pid) {
    return TIME.format(Instant.ofEpochMilli(millis)) + "-" + pid + SUFFIX;
  }

  /** Returns the name of the temporary file of {@code name}; it does not end in the suffix. */
  static String temporaryPrefix(String name) {
    return "." + name.substring(0, name.length() - SUFFIX.length()) + "-";
  }

  /**
   * Writes {@code rows} to a new machine report in {@code directory} and returns its absolute path.
   *
   * <p>The rows go to a temporary file in {@code directory}, which is then moved to its final name
   * with {@code ATOMIC_MOVE}. On failure the temporary file is removed.
   *
   * @throws IOException when the directory cannot be created, the file cannot be written or moved,
   *     or the path holds a line break
   */
  static Path write(Path directory, Clock clock, long pid, List<List<String>> rows)
      throws IOException {
    Path absolute = directory.toAbsolutePath().normalize();
    if (absolute.toString().indexOf('\n') >= 0 || absolute.toString().indexOf('\r') >= 0) {
      throw new IOException("its path holds a line break: " + escape(absolute.toString()));
    }
    Files.createDirectories(absolute);
    String name = name(next(absolute, clock.millis()), pid);
    Path temporary = Files.createTempFile(absolute, temporaryPrefix(name), ".tmp");
    try {
      Files.writeString(temporary, csv(rows), StandardCharsets.UTF_8);
      return Files.move(temporary, absolute.resolve(name), StandardCopyOption.ATOMIC_MOVE);
    } finally {
      Files.deleteIfExists(temporary);
    }
  }

  /** Returns a millisecond not used in {@code directory}: the clock, or one past the last. */
  private static long next(Path directory, long millis) {
    synchronized (LAST) {
      long used = Math.max(millis, LAST.getOrDefault(directory, Long.MIN_VALUE + 1) + 1);
      LAST.put(directory, used);
      return used;
    }
  }
}
