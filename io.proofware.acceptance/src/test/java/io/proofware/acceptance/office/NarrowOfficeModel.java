package io.proofware.acceptance.office;

import io.proofware.model.Model;
import java.util.List;

/**
 * A model of the box office that does not declare {@code Cancelled}, which OfficeBinding reports.
 */
public final class NarrowOfficeModel {
  private NarrowOfficeModel() {}

  /** Returns the model without {@code Cancelled} and without the axiom that uses it. */
  public static Model model() {
    return Model.of(
        List.of(OfficeModel.SEAT, OfficeModel.GUEST, OfficeModel.TICKET, OfficeModel.BLOCKED,
            OfficeModel.ISSUED, OfficeModel.SEAT_OF, OfficeModel.GUEST_OF),
        List.of(OfficeModel.ONE_TICKET_PER_SEAT, OfficeModel.NO_TICKET_FOR_BLOCKED_SEAT));
  }
}
