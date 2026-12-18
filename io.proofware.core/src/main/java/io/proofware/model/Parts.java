package io.proofware.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

/** Unmodifiable lists that keep a null element, so that {@link Model#of} can report it. */
final class Parts {
  private Parts() {}

  @SafeVarargs
  static <T> List<T> of(T... parts) {
    return parts == null ? null : Collections.unmodifiableList(Arrays.asList(parts.clone()));
  }

  static <T> List<T> copy(Collection<? extends T> parts) {
    return parts == null ? null : Collections.unmodifiableList(new ArrayList<>(parts));
  }
}
