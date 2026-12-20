package io.proofware;

/**
 * Reports the facts of one call.
 *
 * <p>A probe that throws does not disturb the code under check. The failure is recorded as a
 * recorder fault.
 */
@FunctionalInterface
public interface Probe {

  /** Reports to {@code facts} what {@code call} makes true. */
  void on(Call call, Facts facts) throws Exception;
}
