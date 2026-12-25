package io.proofware.selfcheck;

import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.constant;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.exists;
import static io.proofware.model.Dsl.not;
import static io.proofware.model.Dsl.or;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;

import io.proofware.model.Axiom;
import io.proofware.model.Const;
import io.proofware.model.Def0;
import io.proofware.model.Def1;
import io.proofware.model.Model;
import io.proofware.model.Pred0;
import io.proofware.model.Pred1;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.Var;
import java.util.List;

/**
 * The model of Proofware's checker: what one check must do. One world is one check: one call of
 * {@code Main.run}, or one call of {@code Checker.check} outside {@code Main.run}.
 */
public final class CheckerModel {

  /** The marker type of the sort of axiom identifiers. */
  public interface AxiomId {}

  /** The marker type of the sort of verdicts. */
  public interface VerdictLabel {}

  /** The marker type of the sort of symbol names. */
  public interface SymbolName {}

  // ---- Signature ----

  public static final Sort<AxiomId> Axiom = sort("pw.V1", "Axiom");
  public static final Sort<VerdictLabel> Verdict = sort("pw.V2", "Verdict");
  public static final Sort<SymbolName> Symbol = sort("pw.V3", "Symbol");

  public static final Const<VerdictLabel> violated = constant("pw.V4", "violated", Verdict);
  public static final Const<VerdictLabel> held = constant("pw.V5", "held", Verdict);
  public static final Const<VerdictLabel> notExercised =
      constant("pw.V33", "notExercised", Verdict);
  public static final Const<VerdictLabel> notBound = constant("pw.V34", "notBound", Verdict);

  /** The axiom is an axiom of the model given to the check. */
  public static final Pred1<AxiomId> InModel = pred("pw.V6", "InModel", Axiom);
  /** The check names axiom identifiers. */
  public static final Pred0 NamesAxioms = pred("pw.V29", "NamesAxioms");
  /** The check names this axiom identifier. */
  public static final Pred1<AxiomId> Named = pred("pw.V30", "Named", Axiom);
  /** The report gives the axiom this verdict. */
  public static final Pred2<AxiomId, VerdictLabel> HasVerdict =
      pred("pw.V7", "HasVerdict", Axiom, Verdict);
  /** The axiom has a premise. */
  public static final Pred1<AxiomId> HasPremise = pred("pw.V8", "HasPremise", Axiom);
  /** The premise was true in the world of the check. */
  public static final Pred1<AxiomId> PremiseTrue = pred("pw.V9", "PremiseTrue", Axiom);
  /** Every symbol of the axiom is bound. */
  public static final Pred1<AxiomId> Checkable = pred("pw.V32", "Checkable", Axiom);
  /** The check gave a value to every leading universal and every other free variable. */
  public static final Pred1<AxiomId> Valued = pred("pw.V31", "Valued", Axiom);
  /** The check produced its report. */
  public static final Pred0 Reported = pred("pw.V10", "Reported");
  /** The report was written out as text. */
  public static final Pred0 Printed = pred("pw.V11", "Printed");
  /** The check ended by throwing because its input cannot be used. */
  public static final Pred0 Rejected = pred("pw.V37", "Rejected");
  /** The text of the report says the result is unreliable. */
  public static final Pred0 SaysUnreliable = pred("pw.V12", "SaysUnreliable");
  /** The trace given to the check holds a recorder fault. */
  public static final Pred0 RecorderFaulted = pred("pw.V13", "RecorderFaulted");
  /** The trace declares the symbol bound. */
  public static final Pred1<SymbolName> Bound = pred("pw.V14", "Bound", Symbol);
  /** The trace holds a fact of the symbol in some world. */
  public static final Pred1<SymbolName> HadFact = pred("pw.V15", "HadFact", Symbol);
  /** The report names the symbol as never true. */
  public static final Pred1<SymbolName> NamedNeverTrue =
      pred("pw.V16", "NamedNeverTrue", Symbol);
  /** Exit status 0. */
  public static final Pred0 Exit0 = pred("pw.V17", "Exit0");
  /** Exit status 1. */
  public static final Pred0 Exit1 = pred("pw.V18", "Exit1");
  /** Exit status 2. */
  public static final Pred0 Exit2 = pred("pw.V19", "Exit2");
  /** Exit status 3. */
  public static final Pred0 Exit3 = pred("pw.V20", "Exit3");
  /** Exit status 4: the machine report could not be written. */
  public static final Pred0 Exit4 = pred("pw.V36", "Exit4");
  /** The check ran from the command line and ended with an exit status. */
  public static final Def0 Exited =
      def("pw.V21", "Exited", or(Exit0, Exit1, Exit2, Exit3, Exit4));

