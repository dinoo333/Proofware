package io.proofware;

/**
 * One observed moment of a method: its entry, its normal return or its throw.
 *
 * @param self the receiver; null for a static method, at the entry of a constructor and at the
 *     throw of a constructor
 * @param args the arguments, primitives boxed
 * @param result the returned value, a primitive boxed; null at an entry, at a throw and for a void
 *     method. It is never the thrown exception
 * @param thrown the exception that leaves the method; null at an entry and at a normal return
 */
public record Call(Object self, Object[] args, Object result, Throwable thrown) {

  /** A call that carries no thrown exception: an entry or a normal return. */
  public Call(Object self, Object[] args, Object result) {
    this(self, args, result, null);
  }

  /** Returns argument {@code index}, cast to the type the binding expects. */
  @SuppressWarnings("unchecked")
  public <T> T arg(int index) {
    return (T) args[index];
  }
}
