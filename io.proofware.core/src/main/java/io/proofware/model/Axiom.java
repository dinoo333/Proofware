package io.proofware.model;

import java.util.List;
import java.util.stream.Collectors;

/**
 * An identified axiom of a model.
 *
 * @param id the axiom identifier, unique in its model
 * @param forAll the variables of its leading universal quantifier; may be empty
 * @param formula the formula, under that quantifier
 * @param gloss what the axiom says, in words
 */
public record Axiom(String id, List<Var<?>> forAll, Formula formula, String gloss) {

  /** Copies {@code forAll}, keeping a null element so that a model can report it. */
  public Axiom {
    forAll = Parts.copy(forAll);
  }

  /** Returns the formula with its leading quantifier, as text, for reviewers and reports only. */
  public String text() {
    String body = formula == null ? "null" : formula.text();
    if (forAll == null || forAll.isEmpty()) {
      return body;
    }
    return "∀" + forAll.stream().map(v -> v == null ? "null" : v.letter())
        .collect(Collectors.joining(",")) + ". " + body;
  }
}
