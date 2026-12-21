package io.proofware.model;

import java.util.List;

/** A function. A constant is a function without arguments. */
public sealed interface Function extends Symbol permits Const, Func1, Func2, Func3 {

  /** Returns the sorts of its arguments, in order. */
  List<Sort<?>> arguments();

  /** Returns the sort of its value. */
  Sort<?> result();
}
