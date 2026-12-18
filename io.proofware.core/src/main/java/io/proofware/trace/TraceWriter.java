package io.proofware.trace;

import java.io.Closeable;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes a trace, one record per line. Each record is flushed, so a killed run keeps its lines. */
public final class TraceWriter implements Closeable {
  private final Writer out;

  /** Creates or replaces {@code file}, creating its directory when needed. */
  public TraceWriter(Path file) throws IOException {
    Path directory = file.toAbsolutePath().getParent();
    if (directory != null) {
      Files.createDirectories(directory);
    }
    this.out = Files.newBufferedWriter(file, StandardCharsets.UTF_8);
  }

  /** Appends one record. */
  public synchronized void write(TraceRecord record) throws IOException {
    out.write(line(record));
    out.write('\n');
    out.flush();
  }

  @Override
  public synchronized void close() throws IOException {
    out.close();
  }

  static String line(TraceRecord record) {
    return switch (record) {
      case TraceRecord.Bound bound ->
          "{\"t\":\"bound\",\"symbols\":" + Json.array(bound.symbols()) + "}";
      case TraceRecord.WorldOpened world ->
          "{\"t\":\"world\",\"w\":" + world.world() + ",\"test\":" + Json.quote(world.test()) + "}";
      case TraceRecord.Element element ->
          "{\"t\":\"elem\",\"w\":" + element.world() + ",\"sort\":" + Json.quote(element.sort())
              + ",\"id\":" + Json.quote(element.name()) + "}";
      case TraceRecord.Fact fact ->
          "{\"t\":\"fact\",\"w\":" + fact.world() + ",\"seq\":" + fact.sequence()
              + ",\"p\":" + Json.quote(fact.symbol()) + ",\"a\":" + Json.array(fact.names())
              + ",\"at\":" + Json.quote(fact.site()) + "}";
      case TraceRecord.Fault fault -> "{\"t\":\"fault\",\"text\":" + Json.quote(fault.text()) + "}";
      case TraceRecord.End end ->
          "{\"t\":\"end\",\"dropped\":" + end.dropped() + ",\"probeFailures\":"
              + end.probeFailures() + "}";
    };
  }
}
