package io.proofware.model;

import java.util.List;

/**
 * A predicate without arguments. It is itself an atom.
 *
 * @param id the identifier of the declaration
 * @param name the name a binding reports
 */
public record Pred0(String id, String name) implements Predicate, Atom {

  @Override
  public List<Sort<?>> sorts() {
    return List.of();
  }

  @Override
  public Predicate predicate() {
    return this;
  }

  @Override
  public List<Term<?>> arguments() {
    return List.of();
  }
}
