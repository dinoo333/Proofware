package io.proofware.acceptance.office;

import io.proofware.Binding;
import io.proofware.Probes;
import java.util.Set;

/**
 * A binding of {@link OfficeModel} with two mistakes a developer can make: the probe of
 * {@code issue} reads its ticket from the wrong place, and the probe of {@code book} reports
 * {@code Booked}, a symbol it did not declare. Both probes fail when they run.
 *
 * <p>{@code requestedSeat} is declared without a probe, as in {@link OfficeBinding}. This is not a
 * mistake: the declaration binds {@code office.A6}, which is then NOT EXERCISED, because
 * {@link BoxOffice} has no waiting list.
 */
public final class FaultyOfficeBinding implements Binding {
  // The class literal loads BoxOffice before the agent instruments it.
  private static final String OFFICE = BoxOffice.class.getName();

  /** Creates the binding. The agent calls this once. */
  public FaultyOfficeBinding() {}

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

    // Mistake: argument 0 of issue is the seat, not the ticket.
    probes.onReturn(OFFICE, "issue", (call, facts) -> {
      Ticket ticket = call.arg(0);
      facts.fact("Issued", facts.nameOf(ticket));
    });
    // Mistake: Booked is not declared above.
    probes.onReturn(OFFICE, "book", (call, facts) -> {
      String seat = call.arg(0);
      facts.fact("Booked", seat);
    });
  }
}
