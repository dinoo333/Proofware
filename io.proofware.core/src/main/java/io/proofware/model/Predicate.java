package io.proofware.model;

import java.util.List;

/** A predicate, declared or defined. A predicate whose first sort is State is a fluent. */
public sealed interface Predicate extends Symbol
    permits Pred0, Pred1, Pred2, Pred3, Pred4, Definition {

  /** Returns the sorts of its arguments, in order. */
  List<Sort<?>> sorts();

  /** Returns true when the first sort is {@link Dsl#STATE}. */
  default boolean fluent() {
    List<Sort<?>> sorts = sorts();
    return sorts != null && !sorts.isEmpty() && Dsl.STATE.equals(sorts.get(0));
  }
}
