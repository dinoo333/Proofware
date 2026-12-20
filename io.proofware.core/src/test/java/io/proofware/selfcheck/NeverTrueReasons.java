package io.proofware.selfcheck;

import java.util.Map;

/**
 * The developer's written reasons why a bound symbol of the self-check may stay never true, by
 * symbol. A reason waives only the build failure: the checker's report still names the symbol.
 */
final class NeverTrueReasons {

  /** The reasons, by symbol. */
  static final Map<String, String> REASONS = Map.of();

  private NeverTrueReasons() {}
}
