package io.proofware.acceptance.office;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;

import io.proofware.model.AppliedPredicate;
import io.proofware.model.Axiom;
import io.proofware.model.Model;
import io.proofware.model.State;
import io.proofware.model.Var;
import java.util.List;

/**
 * A model of the box office whose axiom applies {@code Sold}, which takes three arguments, to two.
 * The typed {@code Pred3.of} cannot express the wrong count, so the atom is built with the public
 * {@link AppliedPredicate}.
 */
public final class WrongArityOfficeModel {
  private static final Var<State> s = STATE.var("s");
  private static final Var<WideOfficeModel.Seat> t = WideOfficeModel.SEAT.var("t");

  /** Every seat is sold: {@code Sold} is given a state and a seat, and no guest. */
  public static final Axiom EVERY_SEAT_SOLD = axiom("wide.A9").forAll(s, t)
      .holds(new AppliedPredicate(WideOfficeModel.SOLD, List.of(s, t)))
      .gloss("Every seat is sold.");

  private WrongArityOfficeModel() {}

  /** Returns the model; building it fails. */
  public static Model model() {
    return Model.of(List.of(WideOfficeModel.SEAT, WideOfficeModel.GUEST, WideOfficeModel.SOLD),
        List.of(EVERY_SEAT_SOLD));
  }
}
