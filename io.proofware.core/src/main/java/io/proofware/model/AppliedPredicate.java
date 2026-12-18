package io.proofware.model;

import java.util.List;

/**
 * A predicate with arguments applied to them.
 *
 * @param predicate the predicate
 * @param arguments the arguments, in order
 */
public record AppliedPredicate(Predicate predicate, List<Term<?>> arguments) implements Atom {

  /** Copies {@code arguments}, keeping a null element so that a model can report it. */
  public AppliedPredicate {
    arguments = Parts.copy(arguments);
  }
}
