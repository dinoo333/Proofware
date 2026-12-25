package io.proofware.model;

import java.util.List;

/**
 * A defined predicate with three parameters.
 *
 * @param id the identifier of the declaration
 * @param name the name of the predicate
 * @param first the first variable of its head
 * @param second the second variable of its head
 * @param third the third variable of its head
 * @param body the formula it stands for
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 * @param <C> the marker type of the third sort
 */
public record Def3<A, B, C>(String id, String name, Var<A> first, Var<B> second, Var<C> third,
    Formula body) implements Definition {

  @Override
  public List<Var<?>> parameters() {
    return Parts.of(first, second, third);
  }

  /** Returns the atom of this predicate applied to three arguments. */
  public Atom of(Term<A> x, Term<B> y, Term<C> z) {
    return new AppliedPredicate(this, Parts.of(x, y, z));
  }
}
