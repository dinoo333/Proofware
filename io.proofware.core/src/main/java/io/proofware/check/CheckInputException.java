package io.proofware.check;

/** The input of a check cannot be used, so no verdict can be given. The message is the cause. */
public final class CheckInputException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Creates the exception with the reason. */
  public CheckInputException(String message) {
    super(message);
  }
}
