package io.proofware.acceptance.office;

import io.proofware.Binding;
import io.proofware.Probes;

/**
 * Binds {@code seatOf} to the receiver of the {@link Ticket} constructor and {@code Issued} to the
 * ticket that {@code BoxOffice.issue} returns. A world is one box office.
 */
public final class TicketBinding implements Binding {
  private static final String OFFICE = BoxOffice.class.getName();
  private static final String TICKET = Ticket.class.getName();

  /** Creates the binding. The agent calls this once. */
  public TicketBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols("Issued", "seatOf");
    probes.onReturn(OFFICE, "<init>", (call, facts) -> facts.world(call.self()));
    probes.onReturn(TICKET, "<init>", (call, facts) -> {
      String seat = call.arg(0);
      facts.fact("seatOf", facts.nameOf(call.self()), seat);
    });
    probes.onReturn(OFFICE, "issue", (call, facts) -> facts.fact("Issued",
        facts.nameOf(call.result())));
  }
}
