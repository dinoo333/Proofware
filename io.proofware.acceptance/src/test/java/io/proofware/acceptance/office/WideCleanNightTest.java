package io.proofware.acceptance.office;

import java.util.Set;

/**
 * A main that books two unblocked seats at one box office. It never books a blocked seat. Its
 * name ends with {@code Test} so that the recorder names it as the opener of the world; it holds
 * no test method.
 */
public final class WideCleanNightTest {
  private WideCleanNightTest() {}

  /** Books seats B2 and B3 for ann at a box office whose seat A1 is blocked. */
  public static void main(String[] args) {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    System.out.println(office.book("B2", "ann"));
    System.out.println(office.book("B3", "ann"));
  }
}
