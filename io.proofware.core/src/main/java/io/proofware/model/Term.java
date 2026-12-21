package io.proofware.model;

/**
 * A term of sort {@code S}: it stands for an individual or a state.
 *
 * @param <S> the marker type of its sort
 */
public sealed interface Term<S> permits Var, Const, AppliedFunction, Numeral,
    Successor {

  /** Returns the sort of the term. */
  Sort<?> sort();

  /** Returns the formula that says this term equals {@code other}. */
  default Formula eq(Term<S> other) {
    return new Formula.Comparison(Formula.Operator.EQ, this, other);
  }

  /** Returns the formula that says this term differs from {@code other}. */
  default Formula ne(Term<S> other) {
    return new Formula.Comparison(Formula.Operator.NE, this, other);
  }

  /** Returns the term as text, for reviewers and reports only. */
  default String text() {
    return Text.of(this);
  }
}
