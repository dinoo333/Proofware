package io.proofware.model;

import java.util.List;

/**
 * A function with one argument.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param argument the sort of the argument
 * @param result the sort of the value
 * @param <A> the marker type of the argument's sort
 * @param <R> the marker type of the value's sort
 */
public record Func1<A, R>(String id, String name, Sort<A> argument, Sort<R> result)
    implements Function {

  @Override
  public List<Sort<?>> arguments() {
    return Parts.of(argument);
  }

  /** Returns the term of this function applied to {@code x}. */
  public Term<R> of(Term<A> x) {
    return new AppliedFunction<>(this, Parts.of(x));
  }
}
