package io.proofware.model;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.exists;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class ModelTest {
  private interface Order {}

  private interface Till {}

  private static final Sort<Order> ORDER = sort("t.V1", "Order");
  private static final Sort<Till> TILL = sort("t.V2", "Till");
  private static final Pred2<State, Order> PAID = pred("t.V3", "Paid", STATE, ORDER);
  private static final Pred1<Till> OPEN = pred("t.V4", "Open", TILL);
  private static final Var<State> S = STATE.var("s");
  private static final Var<Order> O = ORDER.var("o");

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
}
