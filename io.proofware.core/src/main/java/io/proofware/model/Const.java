package io.proofware.model;

import java.util.List;

/**
 * A constant: a function without arguments, and a term.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 * @param sort the sort of its value
 * @param <S> the marker type of the sort
 */
public record Const<S>(String id, String name, Sort<S> sort) implements Function, Term<S> {

  @Override
  public List<Sort<?>> arguments() {
    return List.of();
  }

  @Override
  public Sort<?> result() {
    return sort;
  }
}
