package io.proofware.acceptance.office;

import java.util.Set;

/**
 * A main that books a blocked seat and a taken seat of {@link BoxOffice}, catches each refusal and
 * prints all that identifies the failure: its class, its message, its cause, its suppressed
 * failures and every frame of its stack trace. Run with and without the agent, the output is the
 * same. Its name ends with {@code Test} so that the recorder names it as the opener of the world;
 * it holds no test method.
 */
public final class ThrownFailureNightTest {
  private ThrownFailureNightTest() {}

  /** Books the blocked seat A1, then B2 twice, and describes the three failures. */
  public static void main(String[] args) {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    office.book("B2", "ann");
    describe(attempt(office, "A1", "bob"));
    describe(attempt(office, "B2", "cy"));
    describe(attempt(office, "B2", "dee"));
  }

  private static SeatUnavailableException attempt(BoxOffice office, String seat, String guest) {
    try {
      office.book(seat, guest);
    } catch (SeatUnavailableException refused) {
      return refused;
    }
    throw new IllegalStateException("seat " + seat + " was booked");
  }

  private static void describe(Throwable failure) {
    System.out.println("failure " + failure.getClass().getName());
    System.out.println("message " + failure.getMessage());
    System.out.println("cause " + failure.getCause());
    System.out.println("suppressed " + failure.getSuppressed().length);
    for (StackTraceElement frame : failure.getStackTrace()) {
      System.out.println("  at " + frame);
    }
  }
}
