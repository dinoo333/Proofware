package io.proofware.model;

import java.util.ArrayList;
import java.util.List;

/**
 * The typed Java vocabulary for writing a model.
 *
 * <p>A model class declares its sorts and symbols as constants, writes its axioms with them, and
 * returns them from {@code public static Model model()} through {@link Model#of}. The compiler
 * checks the sorts and the number of arguments of every symbol.
 */
public final class Dsl {

  /** The built-in sort of the moments of a world. A predicate that starts with it is a fluent. */
  public static final Sort<State> STATE = new Sort<>("State", "State");

  /**
   * The built-in sort of the natural numbers 0, 1, 2, ... It is distinct from {@link #STATE}, and a
   * place of this sort never makes a predicate a fluent.
   */
  public static final Sort<Nat> NAT = new Sort<>("Nat", "Nat");

  private Dsl() {}

  /** Declares a sort. */
  public static <S> Sort<S> sort(String id, String name) {
    return new Sort<>(id, name);
  }

  /** Declares a predicate without arguments. */
  public static Pred0 pred(String id, String name) {
    return new Pred0(id, name);
  }

  /** Declares a predicate with one argument. */
  public static <A> Pred1<A> pred(String id, String name, Sort<A> sort) {
    return new Pred1<>(id, name, sort);
  }

  /** Declares a predicate with two arguments. */
  public static <A, B> Pred2<A, B> pred(String id, String name, Sort<A> first, Sort<B> second) {
    return new Pred2<>(id, name, first, second);
  }

  /** Declares a predicate with three arguments. */
  public static <A, B, C> Pred3<A, B, C> pred(String id, String name, Sort<A> first,
      Sort<B> second, Sort<C> third) {
    return new Pred3<>(id, name, first, second, third);
  }

  /** Declares a predicate with four arguments. */
  public static <A, B, C, D> Pred4<A, B, C, D> pred(String id, String name, Sort<A> first,
      Sort<B> second, Sort<C> third, Sort<D> fourth) {
    return new Pred4<>(id, name, first, second, third, fourth);
  }

  /** Declares a constant. */
  public static <S> Const<S> constant(String id, String name, Sort<S> sort) {
    return new Const<>(id, name, sort);
  }

  /** Declares a function with one argument. */
  public static <A, R> Func1<A, R> func(String id, String name, Sort<A> argument,
      Sort<R> result) {
    return new Func1<>(id, name, argument, result);
  }

  /** Declares a function with two arguments. */
  public static <A, B, R> Func2<A, B, R> func(String id, String name, Sort<A> first,
      Sort<B> second, Sort<R> result) {
    return new Func2<>(id, name, first, second, result);
  }

  /** Declares a function with three arguments. */
  public static <A, B, C, R> Func3<A, B, C, R> func(String id, String name, Sort<A> first,
      Sort<B> second, Sort<C> third, Sort<R> result) {
    return new Func3<>(id, name, first, second, third, result);
  }

  /** Defines a predicate without parameters as equivalent to {@code body}. */
  public static Def0 def(String id, String name, Formula body) {
    return new Def0(id, name, body);
  }

  /** Defines a predicate with one parameter as equivalent to {@code body}. */
  public static <A> Def1<A> def(String id, String name, Var<A> parameter, Formula body) {
    return new Def1<>(id, name, parameter, body);
  }

  /** Defines a predicate with two parameters as equivalent to {@code body}. */
  public static <A, B> Def2<A, B> def(String id, String name, Var<A> first, Var<B> second,
      Formula body) {
    return new Def2<>(id, name, first, second, body);
  }

  /** Defines a predicate with three parameters as equivalent to {@code body}. */
  public static <A, B, C> Def3<A, B, C> def(String id, String name, Var<A> first, Var<B> second,
      Var<C> third, Formula body) {
    return new Def3<>(id, name, first, second, third, body);
  }

  /** Returns the conjunction of {@code parts}; a conjunct that is a conjunction is flattened. */
  public static Formula and(Formula... parts) {
    List<Formula> flat = new ArrayList<>();
    for (Formula part : parts) {
      if (part instanceof Formula.And and) {
        flat.addAll(and.parts());
      } else {
        flat.add(part);
      }
    }
    return new Formula.And(flat);
  }

  /** Returns the disjunction of {@code parts}; a disjunct that is a disjunction is flattened. */
  public static Formula or(Formula... parts) {
    List<Formula> flat = new ArrayList<>();
    for (Formula part : parts) {
      if (part instanceof Formula.Or or) {
        flat.addAll(or.parts());
      } else {
        flat.add(part);
      }
    }
    return new Formula.Or(flat);
  }

  /** Returns the negation of {@code body}. */
  public static Formula not(Formula body) {
    return new Formula.Not(body);
  }

  /** Returns {@code ∃variable. body}. */
  public static Formula exists(Var<?> variable, Formula body) {
    return new Formula.Quantified(false, Parts.of(variable), body);
  }

  /** Returns {@code ∀variable. body}. */
  public static Formula forAll(Var<?> variable, Formula body) {
    return new Formula.Quantified(true, Parts.of(variable), body);
  }

  /**
   * Returns the formula that says {@code earlier} comes before {@code later}: two states, or two
   * numbers. A model has no other order: it writes {@code lt} or {@code eq}.
   */
  public static <S extends Ordered> Formula lt(Term<S> earlier, Term<S> later) {
    return new Formula.Comparison(Formula.Operator.LT, earlier, later);
  }

  /** Returns the numeral of the natural number {@code value}. */
  public static Term<Nat> num(long value) {
    return new Numeral(value);
  }

  /** Returns the successor of {@code number}. */
  public static Term<Nat> succ(Term<Nat> number) {
    return new Successor(number);
  }

  /** Starts an axiom with its axiom identifier. */
  public static AxiomBuilder axiom(String id) {
    return new AxiomBuilder(id);
  }

  /** Builds an axiom: identifier, leading universal variables, formula, gloss. */
  public static final class AxiomBuilder {
    private final String id;
    private final List<Var<?>> forAll = new ArrayList<>();
    private Formula formula;

    private AxiomBuilder(String id) {
      this.id = id;
    }

    /** Adds variables to the leading universal quantifier. */
    public AxiomBuilder forAll(Var<?>... variables) {
      forAll.addAll(Parts.of(variables));
      return this;
    }

    /** Sets the formula. */
    public AxiomBuilder holds(Formula body) {
      this.formula = body;
      return this;
    }

    /** Ends the axiom with what it says in words. */
    public Axiom gloss(String text) {
      return new Axiom(id, forAll, formula, text);
    }
  }
}
