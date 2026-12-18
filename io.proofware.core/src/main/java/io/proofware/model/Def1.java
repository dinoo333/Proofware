package io.proofware.model;

import java.util.List;

/**
 * A defined predicate with one parameter.
 *
 * @param id the identifier of the declaration
 * @param name the name of the predicate
 * @param parameter the variable of its head
 * @param body the formula it stands for
 * @param <A> the marker type of the parameter's sort
 */
public record Def1<A>(String id, String name, Var<A> parameter, Formula body)
    implements Definition {

  @Override
  public List<Var<?>> parameters() {
    return Parts.of(parameter);
  }

  /** Returns the atom of this predicate applied to {@code argument}. */
  public Atom of(Term<A> argument) {
    return new AppliedPredicate(this, Parts.of(argument));
  }
}
