package io.proofware.model;

import static io.proofware.model.Dsl.NAT;
import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.exists;
import static io.proofware.model.Dsl.func;
import static io.proofware.model.Dsl.lt;
import static io.proofware.model.Dsl.num;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static io.proofware.model.Dsl.succ;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelTest {
  private interface Order {}

  private interface Till {}

  private interface Clerk {}

  private interface Day {}

  private static final Sort<Order> ORDER = sort("t.V1", "Order");
  private static final Sort<Till> TILL = sort("t.V2", "Till");
  private static final Pred2<State, Order> PAID = pred("t.V3", "Paid", STATE, ORDER);
  private static final Pred1<Till> OPEN = pred("t.V4", "Open", TILL);
  private static final Sort<Clerk> CLERK = sort("t.V5", "Clerk");
  private static final Sort<Day> DAY = sort("t.V6", "Day");
  private static final Pred3<State, Order, Clerk> SOLD_BY =
      pred("t.V7", "SoldBy", STATE, ORDER, CLERK);
  private static final Pred4<Order, Till, Clerk, Day> ROUTED =
      pred("t.V8", "Routed", ORDER, TILL, CLERK, DAY);
  private static final Func3<Order, Till, Clerk, Day> CHARGED_ON =
      func("t.V10", "chargedOn", ORDER, TILL, CLERK, DAY);
  private static final Pred2<Order, Nat> RANK = pred("t.V12", "Rank", ORDER, NAT);
  private static final Var<Nat> N = NAT.var("n");
  private static final Var<State> S = STATE.var("s");
  private static final Var<Order> O = ORDER.var("o");
  private static final Var<Till> T = TILL.var("t");
  private static final Var<Clerk> C = CLERK.var("c");
  private static final Var<Day> D = DAY.var("d");

  private static Axiom axiomOf(String id, Formula formula, Var<?>... forAll) {
    return axiom(id).forAll(forAll).holds(formula).gloss("a gloss");
  }

  @Test
  void modelKeepsItsAxiomsAndItsSignature() {
    Axiom paid = axiomOf("t.A1", PAID.of(S, O), S, O);

    Model model = Model.of(List.of(ORDER, TILL, PAID, OPEN), List.of(paid));

    assertThat(model.axioms()).containsExactly(paid);
    assertThat(model.symbol("Paid")).isEqualTo(PAID);
    assertThat(model.symbol("Lost")).isNull();
    assertThat(model.hasSort("State")).isTrue();
    assertThat(model.hasSort("Till")).isTrue();
    assertThat(model.factSize("Paid")).isEqualTo(1);
    assertThat(model.factSize("Open")).isEqualTo(1);
  }

  @Test
  void variableThatNoQuantifierBindsIsRejected() {
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID),
        List.of(axiomOf("t.A1", PAID.of(S, O), S))))
        .isInstanceOf(ModelException.class)
        .hasMessage("variable o is not bound by a quantifier in axiom t.A1");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID, def("t.V9", "Paying",
        S, PAID.of(S, O))), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("variable o is not bound by a quantifier in definition Paying");
  }

  @Test
  void variableBoundInsideQuantifierIsAccepted() {
    Model model = Model.of(List.of(ORDER, PAID),
        List.of(axiomOf("t.A1", exists(O, PAID.of(S, O)), S)));

    assertThat(model.axioms()).hasSize(1);
  }

  @Test
  void oneLetterWithTwoSortsInOneAxiomIsRejected() {
    Var<Till> tillO = TILL.var("o");

    assertThatThrownBy(() -> Model.of(List.of(ORDER, TILL, PAID, OPEN),
        List.of(axiomOf("t.A1", PAID.of(S, O).and(OPEN.of(tillO)), S, O, tillO))))
        .isInstanceOf(ModelException.class)
        .hasMessage("variable o has two sorts in axiom t.A1: Order and Till");
  }

  @Test
  void twoDeclarationsOrAxiomsWithOneIdentifierAreRejected() {
    assertThatThrownBy(() -> Model.of(List.of(ORDER, sort("t.V1", "Till")), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("the identifier t.V1 is used twice");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID, pred("t.V3", "Shipped")), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("the identifier t.V3 is used twice");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID), List.of(
        axiomOf("t.A1", PAID.of(S, O), S, O), axiomOf("t.A1", PAID.of(S, O), S, O))))
        .isInstanceOf(ModelException.class)
        .hasMessage("the identifier t.A1 is used twice");
  }

  @Test
  void twoSymbolsOrSortsWithOneNameAreRejected() {
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID, pred("t.V9", "Paid")), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("two symbols are named Paid");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, sort("t.V9", "Order")), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("two sorts are named Order");
  }

  @Test
  void nullPartIsRejected() {
    assertThatThrownBy(() -> Model.of(Arrays.asList(ORDER, null), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("a declaration is null");
    assertThatThrownBy(() -> Model.of(List.of(ORDER), Arrays.asList((Axiom) null)))
        .isInstanceOf(ModelException.class)
        .hasMessage("an axiom is null");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID),
        List.of(axiomOf("t.A1", PAID.of(S, O).and(null), S, O))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1 has a null part");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID),
        List.of(axiom("t.A1").forAll(S, O).holds(PAID.of(S, O)).gloss(null))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1 has a null part");
  }

  @Test
  void symbolAppliedToWrongArgumentsIsRejected() {
    Formula wrongCount = new AppliedPredicate(PAID, List.of(S));
    Formula wrongSort = new AppliedPredicate(PAID, List.of(S, TILL.var("t")));

    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID),
        List.of(axiomOf("t.A1", wrongCount, S))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1: Paid takes 2 arguments, found 1");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, TILL, PAID),
        List.of(axiomOf("t.A1", wrongSort, S, TILL.var("t")))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1: argument 2 of Paid is a Till, not a Order");
  }

  @Test
  void symbolTheModelDoesNotDeclareIsRejected() {
    assertThatThrownBy(() -> Model.of(List.of(ORDER),
        List.of(axiomOf("t.A1", PAID.of(S, O), S, O))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1 uses Paid, which the model does not declare");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, def("t.V9", "Paying", S,
        exists(O, PAID.of(S, O)))), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("definition Paying uses Paid, which the model does not declare");
  }

  @Test
  void symbolsOfFormulaExpandDefinitions() {
    Def2<State, Order> paying = def("t.V9", "Paying", S, O, PAID.of(S, O));

    assertThat(Model.symbolsOf(paying.of(S, O).and(OPEN.of(TILL.var("t")))))
        .containsExactly("Paid", "Open");
  }

  @Test
  void wideSymbolsHaveOneFactNamePerPlaceMinusTheStateOfFluent() {
    Model model = Model.of(List.of(ORDER, TILL, CLERK, DAY, SOLD_BY, ROUTED, CHARGED_ON),
        List.of());

    assertThat(model.factSize("SoldBy")).isEqualTo(2);
    assertThat(model.factSize("Routed")).isEqualTo(4);
    assertThat(model.factSize("chargedOn")).isEqualTo(4);
  }

  @Test
  void wideSymbolAppliedToWrongArgumentsIsRejected() {
    Def3<Order, Till, Clerk> served = def("t.V11", "Served", O, T, C, exists(D, ROUTED.of(O, T, C,
        D)));
    List<Declaration> declared = List.of(ORDER, TILL, CLERK, DAY, SOLD_BY, ROUTED, CHARGED_ON,
        served);

    assertWideRejected(declared, new AppliedPredicate(SOLD_BY, List.of(S, O)),
        "axiom t.A1: SoldBy takes 3 arguments, found 2");
    assertWideRejected(declared, new AppliedPredicate(SOLD_BY, List.of(S, O, T)),
        "axiom t.A1: argument 3 of SoldBy is a Till, not a Clerk");
    assertWideRejected(declared, new AppliedPredicate(ROUTED, List.of(O, T, C)),
        "axiom t.A1: Routed takes 4 arguments, found 3");
    assertWideRejected(declared, new AppliedPredicate(ROUTED, List.of(O, T, C, C)),
        "axiom t.A1: argument 4 of Routed is a Clerk, not a Day");
    assertWideRejected(declared, new AppliedPredicate(served, List.of(O, T)),
        "axiom t.A1: Served takes 3 arguments, found 2");
    assertWideRejected(declared, new AppliedPredicate(served, List.of(O, T, D)),
        "axiom t.A1: argument 3 of Served is a Day, not a Clerk");
    assertWideRejected(declared,
        new AppliedFunction<Day>(CHARGED_ON, List.of(O, T)).eq(D),
        "axiom t.A1: chargedOn takes 3 arguments, found 2");
    assertWideRejected(declared,
        new AppliedFunction<Day>(CHARGED_ON, List.of(O, T, D)).eq(D),
        "axiom t.A1: argument 3 of chargedOn is a Day, not a Clerk");
  }

  private static void assertWideRejected(List<Declaration> declared, Formula formula,
      String message) {
    assertThatThrownBy(() -> Model.of(declared,
        List.of(axiomOf("t.A1", formula, S, O, T, C, D))))
        .isInstanceOf(ModelException.class)
        .hasMessage(message);
  }

  @Test
  void nullInTheLastNewPlaceOfWideSymbolIsRejected() {
    Pred3<State, Order, Clerk> noClerkSort = pred("t.V7", "SoldBy", STATE, ORDER, null);
    Pred4<Order, Till, Clerk, Day> noDaySort = pred("t.V8", "Routed", ORDER, TILL, CLERK, null);
    Def3<Order, Till, Clerk> noClerkVar = def("t.V11", "Served", O, T, null,
        exists(D, ROUTED.of(O, T, C, D)));
    Func3<Order, Till, Clerk, Day> noClerkArgument =
        func("t.V10", "chargedOn", ORDER, TILL, null, DAY);

    assertThatThrownBy(() -> Model.of(List.of(ORDER, noClerkSort), List.of()))
        .isInstanceOf(ModelException.class).hasMessageContaining("null part");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, noDaySort), List.of()))
        .isInstanceOf(ModelException.class).hasMessageContaining("null part");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, noClerkVar), List.of()))
        .isInstanceOf(ModelException.class).hasMessageContaining("null part");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, noClerkArgument), List.of()))
        .isInstanceOf(ModelException.class).hasMessageContaining("null part");
  }

  @Test
  void threeParameterDefinitionPassesTheScopeCheck() {
    Def3<Order, Till, Clerk> served = def("t.V11", "Served", O, T, C, exists(D, ROUTED.of(O, T, C,
        D)));
    Def3<Order, Till, Clerk> leaking = def("t.V12", "Leaking", O, T, C, ROUTED.of(O, T, C, D));

    Model model = Model.of(List.of(ORDER, TILL, CLERK, DAY, ROUTED, served),
        List.of(axiomOf("t.A1", served.of(O, T, C), O, T, C)));

    assertThat(model.symbol("Served")).isEqualTo(served);
    assertThat(model.axioms()).hasSize(1);
    assertThatThrownBy(() -> Model.of(List.of(ORDER, TILL, CLERK, DAY, ROUTED, leaking),
        List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("variable d is not bound by a quantifier in definition Leaking");
  }

  @Test
  void orderIsLegalOnStatesAndOnNumbers() {
    Model states = Model.of(List.of(),
        List.of(axiomOf("t.A1", lt(S, S), S)));
    Model numbers = Model.of(List.of(),
        List.of(axiomOf("t.A1", lt(N, succ(N)), N)));

    assertThat(states.axioms()).hasSize(1);
    assertThat(numbers.axioms()).hasSize(1);
  }

  @Test
  void orderOnAnyOtherSortIsRejected() {
    Formula before = new Formula.Comparison(Formula.Operator.LT, O, O);
    Formula equal = new Formula.Comparison(Formula.Operator.EQ, O, O);

    assertThatThrownBy(() -> Model.of(List.of(ORDER),
        List.of(axiomOf("t.A1", before, O))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1 compares Order < Order");
    assertThat(Model.of(List.of(ORDER), List.of(axiomOf("t.A1", equal, O))).axioms()).hasSize(1);
  }

  @Test
  void numberAndStateAreNeverCompared() {
    Formula stateAgainstNumber = new Formula.Comparison(Formula.Operator.LT, S, N);
    Formula numberAgainstState = new Formula.Comparison(Formula.Operator.EQ, N, S);
    Formula numeralAgainstState = new Formula.Comparison(Formula.Operator.NE, num(0), S);

    assertThatThrownBy(() -> Model.of(List.of(),
        List.of(axiomOf("t.A1", stateAgainstNumber, S, N))))
        .isInstanceOf(ModelException.class).hasMessage("axiom t.A1 compares State < Nat");
    assertThatThrownBy(() -> Model.of(List.of(),
        List.of(axiomOf("t.A1", numberAgainstState, S, N))))
        .isInstanceOf(ModelException.class).hasMessage("axiom t.A1 compares Nat = State");
    assertThatThrownBy(() -> Model.of(List.of(),
        List.of(axiomOf("t.A1", numeralAgainstState, S))))
        .isInstanceOf(ModelException.class).hasMessage("axiom t.A1 compares Nat ≠ State");
  }

  @Test
  void numeralOrSuccessorInPlaceOfAnotherSortIsRejected() {
    Formula numeral = new AppliedPredicate(PAID, List.of(S, new Numeral(1)));
    Formula successor = new AppliedPredicate(PAID, List.of(S, succ(N)));

    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID),
        List.of(axiomOf("t.A1", numeral, S))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1: argument 2 of Paid is a Nat, not a Order");
    assertThatThrownBy(() -> Model.of(List.of(ORDER, PAID),
        List.of(axiomOf("t.A1", successor, S, N))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1: argument 2 of Paid is a Nat, not a Order");
  }

  @Test
  void successorOfAnotherSortIsRejected() {
    @SuppressWarnings("unchecked")
    Term<Nat> ofState = new Successor((Term<Nat>) (Term<?>) S);

    assertThatThrownBy(() -> Model.of(List.of(),
        List.of(axiomOf("t.A1", ofState.eq(num(1)), S))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1 takes the successor of a State, not of a Nat");
    assertThatThrownBy(() -> Model.of(List.of(),
        List.of(axiomOf("t.A1", new Successor(null).eq(num(1))))))
        .isInstanceOf(ModelException.class).hasMessage("axiom t.A1 has a null part");
  }

  @Test
  void modelMayNotDeclareTheNumericSort() {
    Sort<Order> mine = sort("t.V20", "Nat");

    assertThatThrownBy(() -> Model.of(List.of(mine), List.of()))
        .isInstanceOf(ModelException.class).hasMessage("two sorts are named Nat");
    assertThatThrownBy(() -> Model.of(List.of(NAT), List.of()))
        .isInstanceOf(ModelException.class).hasMessage("two sorts are named Nat");
    assertThatThrownBy(() -> Model.of(List.of(pred("t.V21", "Mine", mine)), List.of()))
        .isInstanceOf(ModelException.class)
        .hasMessage("symbol Mine uses a sort named Nat, which is the built-in sort");
    assertThatThrownBy(() -> Model.of(List.of(),
        List.of(axiomOf("t.A1", mine.var("m").eq(mine.var("m")), mine.var("m")))))
        .isInstanceOf(ModelException.class)
        .hasMessage("axiom t.A1 uses a sort named Nat, which is the built-in sort");
  }

  @Test
  void numericSortIsUsedByPlaceVariableOrNumeral() {
    Model place = Model.of(List.of(ORDER, RANK), List.of());
    Model variable = Model.of(List.of(), List.of(axiomOf("t.A1", N.eq(N), N)));
    Model numeral = Model.of(List.of(), List.of(axiomOf("t.A1", num(1).eq(num(1)))));
    Model none = Model.of(List.of(ORDER, PAID), List.of());

    assertThat(place.usesNat()).isTrue();
    assertThat(variable.usesNat()).isTrue();
    assertThat(numeral.usesNat()).isTrue();
    assertThat(none.usesNat()).isFalse();
    assertThat(none.hasSort("Nat")).isFalse();
    assertThat(place.hasSort("Nat")).isTrue();
  }

  @Test
  void modelReportsItsLargestNumeralAndDeepestSuccessor() {
    Func1<Order, Nat> sizeOf = func("t.V22", "sizeOf", ORDER, NAT);
    Func1<Nat, Nat> next = func("t.V23", "next", NAT, NAT);
    Model model = Model.of(List.of(ORDER, sizeOf, next),
        List.of(axiomOf("t.A1", succ(N).eq(num(7)), N),
            axiomOf("t.A4", succ(succ(next.of(succ(succ(N))))).eq(num(0)), N),
            axiomOf("t.A2", succ(succ(succ(sizeOf.of(O)))).eq(num(4)), O),
            axiomOf("t.A3", succ(sizeOf.of(O)).eq(succ(succ(num(1)))), O)));

    assertThat(model.largestNumeral()).isEqualTo(7);
    assertThat(model.deepestSuccessor()).isEqualTo(4);
  }

  @Test
  void definitionBodiesCountTowardNestingWhenApplied() {
    Var<Nat> k = NAT.var("k");
    Def2<Nat, Nat> step = def("t.V30", "Step", N, k, k.eq(succ(N)));
    Def2<Nat, Nat> twice = def("t.V31", "Twice", N, k, step.of(succ(N), k));
    Def2<Nat, Nat> plain = def("t.V32", "Plain", N, k, k.eq(N));
    Model alone = Model.of(List.of(step), List.of());
    Model applied = Model.of(List.of(step),
        List.of(axiomOf("t.A1", step.of(succ(N), k), N, k)));
    Model viaOther = Model.of(List.of(step, twice),
        List.of(axiomOf("t.A1", twice.of(succ(N), k), N, k)));
    Model withoutSucc = Model.of(List.of(plain),
        List.of(axiomOf("t.A1", plain.of(succ(N), k), N, k)));

    assertThat(alone.deepestSuccessor()).isEqualTo(1);
    assertThat(applied.deepestSuccessor()).isEqualTo(2);
    assertThat(viaOther.deepestSuccessor()).isEqualTo(3);
    assertThat(withoutSucc.deepestSuccessor()).isEqualTo(1);
  }

  @Test
  void modelWithoutNumbersHasNoNumeralAndNoSuccessor() {
    Model model = Model.of(List.of(ORDER, PAID), List.of(axiomOf("t.A1", PAID.of(S, O), S, O)));

    assertThat(model.largestNumeral()).isZero();
    assertThat(model.deepestSuccessor()).isZero();
  }

  @Test
  void placeOfTheNumericSortNeverMakesPredicateFluent() {
    Model model = Model.of(List.of(ORDER, RANK, PAID), List.of());

    assertThat(RANK.fluent()).isFalse();
    assertThat(model.factSize("Rank")).isEqualTo(2);
    assertThat(model.factSorts("Rank")).containsExactly(ORDER, NAT);
    assertThat(model.factSorts("Paid")).containsExactly(ORDER);
    assertThat(model.factSorts("Lost")).isNull();
  }
}
