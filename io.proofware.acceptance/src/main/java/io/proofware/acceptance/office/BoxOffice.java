package io.proofware.acceptance.office;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The box office of one show. It is the sample system of the acceptance test.
 *
 * <p>This class refers to nothing of Proofware. It holds one defect on purpose, in
 * {@link #bookTogether}.
 */
public final class BoxOffice {
  private final Set<String> blockedSeats;
  private final Map<String, Ticket> ticketsBySeat = new LinkedHashMap<>();
  private boolean cancelled;

  /** Opens the box office of a show whose {@code blockedSeats} are never sold. */
  public BoxOffice(Set<String> blockedSeats) {
    this.blockedSeats = Set.copyOf(blockedSeats);
  }

  /**
   * Books one seat for a guest.
   *
   * @throws SeatUnavailableException when the seat is blocked or taken, or the show is cancelled
   */
  public Ticket book(String seat, String guest) {
    if (cancelled || blockedSeats.contains(seat) || ticketsBySeat.containsKey(seat)) {
      throw new SeatUnavailableException(seat);
    }
    return issue(seat, guest);
  }

  /**
   * Books several seats for one guest, all or none.
   *
   * <p>Known defect, kept on purpose: a blocked seat is not refused here. No test asserts it. The
   * acceptance test expects the model to find it.
   *
   * @throws SeatUnavailableException when a seat is taken, or the show is cancelled
   */
  public List<Ticket> bookTogether(List<String> seats, String guest) {
    for (String seat : seats) {
      if (cancelled || ticketsBySeat.containsKey(seat)) {
        throw new SeatUnavailableException(seat);
      }
    }
    List<Ticket> tickets = new ArrayList<>();
    for (String seat : seats) {
      tickets.add(issue(seat, guest));
    }
    return tickets;
  }

  /** Cancels the show. No ticket is issued afterwards. */
  public void cancel() {
    cancelled = true;
  }

  private Ticket issue(String seat, String guest) {
    Ticket ticket = new Ticket(seat, guest);
    ticketsBySeat.put(seat, ticket);
    return ticket;
  }
}
