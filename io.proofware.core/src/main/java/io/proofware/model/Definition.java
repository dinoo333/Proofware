package io.proofware.model;

import java.util.ArrayList;
import java.util.List;

/** A predicate defined as equivalent to a formula over other symbols. It is never bound. */
public sealed interface Definition extends Predicate permits Def0, Def1, Def2, Def3 {

  /** Returns the variables of its head, in order. */
  List<Var<?>> parameters();

  /** Returns the formula the predicate stands for. */
  Formula body();

  @Override
  default List<Sort<?>> sorts() {
    List<Sort<?>> out = new ArrayList<>();
    for (Var<?> parameter : parameters()) {
      out.add(parameter == null ? null : parameter.sort());
    }
    return Parts.copy(out);
  }
}
