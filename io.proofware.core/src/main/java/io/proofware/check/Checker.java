package io.proofware.check;

import io.proofware.model.AppliedFunction;
import io.proofware.model.Atom;
import io.proofware.model.Axiom;
import io.proofware.model.Const;
import io.proofware.model.Definition;
import io.proofware.model.Formula;
import io.proofware.model.Model;
import io.proofware.model.Numeral;
import io.proofware.model.Successor;
import io.proofware.model.Term;
import io.proofware.model.Var;
import io.proofware.trace.TraceRecord;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Gives every axiom of a model one verdict over a trace.
 *
 * <p>An axiom is read as {@code ∀x. premise → conclusion}. It is evaluated in each world
 * separately. A verdict speaks about the recorded runs only: it never says that an axiom is proven.
 */
public final class Checker {
  private final Worlds trace;
  private final List<Evaluation> evaluations = new ArrayList<>();

  private Checker(Model model, Worlds trace, long cap) {
    this.trace = trace;
    for (World world : trace.all()) {
      evaluations.add(new Evaluation(model, world, cap));
    }
  }

  /**
   * Checks the axioms of {@code model} named in {@code only}, or every axiom when it is empty.
   *
   * @throws CheckInputException when the trace does not fit the model, or {@code only} names an
   *     axiom identifier the model does not hold, or a world needs a number above the default cap
   */
  static Report check(Model model, List<TraceRecord> trace, Set<String> only) {
    return check(model, trace, only, Evaluation.DEFAULT_CAP);
  }

  /**
   * Checks as {@link #check(Model, List, Set)}, with {@code cap} as the largest number a world may
   * need.
   *
   * @throws CheckInputException as there, with {@code cap} in place of the default cap
   * @throws IllegalArgumentException when {@code cap} is below 0 or above half of
   *     {@code Long.MAX_VALUE}, so that no successor in a model could overflow
   */
  static Report check(Model model, List<TraceRecord> trace, Set<String> only, long cap) {
    if (cap < 0 || cap > Long.MAX_VALUE / 2) {
      throw new IllegalArgumentException("the cap is not between 0 and " + Long.MAX_VALUE / 2);
    }
    Set<String> unknown = new LinkedHashSet<>(only);
    model.axioms().forEach(axiom -> unknown.remove(axiom.id()));
    if (!unknown.isEmpty()) {
      throw new CheckInputException("the model has no axiom " + String.join(", ", unknown));
    }
    Checker checker = new Checker(model, Worlds.load(model, trace), cap);
    List<Report.Entry> entries = new ArrayList<>();
    for (Axiom axiom : model.axioms()) {
      if (only.isEmpty() || only.contains(axiom.id())) {
        entries.add(checker.judge(axiom));
      }
    }
    return new Report(entries, checker.trace, checker.neverTrue(), checker.segments());
  }

  /** The top B of the segment of each world that has one, by world number. */
  private Map<Integer, Long> segments() {
    Map<Integer, Long> out = new LinkedHashMap<>();
    for (Evaluation evaluation : evaluations) {
      evaluation.segment().ifPresent(top -> out.put(evaluation.world().id(), top));
    }
    return out;
  }

  private List<String> neverTrue() {
    List<String> out = new ArrayList<>(trace.bound());
    for (World world : trace.all()) {
      out.removeAll(world.symbolsWithFacts());
    }
    return out;
  }

  private Report.Entry judge(Axiom axiom) {
    List<String> unbound = Model.symbolsOf(axiom.formula()).stream()
        .filter(symbol -> !trace.bound().contains(symbol)).sorted().toList();
    if (!unbound.isEmpty()) {
      return new Report.Entry(axiom.id(), Verdict.NOT_BOUND,
          List.of(String.join(", ", unbound)));
    }
    return verdict(axiom.id(), Shape.of(axiom));
  }

