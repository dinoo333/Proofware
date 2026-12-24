package io.proofware.acceptance.office;

import io.proofware.Binding;
import io.proofware.Probes;
import java.util.Set;

/**
 * Binds the symbols of {@link OfficeModel} that the axiom about a refused attempt reads to events
 * of {@link LeakyBoxOffice}. Judgements: a world is one box office; an attempt is one call of
 * {@code book}, named when it is entered ({@link Attempts}); {@code Refused(attempt)} is true when
 * that call ends by throwing and never when it returns; {@code IssuedFor(ticket, attempt)} is true
 * when {@code issue} returns the ticket during an open attempt of the thread; an end with no entry
 * is a non-event; a ticket is named by its identity.
 */
public final class LeakyOfficeBinding implements Binding {
  // The class literal loads LeakyBoxOffice before the agent instruments it.
  private static final String OFFICE = LeakyBoxOffice.class.getName();

  private final Attempts attempts = new Attempts();

  /** Creates the binding. The agent calls this once. */
  public LeakyOfficeBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols("Blocked", "Issued", "seatOf", "guestOf", "IssuedFor", "Refused");

    probes.onReturn(OFFICE, "<init>", (call, facts) -> {
      facts.world(call.self());
      Set<String> blockedSeats = call.arg(0);
      for (String seat : blockedSeats) {
        facts.fact("Blocked", seat);
      }
    });
    probes.onEnter(OFFICE, "book", (call, facts) -> {
      facts.world(call.self());
      attempts.enter();
    });
    probes.onReturn(OFFICE, "book", (call, facts) -> attempts.end());
    probes.onThrow(OFFICE, "book", (call, facts) -> attempts.refused(facts));
    probes.onReturn(OFFICE, "issue", (call, facts) -> {
      Ticket ticket = (Ticket) call.result();
      String name = facts.nameOf(ticket);
      facts.fact("Issued", name);
      facts.fact("seatOf", name, ticket.seat());
      facts.fact("guestOf", name, ticket.guest());
      attempts.issued(facts, name);
    });
  }
}
