package io.proofware.acceptance.office;

import java.util.Set;

/**
 * The same night as {@link RefusalNightTest}, at {@link LeakyBoxOffice}: the blocked seat is
 * refused, and it has a ticket. Its name ends with {@code Test} so that the recorder names it as
 * the opener of the world; it holds no test method.
 */
public final class LeakyRefusalNightTest {
  private LeakyRefusalNightTest() {}

  /** Books B2 for ann, then the blocked seat A1 for bob, and prints the refusal. */
  public static void main(String[] args) {
    LeakyBoxOffice office = new LeakyBoxOffice(Set.of("A1"));
    System.out.println(office.book("B2", "ann"));
    try {
      office.book("A1", "bob");
    } catch (SeatUnavailableException refused) {
      System.out.println(refused.getMessage());
    }
  }
}
