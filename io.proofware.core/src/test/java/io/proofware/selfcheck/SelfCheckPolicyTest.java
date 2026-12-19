package io.proofware.selfcheck;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.trace.TraceRecord;
import io.proofware.trace.TraceWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SelfCheckPolicyTest {
  private static final String SHOP = ShopModel.class.getName();

  @TempDir
  Path directory;

  private Path trace(List<String> bound, TraceRecord... records) throws IOException {
    List<TraceRecord> trace = new ArrayList<>();
    trace.add(new TraceRecord.Bound(bound));
    trace.add(new TraceRecord.WorldOpened(1, "ShopTest#run"));
    trace.addAll(List.of(records));
    if (!(trace.getLast() instanceof TraceRecord.End)) {
      trace.add(new TraceRecord.End(0, 0));
    }
    Path file = directory.resolve("trace.jsonl");
    try (TraceWriter writer = new TraceWriter(file)) {
      for (TraceRecord record : trace) {
        writer.write(record);
      }
    }
    return file;
  }

  private static TraceRecord.Fact fact(int sequence, String symbol) {
    return new TraceRecord.Fact(1, sequence, symbol, List.of("o1"), "shop.Till.act:1");
  }

  private Path clean() throws IOException {
    return trace(List.of("Paid", "Shipped"), fact(1, "Paid"), fact(2, "Shipped"));
  }

  private static List<String> failures(Path trace, Map<String, String> reasons) {
    return SelfCheckPolicy.judge(SHOP, trace, reasons).failures();
  }

  @Test
  void cleanReportFailsNothing() throws IOException {
    SelfCheckPolicy.Outcome outcome = SelfCheckPolicy.judge(SHOP, clean(), Map.of());

    assertThat(outcome.failures()).isEmpty();
    assertThat(outcome.report()).startsWith("trace: 1 worlds")
        .contains("result: no violation found in this trace");
  }

  @Test
  void violatedAxiomFailsTheBuild() throws IOException {
    Path trace = trace(List.of("Paid", "Shipped"), fact(1, "Shipped"), fact(2, "Paid"));

    assertThat(failures(trace, Map.of()))
        .singleElement().asString().startsWith("t.A1 is VIOLATED: ");
  }

  @Test
  void notBoundAxiomFailsTheBuild() throws IOException {
    Path trace = trace(List.of("Shipped"), fact(1, "Shipped"));

    assertThat(failures(trace, Map.of())).containsExactly("t.A1 is NOT BOUND: Paid");
  }

  @Test
  void notExercisedAxiomFailsTheBuild() throws IOException {
    Path trace = trace(List.of("Paid", "Shipped"), fact(1, "Paid"));

    assertThat(failures(trace, Map.of("Shipped", "no reason needed here")))
        .containsExactly("t.A1 is NOT EXERCISED: premise never true; first part never met: "
            + "Shipped(s,o)");
  }

  @Test
  void modelOrTraceThatCannotBeUsedFailsTheBuild() {
    Path missing = directory.resolve("missing.jsonl");

    SelfCheckPolicy.Outcome noTrace = SelfCheckPolicy.judge(SHOP, missing, Map.of());
    assertThat(noTrace.report()).isEmpty();
    assertThat(noTrace.failures()).containsExactly(
        "the input of the self-check cannot be used: proofware: cannot read " + missing);
    assertThat(SelfCheckPolicy.judge(ShopModel.Rejected.class.getName(), missing, Map.of())
        .failures()).containsExactly("the input of the self-check cannot be used: proofware: the "
            + "model is rejected: variable o is not bound by a quantifier in axiom t.A1");
  }

  @Test
  void recorderFaultFailsTheBuild() throws IOException {
    Path trace = trace(List.of("Paid", "Shipped"), new TraceRecord.Fault("probe failed, twice"),
        fact(1, "Paid"), fact(2, "Shipped"));

    assertThat(failures(trace, Map.of()))
        .containsExactly("the trace holds a recorder fault: probe failed, twice");
    CheckRun noUnreliableRow = new CheckRun(0, "", "", directory, List.of());
    assertThat(SelfCheckPolicy.failures(noUnreliableRow, Map.of())).containsExactly(
        "the machine report has 0 \"result unreliable\" rows; expected exactly 1");
  }

  @Test
  void neverTrueSymbolWithoutReasonFailsTheBuild() throws IOException {
    Path trace = trace(List.of("Paid", "Shipped", "Refunded"), fact(1, "Paid"),
        fact(2, "Shipped"));

    assertThat(failures(trace, Map.of())).containsExactly(
        "bound symbol Refunded was never true, and no reason is written down");
    assertThat(failures(trace, Map.of("Refunded", "no test refunds"))).isEmpty();
    assertThat(CheckRun.of(SHOP, trace.toString()).values("bound symbol never true"))
        .containsExactly("Refunded");
  }

  @Test
  void staleReasonFailsTheBuild() throws IOException {
    Path trace = clean();

    assertThat(failures(trace, Map.of("Paid", "was never paid"))).containsExactly(
        "the written reason for Paid is stale: Paid is true in some world or is no longer bound");
    assertThat(failures(trace, Map.of("Refunded", "not bound"))).containsExactly(
        "the written reason for Refunded is stale: Refunded is true in some world or is no longer "
            + "bound");
  }

  @Test
  void machineReportFieldsAreDecoded() {
    assertThat(CheckRun.rows("recorder fault,a\\,b \\\\ c\\nd\\re\naxiom,t.A1,HELD,x\n"))
        .containsExactly(List.of("recorder fault", "a,b \\ c\nd\re"),
            List.of("axiom", "t.A1", "HELD", "x"));
    assertThat(CheckRun.rows("")).isEmpty();
  }
}
