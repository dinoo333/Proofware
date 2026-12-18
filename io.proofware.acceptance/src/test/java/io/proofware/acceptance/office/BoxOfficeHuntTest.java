package io.proofware.acceptance.office;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Hunt fixtures. They assert nothing: the checker judges the run. */
class BoxOfficeHuntTest {

  @Test
  void blockedSeatBookedTogether() {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    try {
      office.bookTogether(List.of("A1"), "ann");
    } catch (SeatUnavailableException refusedOrNot) {
      // The checker judges the run, not this fixture.
    }
  }
}
