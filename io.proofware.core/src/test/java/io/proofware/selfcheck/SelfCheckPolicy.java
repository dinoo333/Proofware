package io.proofware.selfcheck;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Decides whether the self-check fails Proofware's build. It runs the checker's command line and
 * reads the machine report that run names; it adds no exit status and no option to the checker.
 */
final class SelfCheckPolicy {

  private SelfCheckPolicy() {}

  /**
   * What the self-check found.
   *
   * @param report the text of the checker's report; empty when the input cannot be used
   * @param failures why the build fails; empty when it does not
   */
  record Outcome(String report, List<String> failures) {}

  /**
   * Checks {@code trace} against the model of {@code modelClass} and says whether the build fails.
   * A model or a trace that cannot be used fails the build, and so does a run that names no
   * machine report.
   */
  static Outcome judge(String modelClass, Path trace, Map<String, String> reasons) {
    CheckRun run;
    try {
      run = CheckRun.of(modelClass, trace.toString());
    } catch (IOException unreadable) {
      return new Outcome("", List.of("the machine report cannot be read: " + unreadable));
    }
    if (run.report() == null) {
      return new Outcome(run.text(), List.of("the checker wrote no machine report: "
          + run.errors().strip()));
    }
    List<String> causes = run.values("cause");
    if (!causes.isEmpty()) {
      return new Outcome("", List.of("the input of the self-check cannot be used: "
          + String.join("; ", causes)));
    }
    return new Outcome(run.text(), failures(run, reasons));
  }

  /** Returns why the machine report of {@code run} fails the build; empty when it does not. */
  static List<String> failures(CheckRun run, Map<String, String> reasons) {
    List<String> out = new ArrayList<>();
    for (List<String> axiom : run.all("axiom")) {
      if (!axiom.get(1).equals("HELD")) {
        out.add(axiom.get(0) + " is " + axiom.get(1) + ": "
            + String.join(" / ", axiom.subList(2, axiom.size())));
      }
    }
    List<String> faults = run.values("recorder fault");
    List<String> unreliable = run.values("result unreliable");
    if (unreliable.size() != 1) {
      out.add("the machine report has " + unreliable.size()
          + " \"result unreliable\" rows; expected exactly 1");
    } else if (unreliable.getFirst().equals("true")) {
      out.add("the trace holds a recorder fault"
          + (faults.isEmpty() ? "" : ": " + String.join("; ", faults)));
    }
    List<String> neverTrue = run.values("bound symbol never true");
    for (String symbol : neverTrue) {
      if (!reasons.containsKey(symbol)) {
        out.add("bound symbol " + symbol + " was never true, and no reason is written down");
      }
    }
    for (String symbol : reasons.keySet()) {
      if (!neverTrue.contains(symbol)) {
        out.add("the written reason for " + symbol + " is stale: " + symbol
            + " is true in some world or is no longer bound");
      }
    }
    return out;
  }
}
