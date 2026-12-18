package io.proofware.model;

import java.util.List;

/**
 * A function with two arguments.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param first the sort of the first argument
 * @param second the sort of the second argument
 * @param result the sort of the value
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 * @param <R> the marker type of the value's sort
 */
public record Func2<A, B, R>(String id, String name, Sort<A> first, Sort<B> second,
    Sort<R> result) implements Function {

  @Override
  public List<Sort<?>> arguments() {
    return Parts.of(first, second);
  }

  /** Returns the term of this function applied to two arguments. */
  public Term<R> of(Term<A> x, Term<B> y) {
    return new AppliedFunction<>(this, Parts.of(x, y));
  }
}
