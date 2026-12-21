package io.proofware.acceptance.office;

import io.proofware.Binding;
import io.proofware.Probes;
import java.util.Set;

/**
 * A binding of {@link WideOfficeModel} with one mistake: the probe of {@code issue} reports
 * {@code Sold} with another guest than the guest of the ticket (the guest name prefixed with
 * {@code not-}). Every other probe is as in {@link WideOfficeBinding}. The verdict {@code wide.A3}
 * VIOLATED is a result about this fixture, never about {@link BoxOffice}.
 */
public final class FaultyWideOfficeBinding implements Binding {
  // The class literal loads BoxOffice before the agent instruments it.
  private static final String OFFICE = BoxOffice.class.getName();
  private static final String TICKET = Ticket.class.getName();

  /** Creates the binding. The agent calls this once. */
  public FaultyWideOfficeBinding() {}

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
      // Mistake: the guest of Sold is not the guest of the ticket.
      facts.fact("Sold", ticket.seat(), "not-" + ticket.guest());
      facts.fact("IssuedTo", ticket.seat(), ticket.guest(), name);
    });
  }
}
