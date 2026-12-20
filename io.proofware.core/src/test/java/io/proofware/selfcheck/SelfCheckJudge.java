package io.proofware.selfcheck;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.trace.TraceReader;
import io.proofware.trace.TraceRecord;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * The self-check: judges the trace that the tests of {@code io.proofware.check} left behind when
 * they ran with the agent and {@link CheckerBinding}. It runs afterwards, without the agent.
 */
class SelfCheckJudge {
  private static final Path TRACE = Path.of(System.getProperty("proofware.selfcheck.trace"));
  private static final Path AGENT = Path.of(System.getProperty("proofware.selfcheck.agent"));
  private static final String CHECK_PACKAGE = "io.proofware.check";

  @Test
  void traceIsTheRecordedRunOfTheCheckerTests() throws IOException, URISyntaxException {
    assertThat(AGENT).isRegularFile();
    assertThat(TRACE).as("the trace of this build").isRegularFile();
    assertThat(Files.getLastModifiedTime(TRACE))
        .isGreaterThanOrEqualTo(Files.getLastModifiedTime(AGENT));
    List<TraceRecord> trace = TraceReader.read(TRACE);

    Map<Integer, String> tests = new LinkedHashMap<>();
    for (TraceRecord record : trace) {
      if (record instanceof TraceRecord.WorldOpened opened
          && !opened.test().equals(TraceRecord.UNKNOWN_TEST)) {
        tests.putIfAbsent(opened.world(), opened.test());
      }
    }
    Set<Integer> worlds = trace.stream().filter(TraceRecord.WorldOpened.class::isInstance)
        .map(record -> ((TraceRecord.WorldOpened) record).world())
        .collect(Collectors.toCollection(TreeSet::new));
    Set<String> classes = tests.values().stream().map(test -> test.substring(0, test.indexOf('#')))
        .collect(Collectors.toCollection(TreeSet::new));

    assertThat(tests.keySet()).as("every world has a known test").containsAll(worlds);
    assertThat(classes).as("the recorded tests are every *Test class of " + CHECK_PACKAGE)
        .isEqualTo(testClassesOfTheCheckPackage());
    assertThat(trace).as("the probed checker is the copy the agent instrumented")
        .anySatisfy(record -> assertThat(site(record))
            .startsWith(CheckerBinding.CHECKER + ".judge:"))
        .anySatisfy(record -> assertThat(site(record)).startsWith(CheckerBinding.MAIN + ".run:"))
        .anySatisfy(record -> assertThat(site(record))
            .startsWith(CheckerBinding.EVALUATION + ".holds:"));
  }

  @Test
  void selfCheckFindsNothingThatFailsTheBuild() {
    SelfCheckPolicy.Outcome outcome =
        SelfCheckPolicy.judge(CheckerModel.class.getName(), TRACE, NeverTrueReasons.REASONS);

    System.out.println("self-check report:\n" + outcome.report());
    assertThat(outcome.failures()).as(outcome.report()).isEmpty();
  }

  @Test
  void selfCheckReportSaysOnlyThatNoViolationWasFoundInThisTrace() {
    SelfCheckPolicy.Outcome outcome =
        SelfCheckPolicy.judge(CheckerModel.class.getName(), TRACE, NeverTrueReasons.REASONS);

    assertThat(outcome.failures()).as("precondition: the self-check fails nothing").isEmpty();
    assertThat(outcome.report().lines().filter(line -> line.startsWith("result: ")))
        .containsExactly("result: no violation found in this trace");
    assertThat(outcome.report()).as("the report claims no proof and no conformance")
        .doesNotContainIgnoringCase("prove")
        .doesNotContainIgnoringCase("proof")
        .doesNotContainIgnoringCase("conform");
  }

  private static String site(TraceRecord record) {
    return record instanceof TraceRecord.Fact fact ? fact.site() : "";
  }

  /** The simple names of the top-level {@code *Test} classes compiled into the check package. */
  private static Set<String> testClassesOfTheCheckPackage() throws IOException, URISyntaxException {
    Path classes = Path.of(SelfCheckJudge.class.getProtectionDomain().getCodeSource().getLocation()
        .toURI()).resolve(CHECK_PACKAGE.replace('.', '/'));
    try (Stream<Path> files = Files.list(classes)) {
      return files.map(file -> file.getFileName().toString())
          .filter(name -> name.endsWith("Test.class"))
          .map(name -> name.substring(0, name.length() - ".class".length()))
          .collect(Collectors.toCollection(TreeSet::new));
    }
  }
}
