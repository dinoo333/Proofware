package io.proofware;

/**
 * Where a {@link Binding} declares its symbols and registers its probes.
 *
 * <p>A class is named by its binary name and a method by its simple name, so a binding refers to
 * the code under check without the code referring to the binding. A constructor is named
 * {@code <init>}. Every overload of a method name is probed.
 */
public interface Probes {

  /** Declares model symbols this binding reports. A fact of any other symbol is rejected. */
  Probes symbols(String... names);

  /**
   * Runs {@code probe} when a method of that name is entered.
   *
   * <p>At the entry of a constructor the call has no receiver yet.
   */
  Probes onEnter(String className, String methodName, Probe probe);

  /**
   * Runs {@code probe} when a method of that name returns normally.
   *
   * <p>No probe runs when the method ends by throwing. An argument is read when the method
   * returns, so a parameter the method assigned shows its last value.
   */
  Probes onReturn(String className, String methodName, Probe probe);
}
