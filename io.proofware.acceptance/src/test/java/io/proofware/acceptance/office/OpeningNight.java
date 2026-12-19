package io.proofware.acceptance.office;

import java.util.Set;

/** The main of the box office: it books one seat and prints the ticket. */
public final class OpeningNight {
  private OpeningNight() {}

  /** Books seat B2 for ann at a box office whose seat A1 is blocked. */
  public static void main(String[] args) {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    System.out.println(office.book("B2", "ann"));
  }
}
