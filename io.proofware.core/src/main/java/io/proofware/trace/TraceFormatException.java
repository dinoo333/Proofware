package io.proofware.trace;

/** A trace file holds a line that is not a trace record. */
public final class TraceFormatException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Creates the exception with the line and the reason. */
  public TraceFormatException(String message) {
    super(message);
  }
}
