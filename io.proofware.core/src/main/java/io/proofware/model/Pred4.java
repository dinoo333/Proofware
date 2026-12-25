package io.proofware.model;

import java.util.List;

/**
 * A predicate with four arguments.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param first the sort of the first argument
 * @param second the sort of the second argument
 * @param third the sort of the third argument
 * @param fourth the sort of the fourth argument
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 * @param <C> the marker type of the third sort
 * @param <D> the marker type of the fourth sort
 */
public record Pred4<A, B, C, D>(String id, String name, Sort<A> first, Sort<B> second,
    Sort<C> third, Sort<D> fourth) implements Predicate {

  @Override
  public List<Sort<?>> sorts() {
    return Parts.of(first, second, third, fourth);
  }

  /** Returns the atom of this predicate applied to four arguments. */
  public Atom of(Term<A> w, Term<B> x, Term<C> y, Term<D> z) {
    return new AppliedPredicate(this, Parts.of(w, x, y, z));
  }
}