  private Report.Entry verdict(String id, Shape shape) {
    int exercised = 0;
    int violated = 0;
    int furthest = -1;
    List<String> firstViolation = null;
    for (Evaluation evaluation : evaluations) {
      Outcome outcome = new Outcome();
      step(evaluation, shape, 0, new LinkedHashMap<>(), outcome);
      furthest = Math.max(furthest, outcome.furthest);
      if (shape.conjuncts().isEmpty() ? outcome.evaluated : outcome.premiseHeld) {
        exercised++;
      }
      if (outcome.violation != null) {
        violated++;
        if (firstViolation == null) {
          firstViolation = violation(evaluation, shape, outcome.violation);
        }
      }
    }
    int worlds = evaluations.size();
    if (firstViolation != null) {
      firstViolation.set(0,
          "in " + violated + " of " + worlds + " worlds; " + firstViolation.get(0));
      return new Report.Entry(id, Verdict.VIOLATED, firstViolation);
    }
    if (exercised > 0) {
      return new Report.Entry(id, Verdict.HELD, List.of(
          (shape.conjuncts().isEmpty() ? "evaluated in " : "premise true in ")
              + exercised + " of " + worlds + " worlds"));
    }
    return new Report.Entry(id, Verdict.NOT_EXERCISED, List.of(shape.conjuncts().isEmpty()
        ? "no world gives the variables a value"
        : "premise never true; first part never met: "
            + shape.conjuncts().get(furthest + 1).text()));
  }

  /**
   * Meets the conjuncts of the premise one by one, then tries the conclusion.
   *
   * @return true when a violation was found, which ends the search in this world
   */
  private boolean step(Evaluation evaluation, Shape shape, int index, Map<String, Object> values,
      Outcome outcome) {
    if (index == shape.conjuncts().size()) {
      outcome.premiseHeld = true;
      List<Var<?>> rest = unassigned(shape.prefix(), values);
      for (Var<?> variable : unassigned(free(shape.conclusion()), values)) {
        if (rest.stream().noneMatch(known -> known.letter().equals(variable.letter()))) {
          rest.add(variable);
        }
      }
      return evaluation.forEach(rest, values, assigned -> {
        outcome.evaluated = true;
        if (evaluation.holds(shape.conclusion(), assigned)) {
          return false;
        }
        outcome.violation = assigned;
        return true;
      });
    }
    Formula conjunct = shape.conjuncts().get(index);
    return evaluation.forEach(unassigned(free(conjunct), values), values, assigned -> {
      if (!evaluation.holds(conjunct, assigned)) {
        return false;
      }
      outcome.furthest = Math.max(outcome.furthest, index);
      return step(evaluation, shape, index + 1, assigned, outcome);
    });
  }

  private static List<Var<?>> unassigned(List<Var<?>> variables, Map<String, Object> values) {
    List<Var<?>> out = new ArrayList<>();
    for (Var<?> variable : variables) {
      if (!values.containsKey(variable.letter())) {
        out.add(variable);
      }
    }
    return out;
  }

  /** The test of the world, the violating values and the code location of each fact involved. */
  private List<String> violation(Evaluation evaluation, Shape shape, Map<String, Object> values) {
    List<String> lines = new ArrayList<>();
    lines.add("first: " + evaluation.world().test());
    List<String> assignment = new ArrayList<>();
    values.forEach((variable, value) -> assignment.add(variable + "=" + value));
    lines.add(String.join("  ", assignment));
    Set<String> sites = new LinkedHashSet<>();
    shape.conjuncts().forEach(conjunct -> sites(conjunct, evaluation, values, sites));
    sites(shape.conclusion(), evaluation, values, sites);
    lines.addAll(sites);
    return lines;
  }

