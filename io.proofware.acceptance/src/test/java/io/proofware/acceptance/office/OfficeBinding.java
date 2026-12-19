package io.proofware.acceptance.office;

import io.proofware.Binding;
import io.proofware.Probes;
import java.util.Set;

/**
 * Binds six symbols of {@link OfficeModel} to events of {@link BoxOffice}.
 *
 * <p>A world is one box office. {@code Refunded} is left unbound on purpose. {@code requestedSeat}
 * is declared, but no probe reports it: the box office has no waiting list. The judgements of this
 * binding: a ticket is issued when {@code issue} returns it, not when it is constructed; a seat is
 * named by its label; a ticket is named by its identity.
 */
public final class OfficeBinding implements Binding {
  // The class literal loads BoxOffice before the agent instruments it.
  private static final String OFFICE = BoxOffice.class.getName();

  /** Creates the binding. The agent calls this once. */
  public OfficeBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols("Blocked", "Issued", "seatOf", "guestOf", "Cancelled", "requestedSeat");

    probes.onReturn(OFFICE, "<init>", (call, facts) -> {
      facts.world(call.self());
      Set<String> blockedSeats = call.arg(0);
      for (String seat : blockedSeats) {
        facts.fact("Blocked", seat);
      }
    });
    probes.onEnter(OFFICE, "book", (call, facts) -> facts.world(call.self()));
    probes.onEnter(OFFICE, "bookTogether", (call, facts) -> facts.world(call.self()));
    probes.onEnter(OFFICE, "cancel", (call, facts) -> facts.world(call.self()));

    probes.onReturn(OFFICE, "issue", (call, facts) -> {
      Ticket ticket = (Ticket) call.result();
      String name = facts.nameOf(ticket);
      facts.fact("Issued", name);
      facts.fact("seatOf", name, ticket.seat());
      facts.fact("guestOf", name, ticket.guest());
    });
    probes.onReturn(OFFICE, "cancel", (call, facts) -> facts.fact("Cancelled"));
  }
}
