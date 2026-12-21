package io.proofware.acceptance.office;

import java.util.List;
import java.util.Set;

/**
 * A main that books a blocked seat through the known defect of {@link BoxOffice#bookTogether}. Its
 * name ends with {@code Test} so that the recorder names it as the opener of the world; it holds
 * no test method.
 */
public final class WideHuntNightTest {
  private WideHuntNightTest() {}

  /** Books the blocked seat A1 for ann, together with no other seat. */
  public static void main(String[] args) {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    System.out.println(office.bookTogether(List.of("A1"), "ann"));
  }
}
