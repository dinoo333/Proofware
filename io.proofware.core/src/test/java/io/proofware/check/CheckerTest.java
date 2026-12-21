package io.proofware.check;

import static io.proofware.model.Dsl.NAT;
import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.constant;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.exists;
import static io.proofware.model.Dsl.forAll;
import static io.proofware.model.Dsl.func;
import static io.proofware.model.Dsl.lt;
import static io.proofware.model.Dsl.not;
import static io.proofware.model.Dsl.num;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static io.proofware.model.Dsl.succ;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.proofware.model.Axiom;
import io.proofware.model.Const;
import io.proofware.model.Def2;
import io.proofware.model.Def3;
import io.proofware.model.Formula;
import io.proofware.model.Func1;
import io.proofware.model.Func3;
import io.proofware.model.Model;
import io.proofware.model.Nat;
import io.proofware.model.Pred1;
import io.proofware.model.Pred2;
import io.proofware.model.Pred3;
import io.proofware.model.Pred4;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import io.proofware.trace.TraceRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

  private static final Sort<Clerk> CLERK = sort("wide.V1", "Clerk");
  private static final Sort<Day> DAY = sort("wide.V2", "Day");
  private static final Sort<Node> NODE = sort("wide.V3", "Node");
  private static final Pred3<State, Order, Clerk> SOLD_BY =
      pred("wide.V4", "SoldBy", STATE, ORDER, CLERK);
  private static final Pred4<Order, Till, Clerk, Day> ROUTED =
      pred("wide.V5", "Routed", ORDER, TILL, CLERK, DAY);
  private static final Func3<Order, Till, Clerk, Day> CHARGED_ON =
      func("wide.V6", "chargedOn", ORDER, TILL, CLERK, DAY);
  private static final Pred3<Node, Node, Node> BETWEEN =
      pred("wide.V7", "Between", NODE, NODE, NODE);
  private static final Var<Till> T = TILL.var("t");
  private static final Var<Clerk> C = CLERK.var("c");
  private static final Var<Clerk> C2 = CLERK.var("k");
  private static final Var<Day> D = DAY.var("d");
  private static final Var<Day> D2 = DAY.var("e");
  private static final Var<Node> X = NODE.var("x");
  private static final Var<Node> Y = NODE.var("y");
  private static final Var<Node> Z = NODE.var("z");
  /** The body reads the third place first: the definition maps its parameters by position. */
  private static final Def3<Node, Node, Node> VIA =
      def("wide.V8", "Via", X, Y, Z, BETWEEN.of(Z, Y, X));

  private static final Model WIDE = Model.of(
      List.of(ORDER, TILL, CLERK, DAY, NODE, SOLD_BY, ROUTED, CHARGED_ON, BETWEEN, VIA),
      List.of(
          axiom("wide.A1").forAll(S, O, C, C2)
              .holds(SOLD_BY.of(S, O, C).and(SOLD_BY.of(S, O, C2)).implies(C.eq(C2)))
              .gloss("An order is sold by one clerk."),
          axiom("wide.A2").forAll(O, T, C, D, D2)
              .holds(ROUTED.of(O, T, C, D).and(ROUTED.of(O, T, C, D2)).implies(D.eq(D2)))
              .gloss("A delivery is routed on one day."),
          axiom("wide.A3").forAll(O, T, C, D)
              .holds(ROUTED.of(O, T, C, D).implies(CHARGED_ON.of(O, T, C).eq(D)))
              .gloss("A routed delivery is charged on its day."),
          axiom("wide.A4").forAll(O, T, C, D)
              .holds(ROUTED.of(O, T, C, D).implies(CHARGED_ON.of(O, T, C).ne(D)))
              .gloss("A routed delivery is charged on another day."),
          axiom("wide.A5").forAll(X, Y, Z)
              .holds(VIA.of(X, Y, Z).implies(BETWEEN.of(Z, Y, X)))
              .gloss("A stop reached via two others lies between them, in reverse."),
          axiom("wide.A6").forAll(X, Y, Z)
              .holds(VIA.of(X, Y, Z).implies(BETWEEN.of(X, Y, Z)))
              .gloss("A stop reached via two others lies between them, in order.")));

  private static final List<String> WIDE_BOUND =
      List.of("SoldBy", "Routed", "chargedOn", "Between");

  private static final Pred2<Order, Nat> SIZE = pred("num.V1", "Size", ORDER, NAT);
  private static final Pred2<Order, Nat> ACTS = pred("num.V2", "Acts", ORDER, NAT);
  private static final Pred1<Nat> NUM = pred("num.V3", "Num", NAT);
  private static final Func1<Order, Nat> SIZE_OF = func("num.V4", "sizeOf", ORDER, NAT);
  private static final Func1<Nat, Nat> NEXT = func("num.V5", "next", NAT, NAT);
  private static final Var<Nat> N = NAT.var("n");
  private static final Var<Nat> M = NAT.var("m");
  private static final Var<Nat> K = NAT.var("k");
  private static final List<String> NUM_BOUND =
      List.of("Size", "Acts", "Num", "sizeOf", "next", "Known");

  /** {@code 1 <= k <= size + 1}, written as the model must: with {@code lt} and {@code eq}. */
  private static final Formula IN_RANGE =
      lt(num(1), K).or(K.eq(num(1))).and(lt(K, succ(N)).or(K.eq(succ(N))));

  /** The shape of {@code core.A35}: an action at every position up to one past the size. */
  private static final Axiom EVERY_POSITION = axiom("num.A1").forAll(O, N, K)
      .holds(SIZE.of(O, N).and(IN_RANGE).implies(ACTS.of(O, K)))
      .gloss("Every position from 1 to one past the size has an action.");

  private static Model numbers(Axiom... axioms) {
    return Model.of(List.of(ORDER, KNOWN, SIZE, ACTS, NUM, SIZE_OF, NEXT), List.of(axioms));
  }

  private static Axiom law(String id, Formula formula, Var<?>... variables) {
    return axiom(id).forAll(variables).holds(formula).gloss("A law of the numbers.");
  }

  /** Checks a trace of one world that records {@code facts}. */
  private static Report numbersReport(Model model, TraceRecord... facts) {
    return Checker.check(model, trace(NUM_BOUND, facts), Set.of());
  }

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

  private interface Clerk {}

  private interface Day {}

  private interface Node {}

  @Test
  void threePlaceFluentVerdictDependsOnItsThirdPlace() {
    Report twoClerks = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "SoldBy", "o1", "c1"), fact(2, "SoldBy", "o1", "c2")), Set.of("wide.A1"));
    Report twoOrders = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "SoldBy", "o1", "c1"), fact(2, "SoldBy", "o2", "c1")), Set.of("wide.A1"));

    assertThat(twoClerks.entry("wide.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(twoClerks.entry("wide.A1").lines()).contains("s=2  o=o1  c=c1  k=c2");
    assertThat(twoOrders.entry("wide.A1").verdict()).isEqualTo(Verdict.HELD);
  }

  @Test
  void fourPlacePredicateVerdictDependsOnItsFourthPlace() {
    Report twoDays = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "Routed", "o1", "t1", "c1", "d1"), fact(2, "Routed", "o1", "t1", "c1", "d2")),
        Set.of("wide.A2"));
    Report twoClerks = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "Routed", "o1", "t1", "c1", "d1"), fact(2, "Routed", "o1", "t1", "c2", "d2")),
        Set.of("wide.A2"));

    assertThat(twoDays.entry("wide.A2").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(twoDays.entry("wide.A2").lines()).contains("o=o1  t=t1  c=c1  d=d1  e=d2");
    assertThat(twoClerks.entry("wide.A2").verdict()).isEqualTo(Verdict.HELD);
  }

  @Test
  void threeArgumentFunctionGivesItsValueFromItsThreeArguments() {
    List<String> bound = WIDE_BOUND;

    Report sameArguments = Checker.check(WIDE, trace(bound,
        fact(1, "Routed", "o1", "t1", "c1", "d1"), fact(2, "chargedOn", "o1", "t1", "c1", "d1")),
        Set.of("wide.A3", "wide.A4"));
    Report otherDay = Checker.check(WIDE, trace(bound,
        fact(1, "Routed", "o1", "t1", "c1", "d1"), fact(2, "chargedOn", "o1", "t1", "c1", "d2")),
        Set.of("wide.A3", "wide.A4"));

    assertThat(sameArguments.entry("wide.A3").verdict()).isEqualTo(Verdict.HELD);
    assertThat(sameArguments.entry("wide.A4").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(otherDay.entry("wide.A3").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(otherDay.entry("wide.A4").verdict()).isEqualTo(Verdict.HELD);
  }

  @Test
  void missingThreeArgumentFunctionValueMakesEqAndNeFalse() {
    Report otherClerk = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "Routed", "o1", "t1", "c1", "d1"), fact(2, "chargedOn", "o1", "t1", "c2", "d1")),
        Set.of("wide.A3", "wide.A4"));
    Report noValue = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "Routed", "o1", "t1", "c1", "d1")), Set.of("wide.A3", "wide.A4"));

    assertThat(otherClerk.entry("wide.A3").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(otherClerk.entry("wide.A4").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(noValue.entry("wide.A3").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(noValue.entry("wide.A4").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(noValue.unreliable()).isFalse();
  }

  @Test
  void threeParameterDefinitionIsReplacedByItsBodyInOrder() {
    Report forward = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "Between", "n1", "n2", "n3")), Set.of("wide.A5", "wide.A6"));

    assertThat(forward.entry("wide.A5").verdict()).isEqualTo(Verdict.HELD);
    assertThat(forward.entry("wide.A6").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(forward.entry("wide.A6").lines()).contains("x=n3  y=n2  z=n1");
  }

  @Test
  void factOfWidePredicateOrFunctionWithWrongNumberOfNamesIsRejected() {
    assertThatThrownBy(() -> Checker.check(WIDE,
        trace(WIDE_BOUND, fact(1, "SoldBy", "o1")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("a fact of SoldBy has 1 names, and the model declares 2");
    assertThatThrownBy(() -> Checker.check(WIDE,
        trace(WIDE_BOUND, fact(1, "Routed", "o1", "t1", "c1")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("a fact of Routed has 3 names, and the model declares 4");
    assertThatThrownBy(() -> Checker.check(WIDE,
        trace(WIDE_BOUND, fact(1, "chargedOn", "o1", "t1", "c1")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("a fact of chargedOn has 3 names, and the model declares 4");
  }

  @Test
  void threeArgumentFunctionWithTwoValuesIsRecorderFault() {
    Report report = Checker.check(WIDE, trace(WIDE_BOUND,
        fact(1, "chargedOn", "o1", "t1", "c1", "d1"),
        fact(2, "chargedOn", "o1", "t1", "c1", "d2")), Set.of());

    assertThat(report.violated()).isFalse();
    assertThat(report.unreliable()).isTrue();
    assertThat(report.faults()).containsExactly(
        "function chargedOn has two values for [o1, t1, c1] in world 1: d1 and d2");
  }

  private interface Jar {}

  private interface Klass {}

  private interface Handler {}

  @Test
  void unrecordedSuccessorOfTheLargestNumberIsInTheSegment() {
    Report report = numbersReport(numbers(EVERY_POSITION), fact(1, "Size", "v", "2"),
        fact(2, "Acts", "v", "1"), fact(3, "Acts", "v", "2"));

    assertThat(report.entry("num.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(report.entry("num.A1").lines()).contains("o=v  n=2  k=3");
    assertThat(report.segments()).isEqualTo(Map.of(1, 3L));
  }

  /**
   * Proves that B misses a violation when a definition body holds {@code succ} and the axiom
   * applies the definition to a {@code succ} term. The model counts each written term apart
   * (nesting 1), but {@code Step(succ(n), k)} evaluates {@code k = succ(succ(n))} (nesting 2).
   * With size 2 the theory needs {@code k = 4}, yet a B of 3 leaves k = 4 outside the segment.
   * The theory says VIOLATED; a B of 3 says NOT EXERCISED. B is 4, the larger count, so the
   * check says VIOLATED with no Num fact. Recording Num 4 lifts B to 6 and also gives VIOLATED.
   * The cap counts the larger B: a cap of 4 allows it and a cap of 3 rejects it.
   */
  @Test
  void successorInDefinitionBodyAppliedToSuccessorIsInTheSegment() {
    Def2<Nat, Nat> step = def("num.V6", "Step", N, K, K.eq(succ(N)));
    Axiom twice = law("num.A2", SIZE.of(O, N).and(step.of(succ(N), K)).implies(ACTS.of(O, K)),
        O, N, K);
    Model model = Model.of(List.of(ORDER, KNOWN, SIZE, ACTS, NUM, SIZE_OF, NEXT, step),
        List.of(twice));

    Report missing = Checker.check(model, trace(NUM_BOUND, fact(1, "Size", "v", "2")), Set.of());
    Report widened = Checker.check(model,
        trace(NUM_BOUND, fact(1, "Size", "v", "2"), fact(2, "Num", "4")), Set.of());

    assertThat(widened.entry("num.A2").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(widened.entry("num.A2").lines()).contains("o=v  n=2  k=4");
    assertThat(missing.entry("num.A2").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(missing.entry("num.A2").lines()).contains("o=v  n=2  k=4");
    List<TraceRecord> bare = trace(NUM_BOUND, fact(1, "Size", "v", "2"));
    assertThat(Checker.check(model, bare, Set.of(), 4).entry("num.A2").verdict())
        .isEqualTo(Verdict.VIOLATED);
    assertThatThrownBy(() -> Checker.check(model, bare, Set.of(), 3))
        .isInstanceOf(CheckInputException.class)
        .hasMessageContaining("4").hasMessageContaining("3");
  }

  @Test
  void verdictFollowsTheNumbersRecorded() {
    Model model = numbers(EVERY_POSITION);
    List<TraceRecord> acts = List.of(fact(2, "Acts", "v", "1"), fact(3, "Acts", "v", "2"),
        fact(4, "Acts", "v", "3"));
    List<TraceRecord> sizeTwo = new ArrayList<>(List.of(fact(1, "Size", "v", "2")));
    sizeTwo.addAll(acts);
    List<TraceRecord> sizeThree = new ArrayList<>(List.of(fact(1, "Size", "v", "3")));
    sizeThree.addAll(acts);

    Report two = Checker.check(model, trace(NUM_BOUND, sizeTwo.toArray(new TraceRecord[0])),
        Set.of());
    Report three = Checker.check(model, trace(NUM_BOUND, sizeThree.toArray(new TraceRecord[0])),
        Set.of());

    assertThat(two.entry("num.A1").verdict()).isEqualTo(Verdict.HELD);
    assertThat(three.entry("num.A1").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(three.entry("num.A1").lines()).contains("o=v  n=3  k=4");
  }

  @Test
  void segmentIsDownwardClosedSoNumbersWithNoFactsAreInIt() {
    Axiom unusedBelow = law("num.A2", SIZE.of(O, N)
        .implies(exists(K, lt(K, N).and(not(ACTS.of(O, K))))), O, N);

    Report report = numbersReport(numbers(unusedBelow), fact(1, "Size", "v", "5"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.segments()).isEqualTo(Map.of(1, 5L));
  }

  @Test
  void numberWithNoFactsMakesEveryPredicateFalse() {
    Axiom noAction = law("num.A2",
        SIZE.of(O, N).implies(not(exists(K, ACTS.of(O, K)))), O, N);
    Model model = numbers(noAction);

    Report none = numbersReport(model, fact(1, "Size", "v", "2"));
    Report some = numbersReport(model, fact(1, "Size", "v", "2"), fact(2, "Acts", "v", "1"));

    assertThat(none.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(some.entry("num.A2").verdict()).isEqualTo(Verdict.VIOLATED);
  }

  @Test
  void successorIsNeverZeroEvenAtTheTopOfTheSegment() {
    Axiom neverZero = law("num.A2", succ(N).ne(num(0)), N);
    Axiom isZero = law("num.A3", succ(N).eq(num(0)), N);

    Report report = numbersReport(numbers(neverZero, isZero), fact(1, "Size", "v", "2"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A3").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(report.entry("num.A3").lines()).contains("n=0");
    assertThat(report.segments()).isEqualTo(Map.of(1, 3L));
  }

  @Test
  void successorIsInjective() {
    Axiom injective = law("num.A2", succ(N).eq(succ(M)).implies(N.eq(M)), N, M);
    Axiom wrong = law("num.A3", succ(N).eq(succ(M)).implies(lt(N, M)), N, M);

    Report report = numbersReport(numbers(injective, wrong), fact(1, "Size", "v", "2"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A3").verdict()).isEqualTo(Verdict.VIOLATED);
  }

  @Test
  void successorOfNumberIsTheNextNumber() {
    Axiom next = law("num.A2", NUM.of(N).and(N.eq(num(2))).implies(succ(N).eq(num(3))), N);
    Axiom wrong = law("num.A3", NUM.of(N).and(N.eq(num(2))).implies(succ(N).eq(num(4))), N);

    Report report = numbersReport(numbers(next, wrong), fact(1, "Num", "2"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A3").verdict()).isEqualTo(Verdict.VIOLATED);
  }

  @Test
  void numeralNeedsNoRecordedFact() {
    Axiom holds = axiom("num.A2").holds(lt(num(1), num(2))).gloss("One is before two.");
    Axiom fails = axiom("num.A3").holds(lt(num(2), num(1))).gloss("Two is before one.");

    Report report = numbersReport(numbers(holds, fails), fact(1, "Known", "o1"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A2").lines()).containsExactly("evaluated in 1 of 1 worlds");
    assertThat(report.entry("num.A3").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(report.segments()).isEqualTo(Map.of(1, 2L));
  }

  @Test
  void comparisonAboveTheSegmentIsDecidedNumerically() {
    Axiom above = law("num.A2", lt(N, succ(succ(succ(N)))), N);
    Axiom sameAbove = law("num.A3", succ(succ(succ(N))).eq(succ(succ(succ(N)))), N);

    Report report = numbersReport(numbers(above, sameAbove), fact(1, "Size", "v", "0"));

    assertThat(report.segments()).isEqualTo(Map.of(1, 3L));
    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A3").verdict()).isEqualTo(Verdict.HELD);
  }

  @Test
  void missingOperandMakesLtEqAndNeFalse() {
    Axiom noLt = law("num.A2", KNOWN.of(O).implies(not(lt(SIZE_OF.of(O), num(3)))), O);
    Axiom noEq = law("num.A3", KNOWN.of(O).implies(not(SIZE_OF.of(O).eq(num(3)))), O);
    Axiom noNe = law("num.A4", KNOWN.of(O).implies(not(SIZE_OF.of(O).ne(num(3)))), O);
    Axiom noGt = law("num.A5", KNOWN.of(O).implies(not(lt(num(3), SIZE_OF.of(O)))), O);
    Model model = numbers(noLt, noEq, noNe, noGt);

    Report report = numbersReport(model, fact(1, "Known", "o1"));

    assertThat(report.entries()).extracting(Report.Entry::verdict)
        .containsExactly(Verdict.HELD, Verdict.HELD, Verdict.HELD, Verdict.HELD);
  }

  @Test
  void numericFunctionValueIsComparedWithNumeral() {
    Axiom equal = law("num.A2", KNOWN.of(O).implies(SIZE_OF.of(O).eq(num(3))), O);
    Axiom before = law("num.A3", KNOWN.of(O).implies(lt(SIZE_OF.of(O), num(4))), O);
    Axiom differs = law("num.A4", KNOWN.of(O).implies(SIZE_OF.of(O).ne(num(3))), O);

    Report report = numbersReport(numbers(equal, before, differs),
        fact(1, "Known", "o1"), fact(2, "sizeOf", "o1", "3"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A3").verdict()).isEqualTo(Verdict.HELD);
    assertThat(report.entry("num.A4").verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(report.segments()).isEqualTo(Map.of(1, 4L));
  }

  @Test
  void numericArgumentOfFunctionIsFoundByItsDecimalName() {
    Axiom next = law("num.A2", NUM.of(N).implies(NEXT.of(N).eq(succ(N))), N);

    Report report = numbersReport(numbers(next), fact(1, "Num", "1"), fact(2, "next", "1", "2"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
  }

  @Test
  void elementOfTheNumericSortIsInTheSegment() {
    Axiom any = law("num.A2", N.eq(N), N);

    Report report = numbersReport(numbers(any), fact(1, "Known", "o1"),
        new TraceRecord.Element(1, "Nat", "7"));

    assertThat(report.segments()).isEqualTo(Map.of(1, 7L));
  }

  @Test
  void largestNumberTheSegmentNeedsIsCappedAtOneThousand() {
    Axiom any = law("num.A2", SIZE.of(O, N).implies(N.eq(N)), O, N);
    Model plain = numbers(any);
    Model nested = numbers(EVERY_POSITION);

    Report allowed = numbersReport(plain, fact(1, "Size", "v", "1000"));

    assertThat(allowed.segments()).isEqualTo(Map.of(1, 1000L));
    assertThat(allowed.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
    assertThatThrownBy(() -> numbersReport(plain, fact(1, "Size", "v", "1001")))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("world 1 needs the number 1001, which is above the cap of 1000");
    assertThatThrownBy(() -> numbersReport(nested, fact(1, "Size", "v", "1000")))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("world 1 needs the number 1001, which is above the cap of 1000");
    assertThatThrownBy(() -> numbersReport(plain, fact(1, "Size", "v", "9999999999")))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("world 1 needs the number 9999999999, which is above the cap of 1000");
    assertThatThrownBy(() -> numbersReport(nested, fact(1, "Size", "v",
        Long.toString(Long.MAX_VALUE))))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("world 1 needs the number " + Long.MAX_VALUE
            + ", which is above the cap of 1000");
    assertThatThrownBy(() -> numbersReport(plain, fact(1, "Known", "o1"),
        new TraceRecord.Element(1, "Nat", "1001")))
        .isInstanceOf(CheckInputException.class)
        .hasMessageContaining("1001");
  }

  @Test
  void numeralOfTheModelCountsTowardTheCap() {
    Axiom big = axiom("num.A2").holds(lt(num(1), num(1001))).gloss("A large numeral.");

    assertThatThrownBy(() -> numbersReport(numbers(big), fact(1, "Known", "o1")))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("world 1 needs the number 1001, which is above the cap of 1000");
  }

  @Test
  void capIsParameterOfTheCheck() {
    Axiom any = law("num.A2", SIZE.of(O, N).implies(N.eq(N)), O, N);
    Model model = numbers(any);

    Report five = Checker.check(model, trace(NUM_BOUND, fact(1, "Size", "v", "5")), Set.of(), 5);
    Report big = Checker.check(model, trace(NUM_BOUND, fact(1, "Size", "v", "5000")), Set.of(),
        5000);

    assertThat(five.segments()).isEqualTo(Map.of(1, 5L));
    assertThat(big.segments()).isEqualTo(Map.of(1, 5000L));
    assertThatThrownBy(() -> Checker.check(model, trace(NUM_BOUND, fact(1, "Size", "v", "6")),
        Set.of(), 5))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("world 1 needs the number 6, which is above the cap of 5");
    assertThatThrownBy(() -> Checker.check(model, trace(NUM_BOUND), Set.of(), -1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> Checker.check(model, trace(NUM_BOUND), Set.of(), Long.MAX_VALUE))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void nameThatIsNotCanonicalNaturalIsRejected() {
    Model model = numbers(law("num.A2", SIZE.of(O, N).implies(N.eq(N)), O, N));
    List<String> bad = List.of("-1", "+1", "01", "00", "one", "", " 1", "1.0", "1e3", "١",
        "9223372036854775808");

    for (String name : bad) {
      assertThatThrownBy(() -> numbersReport(model, fact(1, "Size", "v", name)))
          .as("fact place %s", name).isInstanceOf(CheckInputException.class)
          .hasMessage("the trace holds \"" + name + "\" in place 2 of the fact of Size, "
              + "which is not a natural number in decimal form");
      assertThatThrownBy(() -> numbersReport(model, fact(1, "sizeOf", "v", name)))
          .as("function value %s", name).isInstanceOf(CheckInputException.class)
          .hasMessage("the trace holds \"" + name + "\" in place 2 of the fact of sizeOf, "
              + "which is not a natural number in decimal form");
      assertThatThrownBy(() -> numbersReport(model, fact(1, "next", name, "1")))
          .as("function argument %s", name).isInstanceOf(CheckInputException.class)
          .hasMessageContaining("place 1 of the fact of next");
      assertThatThrownBy(() -> numbersReport(model, fact(1, "Known", "o1"),
          new TraceRecord.Element(1, "Nat", name)))
          .as("element %s", name).isInstanceOf(CheckInputException.class)
          .hasMessage("the trace holds \"" + name + "\" in the element of sort Nat, "
              + "which is not a natural number in decimal form");
    }
  }

  @Test
  void nameInPlaceOfAnotherSortIsNotReadAsNumber() {
    Model model = numbers(law("num.A2", SIZE.of(O, N).implies(N.eq(N)), O, N));

    Report report = numbersReport(model, fact(1, "Size", "-1", "0"), fact(2, "Known", "007"));

    assertThat(report.entry("num.A2").verdict()).isEqualTo(Verdict.HELD);
  }

  @Test
  void zeroAndTheLargestLongAreCanonical() {
    Model model = numbers(law("num.A2", SIZE.of(O, N).implies(N.eq(N)), O, N));

    assertThat(numbersReport(model, fact(1, "Size", "v", "0")).segments())
        .isEqualTo(Map.of(1, 0L));
    assertThatThrownBy(() -> numbersReport(model,
        fact(1, "Size", "v", Long.toString(Long.MAX_VALUE))))
        .hasMessageContaining("above the cap");
  }

  @Test
  void reportNamesTheSegmentOfEachWorld() {
    Model model = numbers(EVERY_POSITION);

    Report report = numbersReport(model, fact(1, "Size", "v", "2"),
        new TraceRecord.Fact(2, 1, "Size", List.of("w", "5"), "shop.Till.act:9"));

    assertThat(report.segments()).isEqualTo(Map.of(1, 3L, 2, 6L));
    assertThat(report.text().lines()).contains("world 1: numbers 0..3 in this world",
        "world 2: numbers 0..6 in this world");
    assertThat(report.text()).doesNotContain("ℕ").doesNotContain("natural numbers");
  }

  @Test
  void modelWithNoNumericSortHasNoSegmentAndNoSegmentLine() {
    Report report = Checker.check(SHOP, shopTrace(), Set.of());

    assertThat(report.segments()).isEmpty();
    assertThat(report.text()).doesNotContain("numbers 0..").doesNotContain("world 1:");
    assertThatThrownBy(() -> Checker.check(SHOP, trace(List.of("Paid"),
        new TraceRecord.Element(1, "Nat", "1")), Set.of()))
        .isInstanceOf(CheckInputException.class)
        .hasMessage("the trace holds an element of sort Nat, which the model does not use");
  }
}
