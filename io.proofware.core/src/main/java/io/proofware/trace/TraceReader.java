package io.proofware.trace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Reads a trace file back into its records. */
public final class TraceReader {

  private TraceReader() {}

  /**
   * Reads every record of {@code file}, in order.
   *
   * @throws IOException when the file cannot be read
   * @throws TraceFormatException when a line is not a trace record
   */
  public static List<TraceRecord> read(Path file) throws IOException {
    List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8);
    List<TraceRecord> records = new ArrayList<>();
    for (int i = 0; i < lines.size(); i++) {
      if (lines.get(i).isBlank()) {
        continue;
      }
      try {
        records.add(record(Json.object(lines.get(i))));
      } catch (IllegalArgumentException failure) {
        throw new TraceFormatException("line " + (i + 1) + ": " + failure.getMessage());
      }
    }
    return records;
  }

  private static TraceRecord record(Map<String, Object> line) {
    String type = string(line, "t");
    return switch (type) {
      case "bound" -> new TraceRecord.Bound(strings(line, "symbols"));
      case "world" -> new TraceRecord.WorldOpened(number(line, "w"), string(line, "test"));
      case "elem" ->
          new TraceRecord.Element(number(line, "w"), string(line, "sort"), string(line, "id"));
      case "fact" ->
          new TraceRecord.Fact(number(line, "w"), number(line, "seq"), string(line, "p"),
              strings(line, "a"), string(line, "at"));
      case "fault" -> new TraceRecord.Fault(string(line, "text"));
      case "end" -> new TraceRecord.End(number(line, "dropped"), number(line, "probeFailures"));
      default -> throw new IllegalArgumentException("unknown record type " + type);
    };
  }

  private static String string(Map<String, Object> line, String key) {
    if (line.get(key) instanceof String value) {
      return value;
    }
    throw new IllegalArgumentException("\"" + key + "\" is missing or is not text");
  }

  private static int number(Map<String, Object> line, String key) {
    if (line.get(key) instanceof Long value) {
      if (value < Integer.MIN_VALUE || value > Integer.MAX_VALUE) {
        throw new IllegalArgumentException("\"" + key + "\" is a number that cannot be read: it "
            + "does not fit in 32 bits");
      }
      return (int) (long) value;
    }
    throw new IllegalArgumentException("\"" + key + "\" is missing or is not a number");
  }

  private static List<String> strings(Map<String, Object> line, String key) {
    if (line.get(key) instanceof List<?> values) {
      List<String> out = new ArrayList<>();
      for (Object value : values) {
        if (!(value instanceof String text)) {
          throw new IllegalArgumentException("\"" + key + "\" holds a value that is not text");
        }
        out.add(text);
      }
      return List.copyOf(out);
    }
    throw new IllegalArgumentException("\"" + key + "\" is missing or is not a list");
  }
}
