package io.proofware.model;

import java.util.List;

/**
 * A function with three arguments.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param first the sort of the first argument
 * @param second the sort of the second argument
 * @param third the sort of the third argument
 * @param result the sort of the value
 * @param <A> the marker type of the first sort
 * @param <B> the marker type of the second sort
 * @param <C> the marker type of the third sort
 * @param <R> the marker type of the value's sort
 */
public record Func3<A, B, C, R>(String id, String name, Sort<A> first, Sort<B> second,
    Sort<C> third, Sort<R> result) implements Function {

  @Override
  public List<Sort<?>> arguments() {
    return Parts.of(first, second, third);
  }

  /** Returns the term of this function applied to three arguments. */
  public Term<R> of(Term<A> x, Term<B> y, Term<C> z) {
    return new AppliedFunction<>(this, Parts.of(x, y, z));
  }
}
