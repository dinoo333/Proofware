package io.proofware.acceptance.office;

import io.proofware.Binding;
import io.proofware.Probes;
import java.util.Set;

/**
 * Binds the symbols of {@link WideOfficeModel} to events of {@link BoxOffice}. {@code SoldTicket}
 * is a definition and is not bound.
 *
 * <p>A world is one box office. A seat is named by its label, a guest by its name and a ticket by
 * its identity. {@code seatOf} and {@code guestOf} hold when the {@link Ticket} constructor
 * returns. {@code Issued}, {@code Sold} and {@code IssuedTo} hold when {@code BoxOffice.issue}
 * returns the ticket, not when the seat is asked for: a ticket is issued when {@code issue} returns
 * it. {@code Blocked} holds for each seat the box office is opened with.
 */
public final class WideOfficeBinding implements Binding {
  // The class literal loads BoxOffice before the agent instruments it.
  private static final String OFFICE = BoxOffice.class.getName();
  private static final String TICKET = Ticket.class.getName();

  /** Creates the binding. The agent calls this once. */
  public WideOfficeBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols("Blocked", "Issued", "seatOf", "guestOf", "Sold", "IssuedTo");

    probes.onReturn(OFFICE, "<init>", (call, facts) -> {
      facts.world(call.self());
      Set<String> blockedSeats = call.arg(0);
      for (String seat : blockedSeats) {
        facts.fact("Blocked", seat);
      }
    });
    probes.onEnter(OFFICE, "book", (call, facts) -> facts.world(call.self()));
    probes.onEnter(OFFICE, "bookTogether", (call, facts) -> facts.world(call.self()));

    probes.onReturn(TICKET, "<init>", (call, facts) -> {
      String ticket = facts.nameOf(call.self());
      String seat = call.arg(0);
      String guest = call.arg(1);
      facts.fact("seatOf", ticket, seat);
      facts.fact("guestOf", ticket, guest);
    });
    probes.onReturn(OFFICE, "issue", (call, facts) -> {
      Ticket ticket = (Ticket) call.result();
      String name = facts.nameOf(ticket);
      facts.fact("Issued", name);
      facts.fact("Sold", ticket.seat(), ticket.guest());
      facts.fact("IssuedTo", ticket.seat(), ticket.guest(), name);
    });
  }
}
