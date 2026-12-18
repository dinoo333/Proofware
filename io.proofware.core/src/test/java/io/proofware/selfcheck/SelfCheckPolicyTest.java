package io.proofware.selfcheck;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Checker;
import io.proofware.check.Report;
import io.proofware.model.Model;
import io.proofware.model.ModelException;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import io.proofware.trace.TraceRecord;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SelfCheckPolicyTest {
  private interface Order {}

  private static final Sort<Order> ORDER = sort("t.V1", "Order");
  private static final Pred2<State, Order> PAID = pred("t.V2", "Paid", STATE, ORDER);
  private static final Pred2<State, Order> SHIPPED = pred("t.V3", "Shipped", STATE, ORDER);
  private static final Pred2<State, Order> REFUNDED = pred("t.V4", "Refunded", STATE, ORDER);
  private static final Var<State> S = STATE.var("s");
  private static final Var<Order> O = ORDER.var("o");
  private static final Model SHOP = Model.of(List.of(ORDER, PAID, SHIPPED, REFUNDED),
      List.of(axiom("t.A1").forAll(S, O).holds(SHIPPED.of(S, O).implies(PAID.of(S, O)))
          .gloss("Only a paid order is shipped.")));

  @TempDir
  Path directory;

  private static Report check(List<String> bound, TraceRecord... records) {
    List<TraceRecord> trace = new ArrayList<>();
    trace.add(new TraceRecord.Bound(bound));
    trace.add(new TraceRecord.WorldOpened(1, "ShopTest#run"));
    trace.addAll(List.of(records));
    if (!(trace.getLast() instanceof TraceRecord.End)) {
      trace.add(new TraceRecord.End(0, 0));
    }
    return Checker.check(SHOP, trace);
  }

  private static TraceRecord.Fact fact(int sequence, String symbol) {
    return new TraceRecord.Fact(1, sequence, symbol, List.of("o1"), "shop.Till.act:1");
  }

  private static Report clean() {
    return check(List.of("Paid", "Shipped"), fact(1, "Paid"), fact(2, "Shipped"));
  }

  @Test
  void cleanReportFailsNothing() {
    assertThat(SelfCheckPolicy.failures(clean(), Map.of())).isEmpty();
  }

  @Test
  void violatedAxiomFailsTheBuild() {
    Report report = check(List.of("Paid", "Shipped"), fact(1, "Shipped"), fact(2, "Paid"));

    assertThat(SelfCheckPolicy.failures(report, Map.of()))
        .singleElement().asString().startsWith("t.A1 is VIOLATED: ");
  }

  @Test
  void notBoundAxiomFailsTheBuild() {
    Report report = check(List.of("Shipped"), fact(1, "Shipped"));

    assertThat(SelfCheckPolicy.failures(report, Map.of()))
        .containsExactly("t.A1 is NOT BOUND: Paid");
  }

  @Test
  void notExercisedAxiomFailsTheBuild() {
    Report report = check(List.of("Paid", "Shipped"), fact(1, "Paid"));

    assertThat(SelfCheckPolicy.failures(report, Map.of("Shipped", "no reason needed here")))
        .containsExactly("t.A1 is NOT EXERCISED: premise never true; first part never met: "
            + "Shipped(s,o)");
  }

  @Test
  void modelOrTraceThatCannotBeUsedFailsTheBuild() {
    Path missing = directory.resolve("missing.jsonl");

    assertThat(SelfCheckPolicy.judge(() -> SHOP, missing, Map.of()).failures())
        .singleElement().asString()
        .startsWith("the input of the self-check cannot be used: "
            + "java.nio.file.NoSuchFileException");
    assertThat(SelfCheckPolicy.judge(() -> {
      throw new ModelException("variable o is not bound by a quantifier in axiom t.A1");
    }, missing, Map.of()).failures())
        .containsExactly("the input of the self-check cannot be used: io.proofware.model."
            + "ModelException: variable o is not bound by a quantifier in axiom t.A1");
  }

  @Test
  void recorderFaultFailsTheBuild() {
    Report report = check(List.of("Paid", "Shipped"), new TraceRecord.Fault("probe failed"),
        fact(1, "Paid"), fact(2, "Shipped"));

    assertThat(SelfCheckPolicy.failures(report, Map.of()))
        .containsExactly("the trace holds a recorder fault: probe failed");
  }

  @Test
  void neverTrueSymbolWithoutReasonFailsTheBuild() {
    Report report = check(List.of("Paid", "Shipped", "Refunded"), fact(1, "Paid"),
        fact(2, "Shipped"));

    assertThat(SelfCheckPolicy.failures(report, Map.of())).containsExactly(
        "bound symbol Refunded was never true, and no reason is written down");
    assertThat(SelfCheckPolicy.failures(report, Map.of("Refunded", "no test refunds"))).isEmpty();
    assertThat(report.neverTrue()).containsExactly("Refunded");
  }

  @Test
  void staleReasonFailsTheBuild() {
    Report report = clean();

    assertThat(SelfCheckPolicy.failures(report, Map.of("Paid", "was never paid"))).containsExactly(
        "the written reason for Paid is stale: Paid is true in some world or is no longer bound");
    assertThat(SelfCheckPolicy.failures(report, Map.of("Refunded", "not bound"))).containsExactly(
        "the written reason for Refunded is stale: Refunded is true in some world or is no longer "
            + "bound");
  }
}
