package io.proofware.selfcheck;

import io.proofware.check.CheckInputException;
import io.proofware.check.Checker;
import io.proofware.check.Report;
import io.proofware.check.Verdict;
import io.proofware.model.Model;
import io.proofware.model.ModelException;
import io.proofware.trace.TraceFormatException;
import io.proofware.trace.TraceReader;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Decides whether the self-check fails Proofware's build. It reads the checker's report; it adds no
 * exit status and no option to the checker.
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
   * Checks {@code trace} against the model and says whether the build fails. A model or a trace
   * that cannot be used fails the build.
   */
  static Outcome judge(Supplier<Model> model, Path trace, Map<String, String> reasons) {
    Report report;
    try {
      report = Checker.check(model.get(), TraceReader.read(trace));
    } catch (IOException | ModelException | TraceFormatException | CheckInputException unusable) {
      return new Outcome("", List.of("the input of the self-check cannot be used: " + unusable));
    }
    return new Outcome(report.text(), failures(report, reasons));
  }

  /** Returns why {@code report} fails the build; empty when it does not. */
  static List<String> failures(Report report, Map<String, String> reasons) {
    List<String> out = new ArrayList<>();
    for (Report.Entry entry : report.entries()) {
      if (entry.verdict() != Verdict.HELD) {
        out.add(entry.id() + " is " + entry.verdict().label() + ": "
            + String.join(" / ", entry.lines()));
      }
    }
    if (report.unreliable()) {
      out.add("the trace holds a recorder fault" + (report.faults().isEmpty()
          ? "" : ": " + String.join("; ", report.faults())));
    }
    for (String symbol : report.neverTrue()) {
      if (!reasons.containsKey(symbol)) {
        out.add("bound symbol " + symbol + " was never true, and no reason is written down");
      }
    }
    for (String symbol : reasons.keySet()) {
      if (!report.neverTrue().contains(symbol)) {
        out.add("the written reason for " + symbol + " is stale: " + symbol
            + " is true in some world or is no longer bound");
      }
    }
    return out;
  }
}
