package io.proofware.model;

/** A model cannot be built, because the checker could not evaluate it. The message is the cause. */
public final class ModelException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Creates the exception with the cause in words. */
  public ModelException(String message) {
    super(message);
  }
}
