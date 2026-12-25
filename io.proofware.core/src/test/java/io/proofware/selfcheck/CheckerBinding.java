package io.proofware.selfcheck;

import io.proofware.Binding;
import io.proofware.Facts;
import io.proofware.Probes;
import io.proofware.check.Report;
import io.proofware.model.Axiom;
import io.proofware.model.Formula;
import io.proofware.model.Function;
import io.proofware.model.Model;
import io.proofware.trace.TraceRecord;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Binds the symbols of {@link CheckerModel} to events of the checker.
 *
 * <p>A world is one check: one call of the six-argument {@code Main.run}, which every run of the
 * command line passes once, or one call of the three-argument
 * {@code Checker.check} outside {@code Main.run}. The inputs of a check are read from the
 * arguments of {@code Checker.check}; a verdict from the return of {@code Checker.judge};
 * {@code PremiseTrue} and {@code Valued} from {@code Evaluation.holds}, the evaluator one layer
 * below the verdict; {@code Rejected} from the throw of {@code Checker.check} when the exception
 * is a {@code CheckInputException}, so a throw of another kind, or a return, is not a rejection.
 * No entry is paired with its end: an end with no entry is not reported. Classes are named by
 * string, so this binding loads no checker class.
 */
public final class CheckerBinding implements Binding {
  static final String MAIN = "io.proofware.check.Main";
  static final String CHECKER = "io.proofware.check.Checker";
  static final String EVALUATION = "io.proofware.check.Evaluation";
  static final String INPUT_REJECTED = "io.proofware.check.CheckInputException";
  static final String REPORT = "io.proofware.check.Report";

  /** The bound symbols. Exited and Selected are defined by a formula, so they are not bound. */
  static final List<String> SYMBOLS = List.of("violated", "held", "notExercised", "notBound",
      "InModel", "NamesAxioms", "Named", "HasVerdict", "HasPremise", "PremiseTrue", "Checkable",
      "Valued", "Reported", "Printed", "SaysUnreliable", "RecorderFaulted", "Bound", "HadFact",
      "NamedNeverTrue", "Exit0", "Exit1", "Exit2", "Exit3", "Exit4", "Rejected");

  /** The axiom {@code Checker.judge} is judging on this thread. */
  private static final ThreadLocal<Judged> JUDGED = new ThreadLocal<>();

  /** Creates the binding. The agent calls this once. */
  public CheckerBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols(SYMBOLS.toArray(String[]::new));

    probes.onEnter(MAIN, "run", (call, facts) -> {
      if (call.args().length == 6) {
        open(facts);
      }
    });
    probes.onReturn(MAIN, "run", (call, facts) -> {
      if (call.args().length != 6) {
        return;
      }
      int status = (Integer) call.result();
      if (status == 0) {
        facts.fact("Exit0");
      } else if (status == 1) {
        facts.fact("Exit1");
      } else if (status == 2) {
        facts.fact("Exit2");
      } else if (status == 3) {
        facts.fact("Exit3");
      } else if (status == 4) {
        facts.fact("Exit4");
      }
    });

    probes.onEnter(CHECKER, "check", (call, facts) -> {
      if (!onStack(MAIN, "run")) {
        open(facts);
      }
      Model model = call.arg(0);
      List<TraceRecord> trace = call.arg(1);
      Set<String> only = call.arg(2);
      inputs(model, trace, only, facts);
    });
    probes.onReturn(CHECKER, "check", (call, facts) -> {
      facts.fact("Reported");
      for (String symbol : ((Report) call.result()).neverTrue()) {
        facts.fact("NamedNeverTrue", symbol);
      }
    });

    probes.onThrow(CHECKER, "check", (call, facts) -> {
      if (call.thrown().getClass().getName().equals(INPUT_REJECTED)) {
        facts.fact("Rejected");
      }
    });

    probes.onEnter(CHECKER, "judge", (call, facts) -> JUDGED.set(Judged.of(call.arg(0))));
    probes.onReturn(CHECKER, "judge", (call, facts) -> {
      JUDGED.remove();
      Report.Entry entry = (Report.Entry) call.result();
      facts.fact("HasVerdict", entry.id(), entry.verdict().name());
    });

    probes.onEnter(EVALUATION, "holds", (call, facts) -> {
      Judged judged = JUDGED.get();
      if (judged != null && judged.conjuncts().isEmpty() && call.arg(0) == judged.conclusion()
          && topLevelHolds()) {
        facts.fact("Valued", judged.id());
      }
    });
    probes.onReturn(EVALUATION, "holds", (call, facts) -> {
      Judged judged = JUDGED.get();
      if (judged != null && !judged.conjuncts().isEmpty()
          && call.arg(0) == judged.conjuncts().getLast()
          && Boolean.TRUE.equals(call.result()) && topLevelHolds()) {
        facts.fact("PremiseTrue", judged.id());
      }
    });

