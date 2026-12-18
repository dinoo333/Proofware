package io.proofware.model;

import java.util.List;

/**
 * A defined predicate with two parameters.
 *
 * @param id the identifier of the declaration
 * @param name the name of the predicate
 * @param first the first variable of its head
 * @param second the second variable of its head
 * @param body the formula it stands for
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 */
public record Def2<A, B>(String id, String name, Var<A> first, Var<B> second, Formula body)
    implements Definition {

  @Override
  public List<Var<?>> parameters() {
    return Parts.of(first, second);
  }

  /** Returns the atom of this predicate applied to two arguments. */
  public Atom of(Term<A> x, Term<B> y) {
    return new AppliedPredicate(this, Parts.of(x, y));
  }
}
