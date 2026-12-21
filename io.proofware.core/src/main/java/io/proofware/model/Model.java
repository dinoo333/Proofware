package io.proofware.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * A model: the signature a model class declares and its identified axioms.
 *
 * <p>A model is built only by {@link #of}, which rejects a model the checker could not evaluate.
 * The built-in sort {@link Dsl#STATE} belongs to every model. The built-in sort {@link Dsl#NAT}
 * belongs to a model that uses it, and no model may declare a sort of that name.
 */
public final class Model {
  private final List<Axiom> axioms;
  private final Map<String, Symbol> symbols = new LinkedHashMap<>();
  private final Set<String> sorts = new LinkedHashSet<>();
  private final Set<String> ids = new HashSet<>();
  private final Set<String> sortNames = new HashSet<>();
  private final Set<Definition> checkedDefinitions = new HashSet<>();
  private long largestNumeral;
  private int deepestSuccessor;

  private Model(List<? extends Declaration> declarations, List<Axiom> axioms) {
    sorts.add(Dsl.STATE.name());
    for (Declaration declaration : declarations) {
      declare(declaration);
    }
    for (Symbol symbol : List.copyOf(symbols.values())) {
      used(symbol, "symbol " + symbol.name());
    }
    Set<String> axiomIds = new HashSet<>();
    for (Axiom axiom : axioms) {
      if (axiom == null) {
        throw new ModelException("an axiom is null");
      }
      if (axiom.id() == null) {
        throw new ModelException("an axiom has no identifier");
      }
      if (!axiomIds.add(axiom.id()) || !ids.add(axiom.id())) {
        throw new ModelException("the identifier " + axiom.id() + " is used twice");
      }
      new Scope("axiom " + axiom.id()).axiom(axiom);
    }
    this.axioms = List.copyOf(axioms);
    for (Axiom axiom : this.axioms) {
      deepestSuccessor = Math.max(deepestSuccessor, reach(axiom.formula(), Map.of()));
    }
    for (Symbol symbol : symbols.values()) {
      if (symbol instanceof Definition definition) {
        deepestSuccessor = Math.max(deepestSuccessor, reach(definition.body(), Map.of()));
      }
    }
  }

  /**
   * The deepest nesting of successors that evaluating {@code formula} can build. {@code depths}
   * gives the nesting of the term each definition parameter stands for. A definition applied to a
   * term is expanded with its parameters at the nesting of its arguments. A definition holds only
   * definitions built before it, so the expansion ends.
   */
  private static int reach(Formula formula, Map<String, Integer> depths) {
    return switch (formula) {
      case Atom atom -> {
        int deepest = 0;
        List<Integer> arguments = new ArrayList<>();
        for (Term<?> argument : atom.arguments()) {
          int depth = nesting(argument, depths);
          arguments.add(depth);
          deepest = Math.max(deepest, depth);
        }
        if (atom.predicate() instanceof Definition definition) {
          Map<String, Integer> inner = new HashMap<>();
          for (int i = 0; i < arguments.size(); i++) {
            inner.put(definition.parameters().get(i).letter(), arguments.get(i));
          }
          deepest = Math.max(deepest, reach(definition.body(), inner));
        }
        yield deepest;
      }
      case Formula.Comparison comparison -> Math.max(nesting(comparison.left(), depths),
          nesting(comparison.right(), depths));
      case Formula.Not not -> reach(not.body(), depths);
      case Formula.And and -> reachAll(and.parts(), depths);
      case Formula.Or or -> reachAll(or.parts(), depths);
      case Formula.Implies implies -> Math.max(reach(implies.premise(), depths),
          reach(implies.conclusion(), depths));
      case Formula.Iff iff -> Math.max(reach(iff.left(), depths), reach(iff.right(), depths));
      case Formula.Quantified quantified -> {
        Map<String, Integer> inner = new HashMap<>(depths);
        quantified.variables().forEach(variable -> inner.remove(variable.letter()));
        yield reach(quantified.body(), inner);
      }
    };
  }

  private static int reachAll(List<Formula> parts, Map<String, Integer> depths) {
    return parts.stream().mapToInt(part -> reach(part, depths)).max().orElse(0);
  }

  /** The deepest nesting of successors on a path through {@code term}. */
  private static int nesting(Term<?> term, Map<String, Integer> depths) {
    return switch (term) {
      case Successor successor -> 1 + nesting(successor.of(), depths);
      case AppliedFunction<?> applied -> applied.arguments().stream()
          .mapToInt(argument -> nesting(argument, depths)).max().orElse(0);
      case Var<?> variable -> depths.getOrDefault(variable.letter(), 0);
      case Const<?> constant -> 0;
      case Numeral numeral -> 0;
    };
  }

  /**
   * Builds a model.
   *
   * @throws ModelException when the checker could not evaluate it: a null part, a variable that
   *     no quantifier binds, one letter with two sorts in one axiom or definition, two declarations
   *     or axioms with one identifier, two symbols or two sorts with one name, a symbol the model
   *     does not declare, or a symbol applied to the wrong number or sorts of arguments
   */
  public static Model of(List<? extends Declaration> declarations, List<Axiom> axioms) {
    if (declarations == null || axioms == null) {
      throw new ModelException("the declarations or the axioms are null");
    }
    return new Model(declarations, axioms);
  }

  private void declare(Declaration declaration) {
    if (declaration == null) {
      throw new ModelException("a declaration is null");
    }
    if (declaration.id() == null || declaration.name() == null) {
      throw new ModelException("a declaration has a null identifier or name");
    }
    if (!ids.add(declaration.id())) {
      throw new ModelException("the identifier " + declaration.id() + " is used twice");
    }
    switch (declaration) {
      case Sort<?> sort -> {
        if (sort.name().equals(Dsl.STATE.name()) || sort.name().equals(Dsl.NAT.name())
            || !sortNames.add(sort.name())) {
          throw new ModelException("two sorts are named " + sort.name());
        }
        sorts.add(sort.name());
      }
      case Symbol symbol -> {
        if (symbols.putIfAbsent(symbol.name(), symbol) != null) {
          throw new ModelException("two symbols are named " + symbol.name());
        }
      }
    }
  }

  /** Checks a symbol where it is declared or used, and records the sorts it names. */
  private void used(Symbol symbol, String where) {
    if (symbol == null || symbol.name() == null) {
      throw new ModelException(where + " has a null part");
    }
    Symbol declared = symbols.get(symbol.name());
    if (declared == null) {
      throw new ModelException(where + " uses " + symbol.name()
          + ", which the model does not declare");
    }
    if (!declared.equals(symbol)) {
      throw new ModelException("two symbols are named " + symbol.name());
    }
    List<Sort<?>> named = new ArrayList<>();
    switch (symbol) {
      case Definition definition -> {
        if (definition.parameters() == null
            || definition.parameters().stream().anyMatch(Objects::isNull)) {
          throw new ModelException("definition " + definition.name() + " has a null part");
        }
        if (checkedDefinitions.add(definition)) {
          new Scope("definition " + definition.name()).definition(definition);
        }
        named.addAll(definition.sorts());
      }
      case Predicate predicate -> named.addAll(nonNull(predicate.sorts(), where));
      case Function function -> {
        named.addAll(nonNull(function.arguments(), where));
        named.add(function.result());
      }
    }
    for (Sort<?> sort : named) {
      if (sort == null || sort.name() == null) {
        throw new ModelException(where + " has a null part");
      }
      if (sort.name().equals(Dsl.NAT.name()) && !sort.equals(Dsl.NAT)) {
        throw new ModelException(where + " uses a sort named " + sort.name()
            + ", which is the built-in sort");
      }
      sorts.add(sort.name());
    }
  }

  private static List<Sort<?>> nonNull(List<Sort<?>> sorts, String where) {
    if (sorts == null) {
      throw new ModelException(where + " has a null part");
    }
    return sorts;
  }

  /** Returns the axioms, in the order the model class gives them. */
  public List<Axiom> axioms() {
    return axioms;
  }

  /** Returns the declared symbol named {@code name}, or null. */
  public Symbol symbol(String name) {
    return symbols.get(name);
  }

  /** Returns true when {@code name} is the built-in sort or a sort the model declares or uses. */
  public boolean hasSort(String name) {
    return sorts.contains(name);
  }

  /** Returns true when the model uses {@link Dsl#NAT}: a place, a variable, a numeral or more. */
  public boolean usesNat() {
    return sorts.contains(Dsl.NAT.name());
  }

  /** Returns the largest numeral the model writes; 0 when it writes none. */
  public long largestNumeral() {
    return largestNumeral;
  }

  /**
   * Returns the deepest nesting of {@code succ} that evaluation can build; 0 when the model
   * writes none. The nesting of {@code succ(f(succ(x)))} is 2. A definition applied to a term is
   * expanded: with {@code Step(n, k)} defined as {@code k = succ(n)}, the application
   * {@code Step(succ(m), k)} nests 2.
   */
  public int deepestSuccessor() {
    return deepestSuccessor;
  }

  /**
   * Returns the sort of each name a fact of {@code name} carries, in order, or null when it is not
   * declared. A fluent leaves its state out. A function adds the sort of its value.
   */
  public List<Sort<?>> factSorts(String name) {
    return switch (symbols.get(name)) {
      case null -> null;
      case Predicate predicate -> predicate.fluent()
          ? predicate.sorts().subList(1, predicate.sorts().size()) : predicate.sorts();
      case Function function -> {
        List<Sort<?>> out = new ArrayList<>(function.arguments());
        out.add(function.result());
        yield out;
      }
    };
  }

  /**
   * Returns the number of names a fact of {@code name} carries, or -1 when it is not declared.
   *
   * <p>A fluent leaves its state out. A function adds its value.
   */
  public int factSize(String name) {
    return switch (symbols.get(name)) {
      case null -> -1;
      case Predicate predicate -> predicate.sorts().size() - (predicate.fluent() ? 1 : 0);
      case Function function -> function.arguments().size() + 1;
    };
  }

  /** Returns every symbol {@code formula} needs facts for, by name, definitions expanded. */
  public static Set<String> symbolsOf(Formula formula) {
    Set<String> out = new LinkedHashSet<>();
    collect(formula, out);
    return out;
  }

  private static void collect(Formula formula, Set<String> out) {
    switch (formula) {
      case Atom atom -> {
        if (atom.predicate() instanceof Definition definition) {
          collect(definition.body(), out);
        } else {
          out.add(atom.predicate().name());
        }
        atom.arguments().forEach(argument -> collect(argument, out));
      }
      case Formula.Comparison comparison -> {
        collect(comparison.left(), out);
        collect(comparison.right(), out);
      }
      case Formula.Not not -> collect(not.body(), out);
      case Formula.And and -> and.parts().forEach(part -> collect(part, out));
      case Formula.Or or -> or.parts().forEach(part -> collect(part, out));
      case Formula.Implies implies -> {
        collect(implies.premise(), out);
        collect(implies.conclusion(), out);
      }
      case Formula.Iff iff -> {
        collect(iff.left(), out);
        collect(iff.right(), out);
      }
      case Formula.Quantified quantified -> collect(quantified.body(), out);
    }
  }

  private static void collect(Term<?> term, Set<String> out) {
    switch (term) {
      case Var<?> variable -> {}
      case Const<?> constant -> out.add(constant.name());
      case Numeral numeral -> {}
      case Successor successor -> collect(successor.of(), out);
      case AppliedFunction<?> applied -> {
        out.add(applied.function().name());
        applied.arguments().forEach(argument -> collect(argument, out));
      }
    }
  }

  /** The letters of one axiom or one definition, checked as they are met. */
  private final class Scope {
    private final String where;
    private final Map<String, Sort<?>> letters = new HashMap<>();

    Scope(String where) {
      this.where = where;
    }

    void axiom(Axiom axiom) {
      if (axiom.forAll() == null || axiom.gloss() == null) {
        throw nullPart();
      }
      Set<String> bound = new HashSet<>();
      for (Var<?> variable : axiom.forAll()) {
        bound.add(letter(variable));
      }
      formula(axiom.formula(), bound);
    }

    void definition(Definition definition) {
      Set<String> bound = new HashSet<>();
      for (Var<?> parameter : definition.parameters()) {
        bound.add(letter(parameter));
      }
      formula(definition.body(), bound);
    }

    private void formula(Formula formula, Set<String> bound) {
      switch (formula) {
        case null -> throw nullPart();
        case Atom atom -> {
          used(atom.predicate(), where);
          arguments(atom.predicate().name(), atom.predicate().sorts(), atom.arguments(), bound);
        }
        case Formula.Comparison comparison -> {
          if (comparison.operator() == null) {
            throw nullPart();
          }
          Sort<?> left = term(comparison.left(), bound);
          Sort<?> right = term(comparison.right(), bound);
          if (!left.equals(right) || (comparison.operator() == Formula.Operator.LT
              && !left.equals(Dsl.STATE) && !left.equals(Dsl.NAT))) {
            throw new ModelException(where + " compares " + left.name() + " "
                + comparison.operator().symbol() + " " + right.name());
          }
        }
        case Formula.Not not -> formula(not.body(), bound);
        case Formula.And and -> parts(and.parts(), bound);
        case Formula.Or or -> parts(or.parts(), bound);
        case Formula.Implies implies -> {
          formula(implies.premise(), bound);
          formula(implies.conclusion(), bound);
        }
        case Formula.Iff iff -> {
          formula(iff.left(), bound);
          formula(iff.right(), bound);
        }
        case Formula.Quantified quantified -> {
          if (quantified.variables() == null) {
            throw nullPart();
          }
          if (quantified.variables().isEmpty()) {
            throw new ModelException(where + " has a quantifier without variables");
          }
          Set<String> inner = new HashSet<>(bound);
          for (Var<?> variable : quantified.variables()) {
            inner.add(letter(variable));
          }
          formula(quantified.body(), inner);
        }
      }
    }

    private void parts(List<Formula> parts, Set<String> bound) {
      if (parts == null) {
        throw nullPart();
      }
      for (Formula part : parts) {
        formula(part, bound);
      }
    }

    private void arguments(String symbol, List<Sort<?>> wanted, List<Term<?>> arguments,
        Set<String> bound) {
      if (arguments == null) {
        throw nullPart();
      }
      if (arguments.size() != wanted.size()) {
        throw new ModelException(where + ": " + symbol + " takes " + wanted.size()
            + " arguments, found " + arguments.size());
      }
      for (int i = 0; i < arguments.size(); i++) {
        Sort<?> sort = term(arguments.get(i), bound);
        if (!sort.equals(wanted.get(i))) {
          throw new ModelException(where + ": argument " + (i + 1) + " of " + symbol + " is a "
              + sort.name() + ", not a " + wanted.get(i).name());
        }
      }
    }

    /** Checks a term and returns its sort. */
    private Sort<?> term(Term<?> term, Set<String> bound) {
      switch (term) {
        case null -> throw nullPart();
        case Var<?> variable -> {
          if (!bound.contains(letter(variable))) {
            throw new ModelException("variable " + variable.letter() + " is not bound by a "
                + "quantifier in " + where);
          }
          return variable.sort();
        }
        case Const<?> constant -> {
          used(constant, where);
          return constant.sort();
        }
        case Numeral numeral -> {
          sorts.add(Dsl.NAT.name());
          largestNumeral = Math.max(largestNumeral, numeral.value());
          return Dsl.NAT;
        }
        case Successor successor -> {
          Sort<?> inner = term(successor.of(), bound);
          if (!inner.equals(Dsl.NAT)) {
            throw new ModelException(where + " takes the successor of a " + inner.name()
                + ", not of a " + Dsl.NAT.name());
          }
          return Dsl.NAT;
        }
        case AppliedFunction<?> applied -> {
          used(applied.function(), where);
          arguments(applied.function().name(), applied.function().arguments(),
              applied.arguments(), bound);
          return applied.function().result();
        }
      }
    }

    /** Checks that a letter keeps one sort in this scope, and returns it. */
    private String letter(Var<?> variable) {
      if (variable == null || variable.letter() == null || variable.sort() == null
          || variable.sort().name() == null) {
        throw nullPart();
      }
      if (variable.sort().name().equals(Dsl.NAT.name())) {
        if (!variable.sort().equals(Dsl.NAT)) {
          throw new ModelException(where + " uses a sort named " + Dsl.NAT.name()
              + ", which is the built-in sort");
        }
        sorts.add(Dsl.NAT.name());
      }
      Sort<?> known = letters.putIfAbsent(variable.letter(), variable.sort());
      if (known != null && !known.equals(variable.sort())) {
        throw new ModelException("variable " + variable.letter() + " has two sorts in " + where
            + ": " + known.name() + " and " + variable.sort().name());
      }
      return variable.letter();
    }

    private ModelException nullPart() {
      return new ModelException(where + " has a null part");
    }
  }
}
