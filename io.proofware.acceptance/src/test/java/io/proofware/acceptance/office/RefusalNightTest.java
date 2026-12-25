package io.proofware.acceptance.office;

import java.util.Set;

/**
 * A main that books one free seat and then a blocked seat of {@link BoxOffice}, which refuses it.
 * Its name ends with {@code Test} so that the recorder names it as the opener of the world; it
 * holds no test method.
 */
public final class RefusalNightTest {
  private RefusalNightTest() {}

  /** Books B2 for ann, then the blocked seat A1 for bob, and prints the refusal. */
  public static void main(String[] args) {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    System.out.println(office.book("B2", "ann"));
    try {
      office.book("A1", "bob");
    } catch (SeatUnavailableException refused) {
      System.out.println(refused.getMessage());
    }
  }
}
