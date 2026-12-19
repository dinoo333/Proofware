package io.proofware.acceptance.office;

import io.proofware.model.Model;
import java.util.List;

/**
 * A model of the box office that does not declare {@code Cancelled}, {@code Refunded},
 * {@code Request} or {@code requestedSeat}. Of these, {@link OfficeBinding} reports
 * {@code Cancelled} and {@code requestedSeat}.
 *
 * <p>The checker reads the bound symbols in the order the binding declares them and stops at the
 * first one the model does not declare. {@code Cancelled} comes before {@code requestedSeat}, so
 * the cause names {@code Cancelled}. A test that expects that cause depends on this order.
 */
public final class NarrowOfficeModel {
  private NarrowOfficeModel() {}

  /** Returns the model with only the axioms {@code office.A1} and {@code office.A2}. */
  public static Model model() {
    return Model.of(
        List.of(OfficeModel.SEAT, OfficeModel.GUEST, OfficeModel.TICKET, OfficeModel.BLOCKED,
            OfficeModel.ISSUED, OfficeModel.SEAT_OF, OfficeModel.GUEST_OF),
        List.of(OfficeModel.ONE_TICKET_PER_SEAT, OfficeModel.NO_TICKET_FOR_BLOCKED_SEAT));
  }
}
