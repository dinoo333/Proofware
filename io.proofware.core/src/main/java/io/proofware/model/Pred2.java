package io.proofware.model;

import java.util.List;

/**
 * A predicate with two arguments.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param first the sort of the first argument
 * @param second the sort of the second argument
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 */
public record Pred2<A, B>(String id, String name, Sort<A> first, Sort<B> second)
    implements Predicate {

  @Override
  public List<Sort<?>> sorts() {
    return Parts.of(first, second);
  }

  /** Returns the atom of this predicate applied to two arguments. */
  public Atom of(Term<A> x, Term<B> y) {
    return new AppliedPredicate(this, Parts.of(x, y));
  }
}