  private static final Var<AxiomId> a = Axiom.var("a");
  private static final Var<VerdictLabel> v = Verdict.var("v");
  private static final Var<VerdictLabel> w = Verdict.var("w");
  private static final Var<SymbolName> x = Symbol.var("x");

  /** The check must judge the axiom: it is in the model and named, or no axiom is named. */
  public static final Def1<AxiomId> Selected =
      def("pw.V35", "Selected", a, InModel.of(a).and(not(NamesAxioms).or(Named.of(a))));

  // ---- Axioms ----

  public static final Axiom everyAxiomGetsAVerdict = axiom("pw.A1").forAll(a)
      .holds(Reported.and(Selected.of(a)).implies(exists(v, HasVerdict.of(a, v))))
      .gloss("When a check produces its report, every axiom of the model has a verdict; when the "
          + "check names axiom identifiers, every named axiom has one.");

  public static final Axiom onlyNamedAxiomsGetAVerdict = axiom("pw.A14").forAll(a, v)
      .holds(NamesAxioms.and(HasVerdict.of(a, v)).implies(Named.of(a)))
      .gloss("When a check names axiom identifiers, no other axiom gets a verdict.");

  public static final Axiom noAxiomHasTwoVerdicts = axiom("pw.A2").forAll(a, v, w)
      .holds(HasVerdict.of(a, v).and(HasVerdict.of(a, w)).implies(v.eq(w)))
      .gloss("No axiom has two verdicts.");

  public static final Axiom heldNeedsATruePremise = axiom("pw.A3").forAll(a)
      .holds(HasVerdict.of(a, held).and(HasPremise.of(a)).implies(PremiseTrue.of(a)))
      .gloss("An axiom with a premise is HELD only when its premise was true in some world.");

  public static final Axiom heldWithoutPremiseNeedsValues = axiom("pw.A15").forAll(a)
      .holds(HasVerdict.of(a, held).and(not(HasPremise.of(a))).implies(Valued.of(a)))
      .gloss("An axiom without a premise is HELD only when some world gave a value to every "
          + "variable of its leading universal quantifiers and to every other free variable.");

  public static final Axiom unvaluedAxiomIsNotExercised = axiom("pw.A16").forAll(a)
      .holds(Reported.and(Selected.of(a)).and(Checkable.of(a)).and(not(HasPremise.of(a)))
          .and(not(Valued.of(a))).implies(HasVerdict.of(a, notExercised)))
      .gloss("An axiom that can be checked and has no premise, and that no world gave all those "
          + "values, is NOT EXERCISED.");

  public static final Axiom unmetPremiseIsNotExercised = axiom("pw.A17").forAll(a)
      .holds(Reported.and(Selected.of(a)).and(Checkable.of(a)).and(HasPremise.of(a))
          .and(not(PremiseTrue.of(a))).implies(HasVerdict.of(a, notExercised)))
      .gloss("An axiom that can be checked and whose premise was never true is NOT EXERCISED.");

  public static final Axiom unboundAxiomIsNotBound = axiom("pw.A18").forAll(a)
      .holds(Reported.and(Selected.of(a)).and(not(Checkable.of(a)))
          .implies(HasVerdict.of(a, notBound)))
      .gloss("An axiom that uses a symbol the binding does not declare is NOT BOUND.");

  public static final Axiom violationExitsWithOne = axiom("pw.A4").forAll(a)
      .holds(HasVerdict.of(a, violated).and(Exited).implies(Exit1))
      .gloss("A command-line check that gives a VIOLATED verdict ends with exit status 1.");

  public static final Axiom cleanCheckExitsWithZero = axiom("pw.A5")
      .holds(Reported.and(Exited).and(not(exists(a, HasVerdict.of(a, violated))))
          .and(not(RecorderFaulted)).implies(Exit0.or(Exit4)))
      .gloss("A command-line check with a report, no VIOLATED verdict and no recorder fault ends "
          + "with exit status 0, or 4 when the machine report could not be written.");

