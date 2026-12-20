package io.proofware.check;

/** The result of checking one axiom over a trace. A verdict speaks about the recorded runs only. */
public enum Verdict {
  /** Some world has an assignment that makes the axiom false. */
  VIOLATED("VIOLATED"),
  /** The premise was true in some world and no world violated the axiom. */
  HELD("HELD"),
  /** No world made the premise true. */
  NOT_EXERCISED("NOT EXERCISED"),
  /** The axiom uses a symbol the binding does not declare. */
  NOT_BOUND("NOT BOUND");

  private final String label;

  Verdict(String label) {
    this.label = label;
  }

  /** Returns the verdict as a report prints it. */
  public String label() {
    return label;
  }
}