  private static void sites(Formula formula, Evaluation evaluation, Map<String, Object> values,
      Set<String> out) {
    switch (formula) {
      case Atom atom -> {
        if (!(atom.predicate() instanceof Definition)) {
          List<Object> arguments = new ArrayList<>();
          atom.arguments().forEach(argument -> arguments.add(evaluation.value(argument, values)));
          World.FactAt at = evaluation.recorded(atom.predicate(), arguments);
          if (at != null) {
            out.add(atom.predicate().name() + " at " + at.site());
          }
        }
      }
      case Formula.Not not -> sites(not.body(), evaluation, values, out);
      case Formula.And and -> and.parts().forEach(part -> sites(part, evaluation, values, out));
      case Formula.Or or -> or.parts().forEach(part -> sites(part, evaluation, values, out));
      case Formula.Implies implies -> {
        sites(implies.premise(), evaluation, values, out);
        sites(implies.conclusion(), evaluation, values, out);
      }
      case Formula.Iff iff -> {
        sites(iff.left(), evaluation, values, out);
        sites(iff.right(), evaluation, values, out);
      }
      case Formula.Quantified quantified -> sites(quantified.body(), evaluation, values, out);
      case Formula.Comparison comparison -> {}
    }
  }

  /** The variables of a formula that no quantifier inside it binds, in the order they occur. */
  private static List<Var<?>> free(Formula formula) {
    Map<String, Var<?>> out = new LinkedHashMap<>();
    free(formula, Set.of(), out);
    return new ArrayList<>(out.values());
  }

  private static void free(Formula formula, Set<String> bound, Map<String, Var<?>> out) {
    switch (formula) {
      case Atom atom -> atom.arguments().forEach(argument -> free(argument, bound, out));
      case Formula.Comparison comparison -> {
        free(comparison.left(), bound, out);
        free(comparison.right(), bound, out);
      }
      case Formula.Not not -> free(not.body(), bound, out);
      case Formula.And and -> and.parts().forEach(part -> free(part, bound, out));
      case Formula.Or or -> or.parts().forEach(part -> free(part, bound, out));
      case Formula.Implies implies -> {
        free(implies.premise(), bound, out);
        free(implies.conclusion(), bound, out);
      }
      case Formula.Iff iff -> {
        free(iff.left(), bound, out);
        free(iff.right(), bound, out);
      }
      case Formula.Quantified quantified -> {
        Set<String> inner = new LinkedHashSet<>(bound);
        quantified.variables().forEach(variable -> inner.add(variable.letter()));
        free(quantified.body(), inner, out);
      }
    }
  }

  private static void free(Term<?> term, Set<String> bound, Map<String, Var<?>> out) {
    switch (term) {
      case Var<?> variable -> {
        if (!bound.contains(variable.letter())) {
          out.putIfAbsent(variable.letter(), variable);
        }
      }
      case Const<?> constant -> {}
      case Numeral numeral -> {}
      case Successor successor -> free(successor.of(), bound, out);
      case AppliedFunction<?> applied ->
          applied.arguments().forEach(argument -> free(argument, bound, out));
    }
  }

  /**
   * An axiom as the checker reads it.
   *
   * @param prefix the variables of its leading universal quantifiers
   * @param conjuncts the parts of its premise; empty when it has none
   * @param conclusion what must hold when the premise does
   */
  private record Shape(List<Var<?>> prefix, List<Formula> conjuncts, Formula conclusion) {

    static Shape of(Axiom axiom) {
      List<Var<?>> prefix = new ArrayList<>(axiom.forAll());
      Formula body = axiom.formula();
      while (body instanceof Formula.Quantified quantified && quantified.universal()) {
        prefix.addAll(quantified.variables());
        body = quantified.body();
      }
      if (!(body instanceof Formula.Implies implies)) {
        return new Shape(prefix, List.of(), body);
      }
      List<Formula> conjuncts = implies.premise() instanceof Formula.And and
          ? and.parts() : List.of(implies.premise());
      return new Shape(prefix, conjuncts, implies.conclusion());
    }
  }

  /** What one world showed about one axiom. */
  private static final class Outcome {
    private boolean premiseHeld;
    private boolean evaluated;
    private int furthest = -1;
    private Map<String, Object> violation;
  }
}
