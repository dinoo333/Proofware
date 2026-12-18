package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The tests a project would already have. They run with the agent attached and must pass. */
class BoxOfficeTest {

  @Test
  void bookingFreeSeatIssuesTicket() {
    BoxOffice office = new BoxOffice(Set.of("A1"));

    Ticket ticket = office.book("B2", "ann");

    assertThat(ticket).isEqualTo(new Ticket("B2", "ann"));
  }

  @Test
  void bookingTakenSeatIsRefused() {
    BoxOffice office = new BoxOffice(Set.of());
    office.book("B2", "ann");

    assertThatThrownBy(() -> office.book("B2", "bob"))
        .isInstanceOf(SeatUnavailableException.class)
        .hasMessage("seat B2 is not available");
  }

  @Test
  void bookingBlockedSeatIsRefused() {
    BoxOffice office = new BoxOffice(Set.of("A1"));

    assertThatThrownBy(() -> office.book("A1", "ann"))
        .isInstanceOf(SeatUnavailableException.class);
  }

  @Test
  void bookingTogetherIssuesOneTicketPerSeat() {
    BoxOffice office = new BoxOffice(Set.of("A1"));

    List<Ticket> tickets = office.bookTogether(List.of("B1", "B2"), "ann");

    assertThat(tickets).containsExactly(new Ticket("B1", "ann"), new Ticket("B2", "ann"));
  }

  @Test
  void bookingTogetherWithTakenSeatIssuesNothing() {
    BoxOffice office = new BoxOffice(Set.of());
    office.book("B2", "bob");

    assertThatThrownBy(() -> office.bookTogether(List.of("B1", "B2"), "ann"))
        .isInstanceOf(SeatUnavailableException.class);
    assertThat(office.book("B1", "cy")).isEqualTo(new Ticket("B1", "cy"));
  }
}
