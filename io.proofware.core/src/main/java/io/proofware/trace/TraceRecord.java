package io.proofware.trace;

import java.util.List;

/**
 * One line of a trace.
 *
 * <p>The trace is the only contract between a verification run and a check. A trace starts with
 * {@link Bound} and, when the run ended normally, ends with {@link End}.
 */
public sealed interface TraceRecord {

  /** The label of a world that was opened while no test was running. */
  String UNKNOWN_TEST = "?";

  /**
   * The symbols the binding declared.
   *
   * @param symbols the bound symbols, in the order the binding declared them
   */
  record Bound(List<String> symbols) implements TraceRecord {}

  /**
   * A world, written when it is first seen and again once its test is known.
   *
   * @param world the number of the world
   * @param test the test that was running, or {@link #UNKNOWN_TEST}
   */
  record WorldOpened(int world, String test) implements TraceRecord {}

  /**
   * An individual that belongs to a sort of a world.
   *
   * @param world the number of the world
   * @param sort the sort
   * @param name the name of the individual
   */
  record Element(int world, String sort, String name) implements TraceRecord {}

  /**
   * A symbol that holds for named individuals in a world.
   *
   * @param world the number of the world
   * @param sequence the order of this fact among the facts of its world, from 1
   * @param symbol the bound symbol
   * @param names the names of the arguments
   * @param site the code location of the call that made the fact true
   */
  record Fact(int world, int sequence, String symbol, List<String> names, String site)
      implements TraceRecord {}

  /**
   * A failure of the product or of the binding during the run.
   *
   * @param text what failed
   */
  record Fault(String text) implements TraceRecord {}

  /**
   * The normal end of the run.
   *
   * @param dropped the facts and elements reported while no world was current
   * @param probeFailures the probes that threw
   */
  record End(int dropped, int probeFailures) implements TraceRecord {}
}
