package io.proofware.model;

import java.util.List;

/** A first-order formula, as a tree. It is the only copy of a statement of a model. */
public sealed interface Formula permits Atom, Formula.Comparison, Formula.Not, Formula.And,
    Formula.Or, Formula.Implies, Formula.Iff, Formula.Quantified {

  /** Returns the conjunction of this formula and {@code other}, flattened. */
  default Formula and(Formula other) {
    return Dsl.and(this, other);
  }

  /** Returns the disjunction of this formula and {@code other}, flattened. */
  default Formula or(Formula other) {
    return Dsl.or(this, other);
  }

  /** Returns the implication from this formula to {@code conclusion}. */
  default Formula implies(Formula conclusion) {
    return new Implies(this, conclusion);
  }

  /** Returns the equivalence of this formula and {@code other}. */
  default Formula iff(Formula other) {
    return new Iff(this, other);
  }

  /** Returns the formula as text, for reviewers and reports only. */
  default String text() {
    return Text.of(this);
  }

  /** A comparison of two terms. */
  enum Operator {
    /** The terms are equal. */
    EQ("="),
    /** The terms differ. */
    NE("≠"),
    /** The first state comes before the second. */
    LT("<");

    private final String symbol;

    Operator(String symbol) {
      this.symbol = symbol;
    }

    /** Returns the operator as text. */
    public String symbol() {
      return symbol;
    }
  }

  /**
   * Two terms compared.
   *
   * @param operator the comparison
   * @param left the first term
   * @param right the second term
   */
  record Comparison(Operator operator, Term<?> left, Term<?> right) implements Formula {}

  /**
   * A negation.
   *
   * @param body the negated formula
   */
  record Not(Formula body) implements Formula {}

  /**
   * A conjunction. A conjunct is never itself a conjunction.
   *
   * @param parts the conjuncts
   */
  record And(List<Formula> parts) implements Formula {

    /** Copies {@code parts}, keeping a null element so that a model can report it. */
    public And {
      parts = Parts.copy(parts);
    }
  }

  /**
   * A disjunction. A disjunct is never itself a disjunction.
   *
   * @param parts the disjuncts
   */
  record Or(List<Formula> parts) implements Formula {

    /** Copies {@code parts}, keeping a null element so that a model can report it. */
    public Or {
      parts = Parts.copy(parts);
    }
  }

  /**
   * An implication.
   *
   * @param premise the condition
   * @param conclusion what follows
   */
  record Implies(Formula premise, Formula conclusion) implements Formula {}

  /**
   * An equivalence.
   *
   * @param left the first side
   * @param right the second side
   */
  record Iff(Formula left, Formula right) implements Formula {}

  /**
   * A quantified formula.
   *
   * @param universal true for {@code ∀}, false for {@code ∃}
   * @param variables the variables it binds
   * @param body the formula they range over
   */
  record Quantified(boolean universal, List<Var<?>> variables, Formula body) implements Formula {

    /** Copies {@code variables}, keeping a null element so that a model can report it. */
    public Quantified {
      variables = Parts.copy(variables);
    }
  }
}
