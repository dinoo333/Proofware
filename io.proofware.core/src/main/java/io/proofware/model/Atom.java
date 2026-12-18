package io.proofware.model;

import java.util.List;

/** A predicate applied to arguments. */
public sealed interface Atom extends Formula permits AppliedPredicate, Pred0, Def0 {

  /** Returns the predicate, declared or defined. */
  Predicate predicate();

  /** Returns the arguments, in order; empty for a predicate without arguments. */
  List<Term<?>> arguments();
}