    probes.onReturn(REPORT, "text", (call, facts) -> {
      facts.fact("Printed");
      if (((String) call.result()).contains("result: unreliable")) {
        facts.fact("SaysUnreliable");
      }
    });
  }

  /** Opens the world of a new check and gives the verdict constants their values in it. */
  private static void open(Facts facts) {
    facts.world(new Object());
    facts.fact("violated", "VIOLATED");
    facts.fact("held", "HELD");
    facts.fact("notExercised", "NOT_EXERCISED");
    facts.fact("notBound", "NOT_BOUND");
  }

  /** The facts of the inputs of a check: its model, its trace and the axioms it names. */
  private static void inputs(Model model, List<TraceRecord> trace, Set<String> only,
      Facts facts) {
    if (!only.isEmpty()) {
      facts.fact("NamesAxioms");
    }
    for (String id : only) {
      facts.fact("Named", id);
    }
    List<String> bound = !trace.isEmpty() && trace.get(0) instanceof TraceRecord.Bound symbols
        ? symbols.symbols() : null;
    for (Axiom axiom : model.axioms()) {
      facts.fact("InModel", axiom.id());
      if (!Judged.of(axiom).conjuncts().isEmpty()) {
        facts.fact("HasPremise", axiom.id());
      }
      if (bound != null && bound.containsAll(Model.symbolsOf(axiom.formula()))) {
        facts.fact("Checkable", axiom.id());
      }
    }
    if (bound == null) {
      return;
    }
    for (String symbol : bound) {
      facts.fact("Bound", symbol);
    }
    if (faulted(model, trace)) {
      facts.fact("RecorderFaulted");
    }
    for (TraceRecord record : trace) {
      if (record instanceof TraceRecord.End) {
        break;
      }
      if (record instanceof TraceRecord.Fact fact) {
        facts.fact("HadFact", fact.symbol());
      }
    }
  }

  /**
   * Returns true when the trace shows a recorder fault: a fault line, no end line, dropped facts,
   * failed probes, or a function with two values for the same arguments in one world.
   */
  private static boolean faulted(Model model, List<TraceRecord> trace) {
    Map<List<Object>, String> values = new HashMap<>();
    for (TraceRecord record : trace) {
      switch (record) {
        case TraceRecord.Fault fault -> {
          return true;
        }
        case TraceRecord.End end -> {
          return end.dropped() > 0 || end.probeFailures() > 0;
        }
        case TraceRecord.Fact fact -> {
          if (model.symbol(fact.symbol()) instanceof Function && !fact.names().isEmpty()) {
            List<Object> key = new ArrayList<>(List.of(fact.world(), fact.symbol()));
            key.addAll(fact.names().subList(0, fact.names().size() - 1));
            String value = fact.names().getLast();
            String known = values.putIfAbsent(key, value);
            if (known != null && !known.equals(value)) {
              return true;
            }
          }
        }
        default -> {}
      }
    }
    return true;
  }

  /** True when this thread is inside exactly one call of {@code Evaluation.holds}. */
  private static boolean topLevelHolds() {
    return StackWalker.getInstance().walk(frames -> frames
        .filter(frame -> frame.getClassName().equals(EVALUATION)
            && frame.getMethodName().equals("holds"))
        .count()) == 1;
  }

  private static boolean onStack(String className, String methodName) {
    return StackWalker.getInstance().walk(frames -> frames.anyMatch(frame ->
        frame.getClassName().equals(className) && frame.getMethodName().equals(methodName)));
  }

  /**
   * An axiom read as {@code ∀x. premise → conclusion}, as this binding reads it from the model.
   *
   * @param id the axiom identifier
   * @param conjuncts the parts of its premise; empty when it has none
   * @param conclusion the formula that must hold when the premise does
   */
  record Judged(String id, List<Formula> conjuncts, Formula conclusion) {

    static Judged of(Axiom axiom) {
      Formula body = Objects.requireNonNull(axiom.formula());
      while (body instanceof Formula.Quantified quantified && quantified.universal()) {
        body = quantified.body();
      }
      if (!(body instanceof Formula.Implies implies)) {
        return new Judged(axiom.id(), List.of(), body);
      }
      List<Formula> conjuncts = implies.premise() instanceof Formula.And and
          ? and.parts() : List.of(implies.premise());
      return new Judged(axiom.id(), conjuncts, implies.conclusion());
    }
  }
}
