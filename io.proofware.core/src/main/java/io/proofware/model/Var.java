package io.proofware.model;

/**
 * A variable. It carries its sort, so its sort is always known.
 *
 * @param letter the name of the variable in a formula
 * @param sort the sort it ranges over
 * @param <S> the marker type of the sort
 */
public record Var<S>(String letter, Sort<S> sort) implements Term<S> {}
