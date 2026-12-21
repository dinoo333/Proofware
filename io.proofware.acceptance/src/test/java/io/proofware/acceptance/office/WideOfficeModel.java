package io.proofware.acceptance.office;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.def;
import static io.proofware.model.Dsl.exists;
import static io.proofware.model.Dsl.func;
import static io.proofware.model.Dsl.not;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;

import io.proofware.model.Axiom;
import io.proofware.model.Def3;
import io.proofware.model.Func1;
import io.proofware.model.Model;
import io.proofware.model.Pred1;
import io.proofware.model.Pred2;
import io.proofware.model.Pred3;
import io.proofware.model.Pred4;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import java.util.List;

/**
 * A wider model of the sample system {@link BoxOffice}. It is a fixture of the acceptance test: it
 * uses a predicate with three arguments, a predicate with four arguments and a definition with
 * three parameters. It has its own sorts and identifiers, apart from {@link OfficeModel}. A state
 * is a moment of one box office.
 *
 * <p>The definition {@code SoldTicket} is never bound. It stands for its body, and the axiom
 * {@code wide.A1} reads it.
 */
public final class WideOfficeModel {

  /** The marker type of the sort of seats. */
  public interface Seat {}

  /** The marker type of the sort of guests. */
  public interface Guest {}

  /** The marker type of the sort of tickets. */
  public interface Ticket {}

  // ---- Signature ----

  public static final Sort<Seat> SEAT = sort("wide.V1", "Seat");
  public static final Sort<Guest> GUEST = sort("wide.V2", "Guest");
  public static final Sort<Ticket> TICKET = sort("wide.V3", "Ticket");

  /** The seat is never sold. */
  public static final Pred1<Seat> BLOCKED = pred("wide.V4", "Blocked", SEAT);
  /** The ticket has been issued. */
  public static final Pred2<State, Ticket> ISSUED = pred("wide.V5", "Issued", STATE, TICKET);
  /** The seat of a ticket. */
  public static final Func1<Ticket, Seat> SEAT_OF = func("wide.V6", "seatOf", TICKET, SEAT);
  /** The guest of a ticket. */
  public static final Func1<Ticket, Guest> GUEST_OF = func("wide.V7", "guestOf", TICKET, GUEST);
  /** The seat has been sold to the guest. */
  public static final Pred3<State, Seat, Guest> SOLD =
      pred("wide.V8", "Sold", STATE, SEAT, GUEST);
  /** The ticket has been issued for the seat to the guest. */
  public static final Pred4<State, Seat, Guest, Ticket> ISSUED_TO =
      pred("wide.V9", "IssuedTo", STATE, SEAT, GUEST, TICKET);

  private static final Var<State> s = STATE.var("s");
  private static final Var<Ticket> k = TICKET.var("k");
  private static final Var<Ticket> k1 = TICKET.var("k1");
  private static final Var<Ticket> k2 = TICKET.var("k2");
  private static final Var<Seat> t = SEAT.var("t");
  private static final Var<Guest> g = GUEST.var("g");
  private static final Var<Guest> g1 = GUEST.var("g1");
  private static final Var<Guest> g2 = GUEST.var("g2");

  private static final Var<State> ds = STATE.var("ds");
  private static final Var<Seat> dt = SEAT.var("dt");
  private static final Var<Guest> dg = GUEST.var("dg");
  private static final Var<Ticket> dk = TICKET.var("dk");

  /** A ticket of the seat, to the guest, has been issued. */
  public static final Def3<State, Seat, Guest> SOLD_TICKET = def("wide.D1", "SoldTicket", ds, dt,
      dg, exists(dk, ISSUED.of(ds, dk).and(SEAT_OF.of(dk).eq(dt)).and(GUEST_OF.of(dk).eq(dg))));

  // ---- Axioms ----

  /**
   * Origin: "No ticket is issued for a blocked seat." It states the sentence over the definition
   * {@code SoldTicket}. It holds a ticket issued for a seat to a guest; it says nothing of a
   * ticket whose guest is unnamed.
   */
  public static final Axiom NO_TICKET_FOR_BLOCKED_SEAT_BY_DEFINITION =
      axiom("wide.A1").forAll(s, t, g)
          .holds(BLOCKED.of(t).implies(not(SOLD_TICKET.of(s, t, g))))
          .gloss("No ticket is issued for a blocked seat.");

  /**
   * Origin: "No ticket is issued for a blocked seat." It states the sentence over {@code Sold}: a
   * seat is sold when a ticket is issued for it.
   */
  public static final Axiom NO_SEAT_SOLD_WHEN_BLOCKED = axiom("wide.A2").forAll(s, t, g)
      .holds(BLOCKED.of(t).implies(not(SOLD.of(s, t, g))))
      .gloss("No ticket is issued for a blocked seat.");

  /**
   * Origin: "A sold seat is sold to the guest on its ticket." It uses the third place of
   * {@code Sold}: the guest the seat is sold to is the guest of the ticket of that seat.
   */
  public static final Axiom SOLD_TO_GUEST_ON_TICKET = axiom("wide.A3").forAll(s, t, g, k)
      .holds(SOLD.of(s, t, g).and(ISSUED.of(s, k)).and(SEAT_OF.of(k).eq(t))
          .implies(GUEST_OF.of(k).eq(g)))
      .gloss("A sold seat is sold to the guest on its ticket.");

  /**
   * Origin: "A seat has at most one ticket." It reads the fourth place of {@code IssuedTo}: two
   * tickets issued for one seat, in one state, are one ticket.
   */
  public static final Axiom ONE_TICKET_ISSUED_TO_A_SEAT = axiom("wide.A4")
      .forAll(s, t, g1, g2, k1, k2)
      .holds(ISSUED_TO.of(s, t, g1, k1).and(ISSUED_TO.of(s, t, g2, k2)).implies(k1.eq(k2)))
      .gloss("A seat has at most one ticket.");

  private WideOfficeModel() {}

  /** Returns the wide model of the box office. */
  public static Model model() {
    return Model.of(
        List.of(SEAT, GUEST, TICKET, BLOCKED, ISSUED, SEAT_OF, GUEST_OF, SOLD, ISSUED_TO,
            SOLD_TICKET),
        List.of(NO_TICKET_FOR_BLOCKED_SEAT_BY_DEFINITION, NO_SEAT_SOLD_WHEN_BLOCKED,
            SOLD_TO_GUEST_ON_TICKET, ONE_TICKET_ISSUED_TO_A_SEAT));
  }
}