  public static final Axiom faultedCheckExitsWithThree = axiom("pw.A6")
      .holds(Reported.and(Exited).and(not(exists(a, HasVerdict.of(a, violated))))
          .and(RecorderFaulted).implies(Exit3.or(Exit4)))
      .gloss("A command-line check with a report, no VIOLATED verdict and a recorder fault ends "
          + "with exit status 3, or 4 when the machine report could not be written.");

  public static final Axiom noReportExitsWithTwo = axiom("pw.A7")
      .holds(Exited.and(not(Reported)).implies(Exit2))
      .gloss("A command-line check that produces no report ends with exit status 2.");

  public static final Axiom exitFourNeedsAReportWithoutViolation = axiom("pw.A19")
      .holds(Exit4.implies(Reported.and(not(exists(a, HasVerdict.of(a, violated))))))
      .gloss("A check that ends with exit status 4 produced its report and gave no VIOLATED "
          + "verdict.");

  public static final Axiom exitTwoGivesNoVerdict = axiom("pw.A8").forAll(a, v)
      .holds(Exit2.implies(not(HasVerdict.of(a, v))))
      .gloss("A check that ends with exit status 2 gives no verdict.");

  public static final Axiom faultedReportSaysUnreliable = axiom("pw.A9")
      .holds(Printed.and(RecorderFaulted).implies(SaysUnreliable))
      .gloss("When the report of a trace with a recorder fault is written out, it says the result "
          + "is unreliable.");

  public static final Axiom neverTrueSymbolIsNamed = axiom("pw.A10").forAll(x)
      .holds(Reported.and(Bound.of(x)).and(not(HadFact.of(x))).implies(NamedNeverTrue.of(x)))
      .gloss("The report names every bound symbol that no world made true.");

  /**
   * Origin: domain_spec.md, Exit status: "2 when the input of the check cannot be used, and then
   * no verdict is given"; domain_spec.md, Machine report: "When the input of the check cannot be
   * used, it states the cause and gives no verdict."; architecture.md, Checking use case,
   * Scenario 3: "the cause is reported, no verdict is given, and the exit status is 2".
   *
   * <p>This axiom states only that part of these sentences which concerns a call of
   * {@code Checker.check} that ends by rejecting its input. It leaves out the model that cannot
   * be loaded and the trace that cannot be read, which end before {@code Checker.check}, the cause
   * reported and the exit status. {@code Rejected} is reported at the throw of {@code check} and
   * {@code HasVerdict} at the return of {@code judge}, so neither defines the other.
   */
  public static final Axiom rejectedInputGetsNoVerdict = axiom("pw.A20").forAll(a, v)
      .holds(Rejected.implies(not(HasVerdict.of(a, v))))
      .gloss("When a check ends by rejecting its input, no axiom has a verdict in that check.");

  private CheckerModel() {}

  /** Returns the model of the checker. */
  public static Model model() {
    return Model.of(
        List.of(Axiom, Verdict, Symbol, violated, held, notExercised, notBound, InModel,
            NamesAxioms, Named, HasVerdict, HasPremise, PremiseTrue, Checkable, Valued, Reported,
            Printed, SaysUnreliable, RecorderFaulted, Bound, HadFact, NamedNeverTrue, Exit0,
            Exit1, Exit2, Exit3, Exit4, Exited, Selected, Rejected),
        List.of(everyAxiomGetsAVerdict, onlyNamedAxiomsGetAVerdict, noAxiomHasTwoVerdicts,
            heldNeedsATruePremise, heldWithoutPremiseNeedsValues, unvaluedAxiomIsNotExercised,
            unmetPremiseIsNotExercised, unboundAxiomIsNotBound, violationExitsWithOne,
            cleanCheckExitsWithZero, faultedCheckExitsWithThree, noReportExitsWithTwo,
            exitFourNeedsAReportWithoutViolation,
            exitTwoGivesNoVerdict, faultedReportSaysUnreliable, neverTrueSymbolIsNamed,
            rejectedInputGetsNoVerdict));
  }
}
