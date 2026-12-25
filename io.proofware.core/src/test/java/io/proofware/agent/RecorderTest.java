package io.proofware.agent;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.trace.TraceReader;
import io.proofware.trace.TraceRecord;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RecorderTest {
  private static final Object[] NO_ARGUMENTS = new Object[0];

  @TempDir
  Path directory;

  private final ProbeRegistry registry = new ProbeRegistry();

  /** Records what {@code events} cause and returns the closed trace. */
  private List<TraceRecord> record(Runnable events) throws IOException {
    Path file = directory.resolve("trace.jsonl");
    Recorder recorder = Recorder.start(registry, file);
    try {
      events.run();
    } finally {
      recorder.finish();
    }
    return TraceReader.read(file);
  }

  @Test
  void factCarriesItsWorldItsOrderAndItsCodeLocation() throws IOException {
    registry.symbols("Open", "Paid");
    registry.onEnter("shop.Till", "pay", (call, facts) -> {
      facts.world(call.self());
      facts.fact("Open");
      facts.fact("Paid", call.<String>arg(0));
    });
    Object till = new Object();

    List<TraceRecord> trace =
        record(() -> Recorder.enter("shop.Till pay", till, new Object[] {"order-1"}));

    assertThat(trace).hasSize(5);
    assertThat(trace.get(0)).isEqualTo(new TraceRecord.Bound(List.of("Open", "Paid")));
    assertThat(trace.get(1)).isEqualTo(new TraceRecord.WorldOpened(1,
        "RecorderTest#factCarriesItsWorldItsOrderAndItsCodeLocation"));
    TraceRecord.Fact open = (TraceRecord.Fact) trace.get(2);
    TraceRecord.Fact paid = (TraceRecord.Fact) trace.get(3);
    assertThat(open.world()).isEqualTo(1);
    assertThat(open.sequence()).isEqualTo(1);
    assertThat(open.symbol()).isEqualTo("Open");
    assertThat(open.names()).isEmpty();
    assertThat(open.site()).startsWith("io.proofware.agent.RecorderTest.").contains(":");
    assertThat(paid.sequence()).isEqualTo(2);
    assertThat(paid.names()).containsExactly("order-1");
    assertThat(paid.site()).isEqualTo(open.site());
    assertThat(trace.get(4)).isEqualTo(new TraceRecord.End(0, 0));
  }

  @Test
  void throwFactsFollowTheEntriesInUnwindingOrderAndSeeTheThrownObject() throws IOException {
    registry.symbols("Entered", "Ended");
    registry.onEnter("shop.Till", "outer", (call, facts) -> {
      facts.world(call.self());
      facts.fact("Entered", "outer");
    });
    registry.onEnter("shop.Till", "inner", (call, facts) -> facts.fact("Entered", "inner"));
    registry.onThrow("shop.Till", "inner", (call, facts) ->
        facts.fact("Ended", "inner", call.thrown().getMessage()));
    registry.onThrow("shop.Till", "outer", (call, facts) ->
        facts.fact("Ended", "outer", call.thrown().getMessage()));
    Object till = new Object();
    RuntimeException failure = new RuntimeException("refused");

    List<TraceRecord> trace = record(() -> {
      Object[] none = new Object[0];
      Recorder.enter("shop.Till outer", till, none);
      Recorder.enter("shop.Till inner", till, none);
      Recorder.thrown(failure, "shop.Till inner", till, none);
      Recorder.thrown(failure, "shop.Till outer", till, none);
    });

    List<String> facts = trace.stream().filter(TraceRecord.Fact.class::isInstance)
        .map(record -> (TraceRecord.Fact) record)
        .map(fact -> fact.symbol() + " " + String.join(" ", fact.names())).toList();
    assertThat(facts).containsExactly("Entered outer", "Entered inner", "Ended inner refused",
        "Ended outer refused");
    assertThat(trace).noneMatch(TraceRecord.Fault.class::isInstance);
  }

  @Test
  void eachKeyHasItsOwnWorldAndItsOwnOrder() throws IOException {
    registry.symbols("Open");
    registry.onEnter("shop.Till", "open", (call, facts) -> {
      facts.world(call.self());
      facts.fact("Open");
    });
    Object first = new Object();
    Object second = new Object();

    List<TraceRecord> trace = record(() -> {
      Recorder.enter("shop.Till open", first, NO_ARGUMENTS);
      Recorder.enter("shop.Till open", second, NO_ARGUMENTS);
      Recorder.enter("shop.Till open", first, NO_ARGUMENTS);
    });

    List<String> facts = new ArrayList<>();
    for (TraceRecord record : trace) {
      if (record instanceof TraceRecord.Fact fact) {
        facts.add("world " + fact.world() + " order " + fact.sequence());
      }
    }
    assertThat(facts).containsExactly("world 1 order 1", "world 2 order 1", "world 1 order 2");
    assertThat(trace.stream().filter(TraceRecord.WorldOpened.class::isInstance)).hasSize(2);
  }

  @Test
  void undeclaredSymbolIsRecordedAsFault() throws IOException {
    registry.symbols("Open");
    registry.onReturn("shop.Till", "open", (call, facts) -> {
      facts.world(call.self());
      facts.fact("Closed");
    });

    List<TraceRecord> trace =
        record(() -> Recorder.exit(null, "shop.Till open", new Object(), NO_ARGUMENTS));

    assertThat(trace).noneMatch(TraceRecord.Fact.class::isInstance);
    assertThat(trace).contains(new TraceRecord.Fault("probe failed at return shop.Till open: "
        + "java.lang.IllegalArgumentException: symbol not declared by the binding: Closed"));
    assertThat(trace.get(trace.size() - 1)).isEqualTo(new TraceRecord.End(0, 1));
  }

  @Test
  void factOutsideAnyWorldIsDroppedAndCounted() throws IOException {
    registry.symbols("Open");
    registry.onEnter("shop.Till", "open", (call, facts) -> {
      facts.fact("Open");
      facts.element("Order", "order-1");
    });

    List<TraceRecord> trace =
        record(() -> Recorder.enter("shop.Till open", new Object(), NO_ARGUMENTS));

    assertThat(trace).containsExactly(
        new TraceRecord.Bound(List.of("Open")), new TraceRecord.End(2, 0));
  }

  @Test
  void elementIsWrittenWithItsWorldAndSort() throws IOException {
    registry.onEnter("shop.Till", "open", (call, facts) -> {
      facts.world(call.self());
      facts.element("Order", "order-1");
    });

    List<TraceRecord> trace =
        record(() -> Recorder.enter("shop.Till open", new Object(), NO_ARGUMENTS));

    assertThat(trace).contains(new TraceRecord.Element(1, "Order", "order-1"));
  }

  @Test
  void objectKeepsOneNameAndSharesItWithNoOther() throws IOException {
    List<String> names = new ArrayList<>();
    Object first = new Object();
    Object second = new Object();
    registry.onEnter("shop.Till", "open", (call, facts) -> {
      names.add(facts.nameOf(first));
      names.add(facts.nameOf(second));
      names.add(facts.nameOf(first));
    });

    record(() -> Recorder.enter("shop.Till open", new Object(), NO_ARGUMENTS));

    assertThat(names).containsExactly("Object#1", "Object#2", "Object#1");
  }

  @Test
  void eventWithNoProbeWritesNothing() throws IOException {
    registry.onEnter("shop.Till", "open", (call, facts) -> facts.world(call.self()));

    List<TraceRecord> trace =
        record(() -> Recorder.exit(null, "shop.Till open", new Object(), NO_ARGUMENTS));

    assertThat(trace).containsExactly(
        new TraceRecord.Bound(List.of()), new TraceRecord.End(0, 0));
  }
}
