package io.proofware.check;

import io.proofware.model.AppliedFunction;
import io.proofware.model.Atom;
import io.proofware.model.Const;
import io.proofware.model.Definition;
import io.proofware.model.Dsl;
import io.proofware.model.Formula;
import io.proofware.model.Model;
import io.proofware.model.Numeral;
import io.proofware.model.Predicate;
import io.proofware.model.Sort;
import io.proofware.model.Successor;
import io.proofware.model.Symbol;
import io.proofware.model.Term;
import io.proofware.model.Var;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import java.util.Set;
import java.util.stream.LongStream;

/**
 * Evaluates formulas in one world.
 *
 * <p>A variable ranges over the individuals of its sort that the world recorded. A state is the
 * order of a fact. A fluent holds from the state of its fact onward. A symbol with no fact is
 * false, and a function with no fact has no value: an atom or a comparison on it is false.
 *
 * <p>A number is a {@code Long} everywhere. A variable of sort {@code Nat} ranges over the segment
 * 0..B of the world, where B is the largest number the world records or the model writes, plus the
 * deepest nesting of {@code succ} that evaluation can build, definitions expanded. A model with no
 * numeric sort has no segment.
 * {@link Worlds} has checked that every name in a numeric place is a natural number.
 */
final class Evaluation {
  /** The cap on B that a check uses unless it is given another. */
  static final long DEFAULT_CAP = 1000;

  private static final String NAT = Dsl.NAT.name();

  private final World world;
  private final Map<String, List<Object>> domains = new HashMap<>();
  private final OptionalLong segment;

  /**
   * Builds the domains of one world.
   *
   * @param cap the largest B allowed; {@link Checker} keeps it from 0 to half of
   *     {@code Long.MAX_VALUE}, so that no successor in the model overflows
   * @throws CheckInputException when B is above {@code cap}
   */
  Evaluation(Model model, World world, long cap) {
    this.world = world;
    long[] largest = {model.largestNumeral()};
    Map<String, Set<Object>> found = new HashMap<>();
    world.elements().forEach((sort, names) -> {
      if (sort.equals(NAT)) {
        names.forEach(name -> largest[0] = Math.max(largest[0], Long.parseLong(name)));
      } else {
        individuals(found, sort).addAll(names);
      }
    });
    Set<Object> states = individuals(found, Dsl.STATE.name());
    states.add(0L);
    states.add((long) world.last());
    for (String name : world.symbolsWithFacts()) {
      Symbol symbol = model.symbol(name);
      List<Sort<?>> sorts = model.factSorts(name);
      boolean fluent = symbol instanceof Predicate predicate && predicate.fluent();
      world.facts(name).forEach((names, at) -> {
        for (int i = 0; i < names.size(); i++) {
          if (sorts.get(i).name().equals(NAT)) {
            largest[0] = Math.max(largest[0], Long.parseLong(names.get(i)));
          } else {
            individuals(found, sorts.get(i).name()).add(names.get(i));
          }
        }
        if (fluent) {
          states.add((long) at.sequence());
        }
      });
    }
    found.forEach((sort, values) -> domains.put(sort, sorted(values)));
    if (model.usesNat()) {
      long top = top(world, largest[0], model.deepestSuccessor(), cap);
      domains.put(NAT, LongStream.rangeClosed(0, top).boxed().map(Object.class::cast).toList());
      segment = OptionalLong.of(top);
    } else {
      segment = OptionalLong.empty();
    }
  }

  /** B: the largest number plus the deepest successor nesting, which must not pass the cap. */
  private static long top(World world, long largest, int nesting, long cap) {
    long needed = largest > Long.MAX_VALUE - nesting ? Long.MAX_VALUE : largest + nesting;
    if (needed > cap) {
      throw new CheckInputException("world " + world.id() + " needs the number " + needed
          + ", which is above the cap of " + cap);
    }
    return needed;
  }

  /** The top B of the segment 0..B of this world; empty when the model has no numeric sort. */
  OptionalLong segment() {
    return segment;
  }

  private static Set<Object> individuals(Map<String, Set<Object>> found, String sort) {
    return found.computeIfAbsent(sort, unused -> new LinkedHashSet<>());
  }

  private static List<Object> sorted(Set<Object> values) {
    List<Object> out = new ArrayList<>(values);
    out.sort(Comparator.comparing((Object value) -> value instanceof Long ? 0 : 1)
        .thenComparing(value -> value instanceof Long number ? number : 0L)
        .thenComparing(Object::toString));
    return out;
  }

  World world() {
    return world;
  }

  /**
   * Gives each of {@code variables} every value of its sort in turn, on top of {@code given}.
   *
   * @return true when {@code visit} returned true for an assignment, which stops the walk
   */
  boolean forEach(List<Var<?>> variables, Map<String, Object> given,
      java.util.function.Predicate<Map<String, Object>> visit) {
    return forEach(variables, 0, given, visit);
  }

