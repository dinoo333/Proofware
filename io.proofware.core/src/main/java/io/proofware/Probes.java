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
   * <p>No return probe runs when the method ends by throwing; {@link #onThrow} covers that. An
   * argument is read when the method returns, so a parameter the method assigned shows its last
   * value.
   */
  Probes onReturn(String className, String methodName, Probe probe);

  /**
   * Runs {@code probe} when a method of that name ends by throwing: an exception leaves the method
   * and reaches its caller. The probe reads it through {@link io.proofware.Call#thrown()}.
   *
   * <p>The same exception object, with its stack trace and suppressed exceptions, reaches the
   * caller. An exception that the method catches is not a throw; one that it replaces is
   * reported as the replacement. An argument is read when the method ends, as for
   * {@link #onReturn}. A throw before or inside the {@code super} or {@code this} call of a
   * constructor is not reported, and the receiver of a constructor that throws is null.
   */
  Probes onThrow(String className, String methodName, Probe probe);
}
