package io.proofware.model;

/**
 * The successor of a number: the next natural number. It is never 0, two different numbers never
 * have the same successor, and it has the same meaning in every world. It is neither recorded nor a
 * function of a world.
 *
 * @param of the number it follows
 */
public record Successor(Term<Nat> of) implements Term<Nat> {

  @Override
  public Sort<?> sort() {
    return Dsl.NAT;
  }
}
