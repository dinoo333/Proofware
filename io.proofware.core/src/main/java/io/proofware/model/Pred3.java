package io.proofware.model;

import java.util.List;

/**
 * A predicate with three arguments.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param first the sort of the first argument
 * @param second the sort of the second argument
 * @param third the sort of the third argument
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 * @param <C> the marker type of the third sort
 */
public record Pred3<A, B, C>(String id, String name, Sort<A> first, Sort<B> second,
    Sort<C> third) implements Predicate {

  @Override
  public List<Sort<?>> sorts() {
    return Parts.of(first, second, third);
  }

  /** Returns the atom of this predicate applied to three arguments. */
  public Atom of(Term<A> x, Term<B> y, Term<C> z) {
    return new AppliedPredicate(this, Parts.of(x, y, z));
  }
}
