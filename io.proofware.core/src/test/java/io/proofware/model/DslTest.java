package io.proofware.model;

import static io.proofware.model.Dsl.NAT;
import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.and;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.constant;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.exists;
import static io.proofware.model.Dsl.func;
import static io.proofware.model.Dsl.lt;
import static io.proofware.model.Dsl.not;
import static io.proofware.model.Dsl.num;
import static io.proofware.model.Dsl.or;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static io.proofware.model.Dsl.succ;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class DslTest {
  private interface Seat {}

  private interface Ticket {}

  private interface Guest {}

  private interface Hall {}

  private static final Sort<Seat> SEAT = sort("t.V1", "Seat");
  private static final Sort<Ticket> TICKET = sort("t.V2", "Ticket");
  private static final Pred0 CANCELLED = pred("t.V3", "Cancelled");
  private static final Pred1<Seat> BLOCKED = pred("t.V4", "Blocked", SEAT);
  private static final Pred2<State, Ticket> ISSUED = pred("t.V5", "Issued", STATE, TICKET);
  private static final Func1<Ticket, Seat> SEAT_OF = func("t.V6", "seatOf", TICKET, SEAT);
  private static final Sort<Guest> GUEST = sort("t.V8", "Guest");
  private static final Sort<Hall> HALL = sort("t.V9", "Hall");
  private static final Pred3<State, Seat, Guest> SOLD = pred("t.V10", "Sold", STATE, SEAT, GUEST);
  private static final Pred4<Seat, Guest, Ticket, Hall> PLACED =
      pred("t.V11", "Placed", SEAT, GUEST, TICKET, HALL);
  private static final Func3<Seat, Guest, Hall, Ticket> TICKET_FOR =
      func("t.V12", "ticketFor", SEAT, GUEST, HALL, TICKET);
  private static final Var<Guest> G = GUEST.var("g");
  private static final Var<Hall> H = HALL.var("h");
  private static final Const<Seat> FRONT = constant("t.V7", "front", SEAT);
  private static final Var<State> S = STATE.var("s");
  private static final Var<State> S2 = STATE.var("s2");
  private static final Var<Ticket> K = TICKET.var("k");
  private static final Var<Seat> T = SEAT.var("t");
  private static final Var<Nat> N = NAT.var("n");
  private static final Pred2<Seat, Nat> RANKED = pred("t.V14", "Ranked", SEAT, NAT);
  private static final Def3<State, Seat, Guest> HELD_FOR =
      def("t.V13", "HeldFor", S, T, G, SOLD.of(S, T, G));

  @Test
  void conjunctionAndDisjunctionAreFlattened() {
    Formula a = BLOCKED.of(T);
    Formula b = ISSUED.of(S, K);
    Formula c = CANCELLED;

    assertThat(a.and(b).and(c)).isEqualTo(and(a, b, c)).isEqualTo(a.and(b.and(c)))
        .isEqualTo(new Formula.And(List.of(a, b, c)));
    assertThat(a.or(b).or(c)).isEqualTo(or(a, b, c))
        .isEqualTo(new Formula.Or(List.of(a, b, c)));
    assertThat(a.or(b).and(c)).isEqualTo(new Formula.And(List.of(or(a, b), c)));
  }

  @Test
  void comparisonsAndFunctionsBuildTheirTree() {
    Formula differs = SEAT_OF.of(K).ne(T);
    Formula before = lt(S, S2);

    assertThat(differs).isEqualTo(new Formula.Comparison(Formula.Operator.NE,
        new AppliedFunction<Seat>(SEAT_OF, List.of(K)), T));
    assertThat(before).isEqualTo(new Formula.Comparison(Formula.Operator.LT, S, S2));
    assertThat(SEAT_OF.of(K).eq(FRONT).text()).isEqualTo("seatOf(k) = front");
    assertThat(differs.text()).isEqualTo("seatOf(k) ≠ t");
    assertThat(before.text()).isEqualTo("s < s2");
  }

  @Test
  void textRendersTheFormulaWithTheParenthesesItNeeds() {
    Formula formula = BLOCKED.of(T).and(ISSUED.of(S, K)).and(not(CANCELLED.or(lt(S, S2))))
        .implies(exists(K, not(SEAT_OF.of(K).eq(T))));

    assertThat(formula.text()).isEqualTo(
        "Blocked(t) ∧ Issued(s,k) ∧ ¬(Cancelled ∨ s < s2) → (∃k. ¬(seatOf(k) = t))");
  }

  @Test
  void axiomWrapsItsFormulaInItsLeadingUniversalQuantifier() {
    Axiom axiom = axiom("t.A1").forAll(S, K, T)
        .holds(BLOCKED.of(T).and(ISSUED.of(S, K)).implies(SEAT_OF.of(K).ne(T)))
        .gloss("No ticket is issued for a blocked seat.");

    assertThat(axiom.forAll()).containsExactly(S, K, T);
    assertThat(axiom.text()).isEqualTo("∀s,k,t. Blocked(t) ∧ Issued(s,k) → seatOf(k) ≠ t");
    assertThat(axiom.gloss()).isEqualTo("No ticket is issued for a blocked seat.");
  }

  @Test
  void widerSymbolsListTheirSortsAndParametersInOrder() {
    assertThat(SOLD.sorts()).containsExactly(STATE, SEAT, GUEST);
    assertThat(SOLD.fluent()).isTrue();
    assertThat(PLACED.sorts()).containsExactly(SEAT, GUEST, TICKET, HALL);
    assertThat(PLACED.fluent()).isFalse();
    assertThat(HELD_FOR.parameters()).containsExactly(S, T, G);
    assertThat(HELD_FOR.sorts()).containsExactly(STATE, SEAT, GUEST);
    assertThat(HELD_FOR.fluent()).isTrue();
    assertThat(TICKET_FOR.arguments()).containsExactly(SEAT, GUEST, HALL);
    assertThat(TICKET_FOR.result()).isEqualTo(TICKET);
  }

  @Test
  void widerSymbolsBuildAtomsAndTermsWithArgumentsInOrder() {
    Atom sold = SOLD.of(S, T, G);
    Atom placed = PLACED.of(T, G, K, H);
    Atom heldFor = HELD_FOR.of(S, T, G);
    Term<Ticket> ticket = TICKET_FOR.of(T, G, H);

    assertThat(sold).isEqualTo(new AppliedPredicate(SOLD, List.of(S, T, G)));
    assertThat(sold.arguments()).containsExactly(S, T, G);
    assertThat(placed.arguments()).containsExactly(T, G, K, H);
    assertThat(placed.predicate()).isEqualTo(PLACED);
    assertThat(heldFor.arguments()).containsExactly(S, T, G);
    assertThat(heldFor.predicate()).isEqualTo(HELD_FOR);
    assertThat(ticket).isEqualTo(new AppliedFunction<Ticket>(TICKET_FOR, List.of(T, G, H)));
    assertThat(ticket.sort()).isEqualTo(TICKET);
  }

  @Test
  void textRendersThreePlaceAtomAndThreeArgumentTerm() {
    Formula formula = SOLD.of(S, T, G).and(PLACED.of(T, G, K, H))
        .implies(TICKET_FOR.of(T, G, H).eq(K));

    assertThat(Text.of(TICKET_FOR.of(T, G, H))).isEqualTo("ticketFor(t,g,h)");
    assertThat(formula.text())
        .isEqualTo("Sold(s,t,g) ∧ Placed(t,g,k,h) → ticketFor(t,g,h) = k");
    assertThat(HELD_FOR.of(S, T, G).text()).isEqualTo("HeldFor(s,t,g)");
  }

  @Test
  void numericSortIsBuiltInAndDistinctFromState() {
    assertThat(NAT).isEqualTo(new Sort<Nat>("Nat", "Nat")).isNotEqualTo(STATE);
    assertThat(NAT.var("n")).isEqualTo(N);
    assertThat(RANKED.fluent()).isFalse();
    assertThat(RANKED.sorts()).containsExactly(SEAT, NAT);
  }

  @Test
  void numeralAndSuccessorAreTermsOfTheNumericSort() {
    Term<Nat> three = num(3);
    Term<Nat> next = succ(N);

    assertThat(three).isEqualTo(new Numeral(3));
    assertThat(next).isEqualTo(new Successor(N));
    assertThat(three.sort()).isEqualTo(NAT);
    assertThat(next.sort()).isEqualTo(NAT);
    assertThat(num(0)).isEqualTo(num(0)).isNotEqualTo(num(1));
    assertThatThrownBy(() -> num(-1)).isInstanceOf(IllegalArgumentException.class)
        .hasMessage("a numeral is a natural number, not -1");
  }

  @Test
  void orderOnNumbersBuildsTheSameComparisonAsOrderOnStates() {
    Formula before = lt(N, succ(N));

    assertThat(before).isEqualTo(new Formula.Comparison(Formula.Operator.LT, N, succ(N)));
    assertThat(succ(N).eq(num(3))).isEqualTo(
        new Formula.Comparison(Formula.Operator.EQ, succ(N), num(3)));
    assertThat(succ(N).ne(num(0))).isEqualTo(
        new Formula.Comparison(Formula.Operator.NE, succ(N), num(0)));
  }

  @Test
  void textRendersNumeralsAndSuccessorsInsideEveryOperator() {
    Term<Nat> twice = succ(succ(N));

    assertThat(num(12).text()).isEqualTo("12");
    assertThat(twice.text()).isEqualTo("succ(succ(n))");
    assertThat(lt(N, twice).text()).isEqualTo("n < succ(succ(n))");
    assertThat(twice.eq(num(2)).text()).isEqualTo("succ(succ(n)) = 2");
    assertThat(twice.ne(num(0)).text()).isEqualTo("succ(succ(n)) ≠ 0");
    assertThat(not(lt(num(1), twice)).text()).isEqualTo("¬(1 < succ(succ(n)))");
    assertThat(RANKED.of(T, succ(num(1))).text()).isEqualTo("Ranked(t,succ(1))");
    assertThat(lt(N, num(1)).or(N.eq(num(1))).and(lt(N, twice)).text())
        .isEqualTo("(n < 1 ∨ n = 1) ∧ n < succ(succ(n))");
  }
}
