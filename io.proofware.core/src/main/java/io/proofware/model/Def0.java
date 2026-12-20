package io.proofware.model;

import java.util.List;

/**
 * A defined predicate without parameters. It is itself an atom.
 *
 * @param id the identifier of the declaration
 * @param name the name of the predicate
 * @param body the formula it stands for
 */
public record Def0(String id, String name, Formula body) implements Definition, Atom {

  @Override
  public List<Var<?>> parameters() {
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
