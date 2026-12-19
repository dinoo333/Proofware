package io.proofware.acceptance.office;

/** A class named as a model class by mistake: it provides no {@code model()}. */
public final class OfficeRulesWithoutModel {
  private OfficeRulesWithoutModel() {}

  /** Returns the rules of the box office as words. */
  public static String rules() {
    return "A seat has at most one ticket.";
  }
}
