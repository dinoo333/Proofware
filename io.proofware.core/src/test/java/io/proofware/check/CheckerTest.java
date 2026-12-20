package io.proofware.check;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.constant;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.forAll;
import static io.proofware.model.Dsl.func;
import static io.proofware.model.Dsl.not;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.proofware.model.Const;
import io.proofware.model.Def2;
import io.proofware.model.Func1;
import io.proofware.model.Model;
import io.proofware.model.Pred1;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import io.proofware.trace.TraceRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class CheckerTest {
  private static final String PAY = "shop.Till.pay:10";
  private static final String SHIP = "shop.Till.ship:20";

  private interface Order {}

  private interface Till {}

  private static final Sort<Order> ORDER = sort("shop.V2", "Order");
  private static final Sort<Till> TILL = sort("shop.V3", "Till");
  private static final Pred2<State, Order> PAID = pred("shop.V4", "Paid", STATE, ORDER);
  private static final Pred2<State, Order> SHIPPED = pred("shop.V5", "Shipped", STATE, ORDER);
  private static final Func1<Order, Till> TILL_OF = func("shop.V6", "tillOf", ORDER, TILL);
  private static final Const<Till> MAIN_TILL = constant("shop.V7", "mainTill", TILL);
  private static final Pred2<State, Order> REFUNDED = pred("shop.V8", "Refunded", STATE, ORDER);
  private static final Pred2<State, Order> AUDITED = pred("shop.V9", "Audited", STATE, ORDER);
  private static final Var<State> S = STATE.var("s");
  private static final Var<Order> O = ORDER.var("o");
  private static final Def2<State, Order> DONE =
      def("shop.V10", "Done", S, O, PAID.of(S, O).and(SHIPPED.of(S, O)));
  private static final Pred1<Order> KNOWN = pred("shop.V11", "Known", ORDER);

  private static final Model SHOP = Model.of(
      List.of(ORDER, TILL, PAID, SHIPPED, TILL_OF, MAIN_TILL, REFUNDED, AUDITED, DONE, KNOWN),
      List.of(
          axiom("shop.A1").forAll(S, O).holds(SHIPPED.of(S, O).implies(PAID.of(S, O)))
              .gloss("Only a paid order is shipped."),
          axiom("shop.A2").forAll(S, O).holds(PAID.of(S, O).implies(TILL_OF.of(O).eq(MAIN_TILL)))
              .gloss("Every paid order is paid at the main till."),
          axiom("shop.A3").forAll(S, O).holds(REFUNDED.of(S, O).implies(PAID.of(S, O)))
              .gloss("Only a paid order is refunded."),
          axiom("shop.A4").forAll(S, O)
              .holds(AUDITED.of(S, O).and(PAID.of(S, O)).implies(DONE.of(S, O)))
              .gloss("An audited paid order is done.")));

  /** Two worlds: an order paid then shipped, and an order shipped before it was paid. */
  private static List<TraceRecord> shopTrace() {
    List<TraceRecord> trace = new ArrayList<>();
    trace.add(new TraceRecord.Bound(
        List.of("Paid", "Shipped", "tillOf", "mainTill", "Audited", "Known")));
    trace.add(new TraceRecord.WorldOpened(1, "?"));
    trace.add(new TraceRecord.WorldOpened(1, "ShopTest#paysThenShips"));
    trace.add(new TraceRecord.Fact(1, 1, "mainTill", List.of("till-1"), "shop.Shop.<init>:5"));
    trace.add(new TraceRecord.Fact(1, 2, "tillOf", List.of("o1", "till-1"), PAY));
    trace.add(new TraceRecord.Fact(1, 3, "Paid", List.of("o1"), PAY));
    trace.add(new TraceRecord.Fact(1, 4, "Shipped", List.of("o1"), SHIP));
    trace.add(new TraceRecord.WorldOpened(2, "ShopHuntTest#shipsBeforePaying"));
    trace.add(new TraceRecord.Fact(2, 1, "mainTill", List.of("till-1"), "shop.Shop.<init>:5"));
    trace.add(new TraceRecord.Fact(2, 2, "Shipped", List.of("o2"), SHIP));
    trace.add(new TraceRecord.Fact(2, 3, "tillOf", List.of("o2", "till-1"), PAY));
    trace.add(new TraceRecord.Fact(2, 4, "Paid", List.of("o2"), PAY));
    trace.add(new TraceRecord.End(0, 0));
    return trace;
  }

  private static List<TraceRecord> trace(List<String> bound, TraceRecord... records) {
    List<TraceRecord> trace = new ArrayList<>();
    trace.add(new TraceRecord.Bound(bound));
    trace.addAll(List.of(records));
    trace.add(new TraceRecord.End(0, 0));
    return trace;
  }

  private static TraceRecord.Fact fact(int sequence, String symbol, String... names) {
    return new TraceRecord.Fact(1, sequence, symbol, List.of(names), "shop.Till.act:" + sequence);
  }

  @Test
  void everyAxiomGetsExactlyOneVerdict() {
    Report report = Checker.check(SHOP, shopTrace(), Set.of());

    assertThat(report.entries()).extracting(Report.Entry::id).containsExactly(
        "shop.A1", "shop.A2", "shop.A3", "shop.A4");
    assertThat(report.entries()).extracting(Report.Entry::verdict).containsExactly(
        Verdict.VIOLATED, Verdict.HELD, Verdict.NOT_BOUND, Verdict.NOT_EXERCISED);
    assertThat(report.worlds()).isEqualTo(2);
    assertThat(report.violated()).isTrue();
    assertThat(report.unreliable()).isFalse();
  }

  @Test
  void violationNamesTestValuesAndCodeLocations() {
    Report.Entry entry = Checker.check(SHOP, shopTrace(), Set.of()).entry("shop.A1");

    assertThat(entry.verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(entry.lines()).containsExactly(
        "in 1 of 2 worlds; first: ShopHuntTest#shipsBeforePaying",
        "s=2  o=o2",
        "Shipped at " + SHIP,
        "Paid at " + PAY);
  }

  @Test
  void heldAxiomSaysInHowManyWorldsItsPremiseWasTrue() {
    Report.Entry entry = Checker.check(SHOP, shopTrace(), Set.of()).entry("shop.A2");

    assertThat(entry.verdict()).isEqualTo(Verdict.HELD);
    assertThat(entry.lines()).containsExactly("premise true in 2 of 2 worlds");
  }

  @Test
  void unmetPremiseIsNotExercisedAndNamesTheUnmetPart() {
    Report audited = Checker.check(SHOP, shopTrace(), Set.of());
    Report auditedUnpaid = Checker.check(SHOP, trace(List.of("Paid", "Shipped", "Audited"),
        fact(1, "Audited", "o1")), Set.of());

    assertThat(audited.entry("shop.A4").verdict()).isEqualTo(Verdict.NOT_EXERCISED);
    assertThat(audited.entry("shop.A4").lines())
        .containsExactly("premise never true; first part never met: Audited(s,o)");
    assertThat(auditedUnpaid.entry("shop.A4").verdict()).isEqualTo(Verdict.NOT_EXERCISED);
    assertThat(auditedUnpaid.entry("shop.A4").lines())
        .containsExactly("premise never true; first part never met: Paid(s,o)");
  }

  @Test
  void unboundSymbolIsNotBoundAndListed() {
    Report.Entry entry = Checker.check(SHOP, shopTrace(), Set.of()).entry("shop.A3");

    assertThat(entry.verdict()).isEqualTo(Verdict.NOT_BOUND);
    assertThat(entry.lines()).containsExactly("Refunded");
  }

  @Test
  void boundSymbolThatWasNeverTrueIsNamed() {
    Report report = Checker.check(SHOP, shopTrace(), Set.of());

    assertThat(report.neverTrue()).containsExactly("Audited", "Known");
    assertThat(report.text()).contains("bound symbols never true in any world: Audited, Known\n");
  }

  @Test
  void namedAxiomsGetOneVerdictEachAndNoOtherAxiomGetsOne() {
    Report report = Checker.check(SHOP, shopTrace(), Set.of("shop.A4", "shop.A2"));

    assertThat(report.entries()).extracting(Report.Entry::id)
        .containsExactly("shop.A2", "shop.A4");
    assertThat(report.entries()).extracting(Report.Entry::verdict)
        .containsExactly(Verdict.HELD, Verdict.NOT_EXERCISED);
  }

  @Test
  void fluentHoldsOnlyFromTheStateOfItsFact() {
    List<String> bound = List.of("Paid", "Shipped");

    Report paidFirst = Checker.check(SHOP, trace(bound,
        fact(1, "Paid", "o1"), fact(2, "Shipped", "o1")), Set.of("shop.A1"));
    Report shippedFirst = Checker.check(SHOP, trace(bound,
        fact(1, "Shipped", "o1"), fact(2, "Paid", "o1")), Set.of("shop.A1"));

    assertThat(paidFirst.entry("shop.A1").verdict()).isEqualTo(Verdict.HELD);
    assertThat(shippedFirst.entry("shop.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(shippedFirst.entry("shop.A1").lines()).contains("s=1  o=o1");
  }

  @Test
  void definitionIsReplacedByItsFormula() {
    List<String> bound = List.of("Paid", "Shipped", "Audited");

    Report auditedLast = Checker.check(SHOP, trace(bound,
        fact(1, "Paid", "o1"), fact(2, "Shipped", "o1"), fact(3, "Audited", "o1")), Set.of());
    Report auditedEarly = Checker.check(SHOP, trace(bound,
        fact(1, "Paid", "o1"), fact(2, "Audited", "o1"), fact(3, "Shipped", "o1")), Set.of());

    assertThat(auditedLast.entry("shop.A4").verdict()).isEqualTo(Verdict.HELD);
    assertThat(auditedEarly.entry("shop.A4").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(auditedEarly.entry("shop.A4").lines()).contains("s=2  o=o1");
  }

  @Test
  void functionWithNoValueMakesItsComparisonFalse() {
    Report report = Checker.check(SHOP, trace(List.of("Paid", "tillOf", "mainTill"),
        fact(1, "mainTill", "till-1"), fact(2, "Paid", "o1")), Set.of());

    assertThat(report.entry("shop.A2").verdict()).isEqualTo(Verdict.VIOLATED);
  }

  @Test
  void elementIsAnIndividualOfItsSort() {
    Model known = Model.of(List.of(ORDER, KNOWN),
        List.of(axiom("t.A1").forAll(O).holds(KNOWN.of(O)).gloss("Every order is known.")));

    Report noOrder = Checker.check(known, trace(List.of("Known")), Set.of());
    Report knownOrder = Checker.check(known, trace(List.of("Known"), fact(1, "Known", "o1")),
        Set.of());
    Report unknownOrder = Checker.check(known, trace(List.of("Known"),
        fact(1, "Known", "o1"), new TraceRecord.Element(1, "Order", "o9")), Set.of());

    assertThat(noOrder.entry("t.A1").verdict()).isEqualTo(Verdict.NOT_EXERCISED);
    assertThat(noOrder.entry("t.A1").lines())
        .containsExactly("no world gives the variables a value");
    assertThat(knownOrder.entry("t.A1").verdict()).isEqualTo(Verdict.HELD);
    assertThat(knownOrder.entry("t.A1").lines()).containsExactly("evaluated in 1 of 1 worlds");
    assertThat(unknownOrder.entry("t.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(unknownOrder.entry("t.A1").lines()).contains("o=o9");
  }

  @Test
  void quantifierInsidePremiseRangesOverTheWorld() {
    Sort<Jar> jar = sort("t.V2", "Jar");
    Sort<Klass> klass = sort("t.V3", "Class");
    Sort<Handler> handler = sort("t.V4", "Handler");
    Pred2<Klass, Jar> inJar = pred("t.V5", "InJar", klass, jar);
    Pred1<Klass> skipped = pred("t.V6", "Skipped", klass);
    Pred2<State, Handler> instantiated = pred("t.V7", "Instantiated", STATE, handler);
    Var<Handler> h = handler.var("h");
    Var<Jar> j = jar.var("j");
    Var<Klass> c = klass.var("c");
    Model jars = Model.of(List.of(jar, klass, handler, inJar, skipped, instantiated),
        List.of(axiom("t.A1").forAll(S, h, j)
            .holds(forAll(c, inJar.of(c, j).implies(skipped.of(c)))
                .implies(not(instantiated.of(S, h))))
            .gloss("A handler is not instantiated from a jar whose classes are all skipped.")));
    List<String> bound = List.of("InJar", "Skipped", "Instantiated");

    Report usefulJar = Checker.check(jars, trace(bound,
        fact(1, "InJar", "c1", "j1"), fact(2, "Instantiated", "h1")), Set.of());
    Report uselessJar = Checker.check(jars, trace(bound,
        fact(1, "InJar", "c1", "j1"), fact(2, "Skipped", "c1"), fact(3, "Instantiated", "h1")),
        Set.of());
    Report emptyJar = Checker.check(jars, trace(bound,
        new TraceRecord.Element(1, "Jar", "j2"), fact(1, "InJar", "c1", "j1"),
        fact(2, "Instantiated", "h1")), Set.of());

    assertThat(usefulJar.entry("t.A1").verdict()).isEqualTo(Verdict.NOT_EXERCISED);
    assertThat(uselessJar.entry("t.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(emptyJar.entry("t.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(emptyJar.entry("t.A1").lines().get(1)).contains("j=j2");
  }

  @Test
  void traceThatWasNotClosedIsUnreliable() {
    List<TraceRecord> open = shopTrace();
    open.remove(open.size() - 1);

    Report report = Checker.check(SHOP, open, Set.of());

    assertThat(report.unreliable()).isTrue();
    assertThat(report.text()).contains("the trace was not closed")
        .contains("result: unreliable, because the run had a recorder fault");
  }

  @Test
  void recorderFaultIsListedAndIsNoViolation() {
    Report report = Checker.check(SHOP, trace(List.of("Paid", "Shipped", "tillOf"),
        new TraceRecord.Fault("probe failed at return shop.Till pay: boom"),
        fact(1, "tillOf", "o1", "till-1"), fact(2, "tillOf", "o1", "till-2")), Set.of());

    assertThat(report.violated()).isFalse();
    assertThat(report.unreliable()).isTrue();
    assertThat(report.faults()).containsExactly(
        "probe failed at return shop.Till pay: boom",
        "function tillOf has two values for [o1] in world 1: till-1 and till-2");
    assertThat(report.text())
        .contains("recorder fault: probe failed at return shop.Till pay: boom");
  }

  @Test
  void reportNeverClaimsProof() {
    String text = Checker.check(SHOP, trace(List.of("Paid", "Shipped"),
        fact(1, "Paid", "o1"), fact(2, "Shipped", "o1")), Set.of()).text();

    assertThat(text).contains("result: no violation found in this trace\n");
    assertThat(text.toLowerCase()).doesNotContain("proven").doesNotContain("proved")
        .doesNotContain("conform");
  }

  @Test
  void traceThatDoesNotFitTheModelIsRejected() {
    assertThatThrownBy(() -> Checker.check(SHOP, List.of(), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("the trace does not start with the bound symbols");
    assertThatThrownBy(() -> Checker.check(SHOP, trace(List.of("Lost")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("the binding reports Lost, which the model does not declare");
    assertThatThrownBy(() -> Checker.check(SHOP, trace(List.of("Done")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("the binding reports Done, which the model defines by a formula");
    assertThatThrownBy(() -> Checker.check(SHOP, trace(List.of("Paid"), fact(1, "Paid")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("a fact of Paid has 0 names, and the model declares 1");
    assertThatThrownBy(() -> Checker.check(SHOP, trace(List.of("Paid"), fact(1, "Shipped", "o")),
        Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("the trace holds a fact of Shipped, which the binding did not declare");
    assertThatThrownBy(() -> Checker.check(SHOP, trace(List.of("Paid"),
        new TraceRecord.Element(1, "Customer", "c1")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessageContaining("an element of sort Customer");
    assertThatThrownBy(() -> Checker.check(SHOP, shopTrace(), Set.of("shop.A9")))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("the model has no axiom shop.A9");
  }

  private interface Jar {}

  private interface Klass {}

  private interface Handler {}
}
