package io.proofware.selfcheck;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;

import io.proofware.model.Model;
import io.proofware.model.ModelException;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import java.util.List;

/** A shop model that {@link SelfCheckPolicyTest} names to the checker's command line. */
public final class ShopModel {
  private interface Order {}

  private static final Sort<Order> ORDER = sort("t.V1", "Order");
  private static final Pred2<State, Order> PAID = pred("t.V2", "Paid", STATE, ORDER);
  private static final Pred2<State, Order> SHIPPED = pred("t.V3", "Shipped", STATE, ORDER);
  private static final Pred2<State, Order> REFUNDED = pred("t.V4", "Refunded", STATE, ORDER);
  private static final Var<State> S = STATE.var("s");
  private static final Var<Order> O = ORDER.var("o");

  private ShopModel() {}

  /** Returns the model: only a paid order is shipped. */
  public static Model model() {
    return Model.of(List.of(ORDER, PAID, SHIPPED, REFUNDED),
        List.of(axiom("t.A1").forAll(S, O).holds(SHIPPED.of(S, O).implies(PAID.of(S, O)))
            .gloss("Only a paid order is shipped.")));
  }

  /** A model class whose model is rejected. */
  public static final class Rejected {
    private Rejected() {}

    /** Throws the rejection of an axiom with an unbound variable. */
    public static Model model() {
      throw new ModelException("variable o is not bound by a quantifier in axiom t.A1");
    }
  }
}
