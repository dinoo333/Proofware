package io.proofware.model;

import java.util.List;

/**
 * A predicate with one argument.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param sort the sort of the argument
 * @param <A> the marker type of the argument's sort
 */
public record Pred1<A>(String id, String name, Sort<A> sort) implements Predicate {

  @Override
  public List<Sort<?>> sorts() {
    return Parts.of(sort);
  }

  /** Returns the atom of this predicate applied to {@code argument}. */
  public Atom of(Term<A> argument) {
    return new AppliedPredicate(this, Parts.of(argument));
  }
}
