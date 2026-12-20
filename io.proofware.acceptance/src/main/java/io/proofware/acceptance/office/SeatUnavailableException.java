package io.proofware.acceptance.office;

/** A seat cannot be booked: it is blocked, it is taken, or the show is cancelled. */
public final class SeatUnavailableException extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Creates the exception for one seat. */
  public SeatUnavailableException(String seat) {
    super("seat " + seat + " is not available");
  }
}
