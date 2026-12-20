package io.proofware.acceptance.office;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;

import io.proofware.model.Axiom;
import io.proofware.model.Model;
import io.proofware.model.State;
import io.proofware.model.Var;
import java.util.List;

/** A model of the box office with two axioms that share the identifier {@code office.A4}. */
public final class DuplicateAxiomOfficeModel {
  private static final Var<State> s = STATE.var("s");
  private static final Var<OfficeModel.Ticket> k = OfficeModel.TICKET.var("k");

  /** Only an issued ticket is refunded. */
  public static final Axiom REFUND = axiom("office.A4").forAll(s, k)
      .holds(OfficeModel.REFUNDED.of(s, k).implies(OfficeModel.ISSUED.of(s, k)))
      .gloss("Only an issued ticket is refunded.");

  private DuplicateAxiomOfficeModel() {}

  /** Returns the model; building it fails. */
  public static Model model() {
    return Model.of(
        List.of(OfficeModel.TICKET, OfficeModel.ISSUED, OfficeModel.REFUNDED),
        List.of(OfficeModel.ONLY_ISSUED_TICKET_REFUNDED, REFUND));
  }
}
