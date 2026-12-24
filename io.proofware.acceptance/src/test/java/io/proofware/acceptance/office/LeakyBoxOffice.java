package io.proofware.acceptance.office;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;

/**
 * A box office with a defect on purpose: {@link #book} issues the ticket first and refuses the seat
 * afterwards, so the caller gets {@link SeatUnavailableException} and the seat has a ticket. It
 * refers to nothing of Proofware. It is the code under check of the run that makes the axiom about
 * a refused seat VIOLATED.
 */
public final class LeakyBoxOffice {
  private final Set<String> blockedSeats;
  private final Map<String, Ticket> ticketsBySeat = new LinkedHashMap<>();

  /** Opens the box office of a show whose {@code blockedSeats} are never sold. */
  public LeakyBoxOffice(Set<String> blockedSeats) {
    this.blockedSeats = Set.copyOf(blockedSeats);
  }

  /**
   * Books one seat for a guest.
   *
   * @throws SeatUnavailableException when the seat is blocked or taken, after the ticket is issued
   */
  public Ticket book(String seat, String guest) {
    boolean refused = blockedSeats.contains(seat) || ticketsBySeat.containsKey(seat);
    Ticket ticket = issue(seat, guest);
    if (refused) {
      throw new SeatUnavailableException(seat);
    }
    return ticket;
  }

  private Ticket issue(String seat, String guest) {
    Ticket ticket = new Ticket(seat, guest);
    ticketsBySeat.put(seat, ticket);
    return ticket;
  }
}
