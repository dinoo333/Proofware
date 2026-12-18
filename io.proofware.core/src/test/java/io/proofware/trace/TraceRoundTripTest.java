package io.proofware.trace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TraceRoundTripTest {
  @TempDir
  Path directory;

  @Test
  void everyRecordIsReadBackAsItWasWritten() throws IOException {
    List<TraceRecord> written = List.of(
        new TraceRecord.Bound(List.of("Paid", "tillOf")),
        new TraceRecord.WorldOpened(1, "ShopTest#pays"),
        new TraceRecord.Element(1, "Order", "o \"quoted\" \\ back"),
        new TraceRecord.Fact(1, 1, "Paid", List.of("line\nbreak", "∀x"), "shop.Till.pay:10"),
        new TraceRecord.Fact(1, 2, "Open", List.of(), "?"),
        new TraceRecord.Fault("probe failed at return shop.Till pay: boom\ttab"),
        new TraceRecord.End(2, 1));
    Path file = directory.resolve("deep/er/trace.jsonl");

    try (TraceWriter writer = new TraceWriter(file)) {
      for (TraceRecord record : written) {
        writer.write(record);
      }
    }

    assertThat(TraceReader.read(file)).isEqualTo(written);
    assertThat(Files.readAllLines(file)).hasSize(written.size());
  }

  @Test
  void lineThatIsNoRecordIsRejectedWithItsNumber() throws IOException {
    Path file = directory.resolve("trace.jsonl");
    Files.writeString(file, "{\"t\":\"bound\",\"symbols\":[]}\n{\"t\":\"fact\",\"w\":1}\n");

    assertThatThrownBy(() -> TraceReader.read(file))
        .isInstanceOf(TraceFormatException.class)
        .hasMessageContaining("line 2")
        .hasMessageContaining("\"seq\"");
  }

  @Test
  void textThatIsNotJsonIsRejected() throws IOException {
    Path file = directory.resolve("trace.jsonl");
    Files.writeString(file, "not a trace\n");

    assertThatThrownBy(() -> TraceReader.read(file))
        .isInstanceOf(TraceFormatException.class)
        .hasMessageContaining("line 1");
  }
}
