package io.proofware;

/**
 * Where a {@link Probe} reports to.
 *
 * <p>Individuals are spoken of by name. Two facts are about the same individual when they use the
 * same name.
 */
public interface Facts {

  /**
   * Makes the world of {@code key} current for this thread, creating it on first use.
   *
   * <p>A world is one independent universe of facts. Every axiom is evaluated in each world
   * separately.
   */
  void world(Object key);

  /**
   * Records that {@code symbol} holds for {@code names} in the current world, from now on.
   *
   * <p>For a fluent the state argument is left out: the recorder numbers the facts of a world. For
   * a function, the names are its arguments followed by its value. For a constant, the one name is
   * its value.
   *
   * @throws IllegalArgumentException when the binding did not declare {@code symbol}
   */
  void fact(String symbol, String... names);

  /** Records that {@code name} is an individual of {@code sort} in the current world. */
  void element(String sort, String name);

  /**
   * Returns a name for {@code object} that no other object has in this run.
   *
   * <p>The same object always gets the same name. The object stays reachable until the run ends.
   */
  String nameOf(Object object);
}
