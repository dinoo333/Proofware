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

  private static String lineWith(String key, long number) {
    return switch (key) {
      case "w" -> "{\"t\":\"world\",\"w\":" + number + ",\"test\":\"T#t\"}";
      case "seq" -> "{\"t\":\"fact\",\"w\":1,\"seq\":" + number
          + ",\"p\":\"P\",\"a\":[],\"at\":\"x\"}";
      case "dropped" -> "{\"t\":\"end\",\"dropped\":" + number + ",\"probeFailures\":0}";
      default -> "{\"t\":\"end\",\"dropped\":0,\"probeFailures\":" + number + "}";
    };
  }

  private List<TraceRecord> read(String... lines) throws IOException {
    Path file = directory.resolve("trace.jsonl");
    Files.writeString(file, String.join("\n", lines) + "\n");
    return TraceReader.read(file);
  }

  @Test
  void numbersAtTheEdgeOfAnIntAreReadForEveryKey() throws IOException {
    for (String key : List.of("w", "seq", "dropped", "probeFailures")) {
      assertThat(read(lineWith(key, Integer.MAX_VALUE))).as(key + " max").hasSize(1);
      assertThat(read(lineWith(key, Integer.MIN_VALUE))).as(key + " min").hasSize(1);
    }
    assertThat(read(lineWith("w", Integer.MAX_VALUE))).containsExactly(
        new TraceRecord.WorldOpened(Integer.MAX_VALUE, "T#t"));
    assertThat(read(lineWith("dropped", Integer.MIN_VALUE))).containsExactly(
        new TraceRecord.End(Integer.MIN_VALUE, 0));
  }

  @Test
  void numberBeyondAnIntIsRejectedWithItsLineAndItsKey() {
    for (String key : List.of("w", "seq", "dropped", "probeFailures")) {
      for (long beyond : new long[] {Integer.MAX_VALUE + 1L, Integer.MIN_VALUE - 1L,
          99999999999L, Long.MAX_VALUE}) {
        assertThatThrownBy(() -> read("{\"t\":\"bound\",\"symbols\":[]}", lineWith(key, beyond)))
            .as(key + " " + beyond).isInstanceOf(TraceFormatException.class)
            .hasMessageContaining("line 2: \"" + key + "\" is a number that cannot be read");
      }
    }
  }

  private static String nested(int levels) {
    return "{\"t\":\"bound\",\"symbols\":[]" + ",\"x\":" + "[".repeat(levels - 1)
        + "]".repeat(levels - 1) + "}";
  }

  @Test
  void nestingAtTheLimitIsReadAndOneLevelMoreIsRejected() {
    assertThat(Json.DEFAULT_DEPTH).isEqualTo(8);
    for (int limit : new int[] {1, 2, 3, 8}) {
      String atLimit = "[".repeat(limit - 1);
      String text = limit == 1 ? "{}" : "{\"k\":" + atLimit + "]".repeat(limit - 1) + "}";
      assertThat(Json.object(text, limit)).as("limit " + limit).isNotNull();
      String over = "{\"k\":" + "[".repeat(limit) + "]".repeat(limit) + "}";
      assertThatThrownBy(() -> Json.object(over, limit)).as("limit " + limit)
          .isInstanceOf(IllegalArgumentException.class)
          .hasMessageStartingWith("nesting is deeper than " + limit + " levels at column ");
    }
  }

  @Test
  void defaultNestingIsEightLevelsThroughJsonObject() {
    assertThat(Json.object(nested(8))).isNotNull();
    assertThatThrownBy(() -> Json.object(nested(9)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("nesting is deeper than 8 levels at column 38");
  }

  @Test
  void siblingsAtTheSameLevelDoNotAddUp() {
    assertThat(Json.object("{\"a\":[[1],[2],[3]],\"b\":{\"c\":[[]]},\"d\":[]}", 4)).hasSize(3);
    assertThatThrownBy(() -> Json.object("{\"a\":[[1],[2],[3]],\"b\":{\"c\":[[]]}}", 3))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void limitBelowOneIsRejected() {
    assertThatThrownBy(() -> Json.object("{}", 0)).isInstanceOf(IllegalArgumentException.class);
    assertThat(Json.object("{}", 1)).isEmpty();
  }

  @Test
  void lineThatNestsTooDeepIsRejectedWithItsNumberAndNothingIsDropped() throws IOException {
    Path file = directory.resolve("trace.jsonl");
    Files.writeString(file, "{\"t\":\"bound\",\"symbols\":[]}\n" + nested(9) + "\n");

    assertThatThrownBy(() -> TraceReader.read(file))
        .isInstanceOf(TraceFormatException.class)
        .hasMessageStartingWith("line 2: nesting is deeper than 8 levels");
  }
}
