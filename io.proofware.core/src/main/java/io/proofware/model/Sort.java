package io.proofware.model;

/**
 * A sort. Its marker type {@code S} keeps the sorts apart at compile time.
 *
 * @param id the identifier of the declaration
 * @param name the name a trace uses for the sort
 * @param <S> the marker type of the sort
 */
public record Sort<S>(String id, String name) implements Declaration {

  /** Returns a variable of this sort. */
  public Var<S> var(String letter) {
    return new Var<>(letter, this);
  }
}
