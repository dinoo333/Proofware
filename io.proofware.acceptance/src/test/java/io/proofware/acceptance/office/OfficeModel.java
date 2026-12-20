package io.proofware.acceptance.office;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.func;
import static io.proofware.model.Dsl.lt;
import static io.proofware.model.Dsl.not;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;

import io.proofware.model.Axiom;
import io.proofware.model.Func1;
import io.proofware.model.Model;
import io.proofware.model.Pred1;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import java.util.List;

/**
 * The model of the sample system {@link BoxOffice}. It is a fixture of the acceptance test: each
 * axiom is there to show one verdict. A state is a moment of one box office.
 *
 * <p>The model describes a waiting list ({@code Request}, {@code requestedSeat},
 * {@code office.A6}) that {@link BoxOffice} does not have yet. A model can state rules of a feature
 * before the code implements it; until then no world gives a request a value, and
 * {@code office.A6} is NOT EXERCISED.
 */
public final class OfficeModel {

  /** The marker type of the sort of seats. */
  public interface Seat {}

  /** The marker type of the sort of guests. */
  public interface Guest {}

  /** The marker type of the sort of tickets. */
  public interface Ticket {}

  /** The marker type of the sort of waiting-list requests. */
  public interface Request {}

  // ---- Signature ----

  public static final Sort<Seat> SEAT = sort("office.V2", "Seat");
  public static final Sort<Guest> GUEST = sort("office.V3", "Guest");
  public static final Sort<Ticket> TICKET = sort("office.V4", "Ticket");
  public static final Sort<Request> REQUEST = sort("office.V11", "Request");

  /** The seat is never sold. */
  public static final Pred1<Seat> BLOCKED = pred("office.V5", "Blocked", SEAT);
  /** The ticket has been issued. */
  public static final Pred2<State, Ticket> ISSUED = pred("office.V6", "Issued", STATE, TICKET);
  /** The seat of a ticket. */
  public static final Func1<Ticket, Seat> SEAT_OF = func("office.V7", "seatOf", TICKET, SEAT);
  /** The guest of a ticket. */
  public static final Func1<Ticket, Guest> GUEST_OF = func("office.V8", "guestOf", TICKET, GUEST);
  /** The show has been cancelled. */
  public static final Pred1<State> CANCELLED = pred("office.V9", "Cancelled", STATE);
  /** The ticket has been refunded. */
  public static final Pred2<State, Ticket> REFUNDED =
      pred("office.V10", "Refunded", STATE, TICKET);
  /** The seat a guest on the waiting list asks for. */
  public static final Func1<Request, Seat> REQUESTED_SEAT =
      func("office.V12", "requestedSeat", REQUEST, SEAT);

  private static final Var<State> s = STATE.var("s");
  private static final Var<State> s1 = STATE.var("s1");
  private static final Var<State> s2 = STATE.var("s2");
  private static final Var<Ticket> k = TICKET.var("k");
  private static final Var<Ticket> k1 = TICKET.var("k1");
  private static final Var<Ticket> k2 = TICKET.var("k2");
  private static final Var<Seat> t = SEAT.var("t");
  private static final Var<Request> r = REQUEST.var("r");

  // ---- Axioms ----

  public static final Axiom ONE_TICKET_PER_SEAT = axiom("office.A1").forAll(s, k1, k2)
      .holds(ISSUED.of(s, k1).and(ISSUED.of(s, k2)).and(SEAT_OF.of(k1).eq(SEAT_OF.of(k2)))
          .implies(k1.eq(k2)))
      .gloss("A seat has at most one ticket.");

  public static final Axiom NO_TICKET_FOR_BLOCKED_SEAT = axiom("office.A2").forAll(s, k, t)
      .holds(BLOCKED.of(t).and(ISSUED.of(s, k)).implies(SEAT_OF.of(k).ne(t)))
      .gloss("No ticket is issued for a blocked seat.");

  public static final Axiom NO_TICKET_AFTER_CANCELLING = axiom("office.A3").forAll(s1, s2, k)
      .holds(CANCELLED.of(s1).and(lt(s1, s2)).and(ISSUED.of(s2, k)).implies(ISSUED.of(s1, k)))
      .gloss("After the show is cancelled, no new ticket is issued.");

  public static final Axiom ONLY_ISSUED_TICKET_REFUNDED = axiom("office.A4").forAll(s, k)
      .holds(REFUNDED.of(s, k).implies(ISSUED.of(s, k)))
      .gloss("Only an issued ticket is refunded.");

  public static final Axiom NEVER_CANCELLED = axiom("office.A5").forAll(s)
      .holds(not(CANCELLED.of(s)))
      .gloss("The show is never cancelled.");

  public static final Axiom NO_REQUEST_FOR_BLOCKED_SEAT = axiom("office.A6").forAll(r)
      .holds(not(BLOCKED.of(REQUESTED_SEAT.of(r))))
      .gloss("No waiting-list request is for a blocked seat.");

  private OfficeModel() {}

  /** Returns the model of the box office. */
  public static Model model() {
    return Model.of(
        List.of(SEAT, GUEST, TICKET, REQUEST, BLOCKED, ISSUED, SEAT_OF, GUEST_OF, CANCELLED,
            REFUNDED, REQUESTED_SEAT),
        List.of(ONE_TICKET_PER_SEAT, NO_TICKET_FOR_BLOCKED_SEAT, NO_TICKET_AFTER_CANCELLING,
            ONLY_ISSUED_TICKET_REFUNDED, NEVER_CANCELLED, NO_REQUEST_FOR_BLOCKED_SEAT));
  }
}