  private boolean forEach(List<Var<?>> variables, int index, Map<String, Object> given,
      java.util.function.Predicate<Map<String, Object>> visit) {
    if (index == variables.size()) {
      return visit.test(given);
    }
    Var<?> variable = variables.get(index);
    for (Object value : domains.getOrDefault(variable.sort().name(), List.of())) {
      Map<String, Object> next = new LinkedHashMap<>(given);
      next.put(variable.letter(), value);
      if (forEach(variables, index + 1, next, visit)) {
        return true;
      }
    }
    return false;
  }

  boolean holds(Formula formula, Map<String, Object> values) {
    return switch (formula) {
      case Atom atom -> atom(atom, values);
      case Formula.Comparison comparison -> compare(comparison.operator(),
          value(comparison.left(), values), value(comparison.right(), values));
      case Formula.Not not -> !holds(not.body(), values);
      case Formula.And and -> and.parts().stream().allMatch(part -> holds(part, values));
      case Formula.Or or -> or.parts().stream().anyMatch(part -> holds(part, values));
      case Formula.Implies implies ->
          !holds(implies.premise(), values) || holds(implies.conclusion(), values);
      case Formula.Iff iff -> holds(iff.left(), values) == holds(iff.right(), values);
      case Formula.Quantified quantified -> quantified.universal()
          ? !forEach(quantified.variables(), values,
              assigned -> !holds(quantified.body(), assigned))
          : forEach(quantified.variables(), values,
              assigned -> holds(quantified.body(), assigned));
    };
  }

  private boolean atom(Atom atom, Map<String, Object> values) {
    List<Object> arguments = new ArrayList<>();
    for (Term<?> argument : atom.arguments()) {
      arguments.add(value(argument, values));
    }
    if (atom.predicate() instanceof Definition definition) {
      Map<String, Object> inner = new LinkedHashMap<>();
      for (int i = 0; i < definition.parameters().size(); i++) {
        inner.put(definition.parameters().get(i).letter(), arguments.get(i));
      }
      return holds(definition.body(), inner);
    }
    World.FactAt at = recorded(atom.predicate(), arguments);
    return at != null && (!atom.predicate().fluent()
        || (arguments.get(0) instanceof Long state && at.sequence() <= state));
  }

  /**
   * The fact recorded for a predicate and these values, or null when there is none.
   *
   * <p>For a fluent the first value is its state. It is not looked at here: the fact says from
   * which state on the fluent holds.
   */
  World.FactAt recorded(Predicate predicate, List<Object> arguments) {
    if (arguments.contains(null)) {
      return null;
    }
    return world.facts(predicate.name()).get(names(predicate.fluent()
        ? arguments.subList(1, arguments.size()) : arguments));
  }

  private static List<String> names(List<Object> values) {
    List<String> out = new ArrayList<>();
    for (Object value : values) {
      out.add(value.toString());
    }
    return out;
  }

  private static boolean compare(Formula.Operator operator, Object left, Object right) {
    if (left == null || right == null) {
      return false;
    }
    return switch (operator) {
      case EQ -> left.equals(right);
      case NE -> !left.equals(right);
      case LT -> left instanceof Long a && right instanceof Long b && a < b;
    };
  }

  /**
   * The value of a term: a name, a state or a number; null when it has none. A numeral and a
   * successor have a value in every world, above the segment too.
   */
  Object value(Term<?> term, Map<String, Object> values) {
    return switch (term) {
      case Var<?> variable -> values.get(variable.letter());
      case Const<?> constant ->
          valueOf(constant.sort(), function(constant.name(), List.of()));
      case Numeral numeral -> numeral.value();
      case Successor successor -> value(successor.of(), values) instanceof Long number
          ? number + 1 : null;
      case AppliedFunction<?> applied -> {
        List<Object> arguments = new ArrayList<>();
        for (Term<?> argument : applied.arguments()) {
          arguments.add(value(argument, values));
        }
        yield arguments.contains(null) ? null : valueOf(applied.function().result(),
            function(applied.function().name(), arguments));
      }
    };
  }

  /** The value a recorded name stands for: a {@code Long} in a numeric sort, else the name. */
  private static Object valueOf(Sort<?> sort, String name) {
    return name != null && sort.name().equals(NAT) ? (Object) Long.parseLong(name) : name;
  }

  private String function(String function, List<Object> arguments) {
    List<String> wanted = names(arguments);
    for (List<String> recorded : world.facts(function).keySet()) {
      if (recorded.subList(0, recorded.size() - 1).equals(wanted)) {
        return recorded.get(recorded.size() - 1);
      }
    }
    return null;
  }
}
