package io.proofware;

/**
 * One observed moment of a method: its entry or its normal return.
 *
 * @param self the receiver; null for a static method and at the entry of a constructor
 * @param args the arguments, primitives boxed
 * @param result the returned value, a primitive boxed; null at an entry and for a void method
 */
public record Call(Object self, Object[] args, Object result) {

  /** Returns argument {@code index}, cast to the type the binding expects. */
  @SuppressWarnings("unchecked")
  public <T> T arg(int index) {
    return (T) args[index];
  }
}
