package io.proofware.model;

/**
 * A numeral: a term for one natural number, with the same meaning in every world. It is neither
 * recorded nor a constant of a world.
 *
 * @param value the natural number, 0 or more
 */
public record Numeral(long value) implements Term<Nat> {

  /** Rejects a negative value. */
  public Numeral {
    if (value < 0) {
      throw new IllegalArgumentException("a numeral is a natural number, not " + value);
    }
  }

  @Override
  public Sort<?> sort() {
    return Dsl.NAT;
  }
}
