package io.proofware.model;

import java.util.List;

/**
 * A function applied to arguments.
 *
 * @param function the function
 * @param arguments the arguments, in order
 * @param <S> the marker type of the value's sort
 */
public record AppliedFunction<S>(Function function, List<Term<?>> arguments) implements Term<S> {

  /** Copies {@code arguments}, keeping a null element so that a model can report it. */
  public AppliedFunction {
    arguments = Parts.copy(arguments);
  }

  @Override
  public Sort<?> sort() {
    return function == null ? null : function.result();
  }
}
