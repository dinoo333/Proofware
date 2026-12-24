package io.proofware.selfcheck;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.Probe;
import io.proofware.Probes;
import io.proofware.model.Definition;
import io.proofware.model.Model;
import io.proofware.trace.TraceRecord;
import io.proofware.trace.TraceWriter;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CheckerBindingTest {
  @TempDir
  Path directory;

  /** What the binding registers. */
  private static final class Registered implements Probes {
    private final List<String> symbols = new ArrayList<>();
    private final List<String> methods = new ArrayList<>();

    @Override
    public Probes symbols(String... names) {
      symbols.addAll(Arrays.asList(names));
      return this;
    }

    @Override
    public Probes onEnter(String className, String methodName, Probe probe) {
      methods.add(className + " " + methodName);
      return this;
    }

    @Override
    public Probes onReturn(String className, String methodName, Probe probe) {
      methods.add(className + " " + methodName);
      return this;
    }

    @Override
    public Probes onThrow(String className, String methodName, Probe probe) {
      methods.add(className + " " + methodName);
      return this;
    }
  }

  private static Registered registered() {
    Registered registered = new Registered();
    new CheckerBinding().bind(registered);
    return registered;
  }

  @Test
  void everyProbedMethodExists() throws ClassNotFoundException {
    for (String method : registered().methods) {
      String[] parts = method.split(" ");
      Method[] declared = Class.forName(parts[0]).getDeclaredMethods();

      assertThat(declared).as(method).extracting(Method::getName).contains(parts[1]);
    }
  }

  @Test
  void probedClassesAreCheckerClassesOnly() {
    assertThat(registered().methods).allSatisfy(method ->
        assertThat(method).startsWith("io.proofware.check."));
  }

  @Test
  void boundSymbolsAreTheDeclaredSymbolsOfTheModel() {
    Model model = CheckerModel.model();
    List<String> bound = registered().symbols;

    assertThat(bound).allSatisfy(symbol -> assertThat(model.symbol(symbol)).as(symbol)
        .isNotNull().isNotInstanceOf(Definition.class));
    assertThat(model.axioms()).allSatisfy(axiom ->
        assertThat(bound).containsAll(Model.symbolsOf(axiom.formula())));
  }

  /** Writes one world of the checker's test with the facts given, and returns the trace file. */
  private Path trace(String... facts) throws IOException {
    Path file = directory.resolve("trace.jsonl");
    try (TraceWriter writer = new TraceWriter(file)) {
      writer.write(new TraceRecord.Bound(List.of("Rejected", "HasVerdict")));
      writer.write(new TraceRecord.WorldOpened(1, "FaultyCheck#run"));
      int sequence = 0;
      for (String fact : facts) {
        String[] parts = fact.split(" ");
        writer.write(new TraceRecord.Fact(1, ++sequence, parts[0],
            List.of(parts).subList(1, parts.length), "io.proofware.check.Checker.check:1"));
      }
      writer.write(new TraceRecord.End(0, 0));
    }
    return file;
  }

  private CheckRun rejectionAxiom(Path trace) throws IOException {
    return CheckRun.of(CheckerModel.class.getName(), trace.toString(), "pw.A20");
  }

  @Test
  void checkThatJudgedAnAxiomAndThenRejectedItsInputViolatesTheRejectionAxiom()
      throws IOException {
    CheckRun run = rejectionAxiom(trace("HasVerdict t.A1 HELD", "Rejected", "Rejected"));

    assertThat(run.status()).isEqualTo(1);
    assertThat(run.all("axiom")).singleElement().satisfies(row -> {
      assertThat(row.get(0)).isEqualTo("pw.A20");
      assertThat(row.get(1)).isEqualTo("VIOLATED");
      assertThat(row.get(2)).isEqualTo("in 1 of 1 worlds; first: FaultyCheck#run");
      assertThat(row).contains("a=t.A1  v=HELD");
    });
  }

  @Test
  void checkThatRejectedItsInputAndJudgedNothingHoldsTheRejectionAxiom() throws IOException {
    CheckRun run = rejectionAxiom(trace("Rejected"));

    assertThat(run.status()).isZero();
    assertThat(run.all("axiom")).singleElement().satisfies(row -> {
      assertThat(row.get(0)).isEqualTo("pw.A20");
      assertThat(row.subList(1, row.size()))
          .containsExactly("HELD", "premise true in 1 of 1 worlds");
    });
  }

  @Test
  void checkThatJudgedAxiomsAndWasNotRejectedLeavesTheRejectionAxiomNotExercised()
      throws IOException {
    CheckRun run = rejectionAxiom(trace("HasVerdict t.A1 HELD"));

    assertThat(run.all("axiom").getFirst()).containsExactly("pw.A20", "NOT EXERCISED",
        "premise never true; first part never met: Rejected");
  }
}
