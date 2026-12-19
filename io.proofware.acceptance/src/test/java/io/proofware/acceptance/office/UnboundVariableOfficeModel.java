package io.proofware.acceptance.office;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;

import io.proofware.model.Axiom;
import io.proofware.model.Model;
import io.proofware.model.State;
import io.proofware.model.Var;
import java.util.List;

/** A model of the box office whose axiom uses a ticket variable that no quantifier binds. */
public final class UnboundVariableOfficeModel {
  private static final Var<State> s = STATE.var("s");
  private static final Var<OfficeModel.Ticket> k = OfficeModel.TICKET.var("k");

  /** Every ticket is issued: {@code k} is not bound. */
  public static final Axiom EVERY_TICKET_ISSUED = axiom("office.A1").forAll(s)
      .holds(OfficeModel.ISSUED.of(s, k))
      .gloss("Every ticket is issued.");

  private UnboundVariableOfficeModel() {}

  /** Returns the model; building it fails. */
  public static Model model() {
    return Model.of(List.of(OfficeModel.TICKET, OfficeModel.ISSUED), List.of(EVERY_TICKET_ISSUED));
  }
}
