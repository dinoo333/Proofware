package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Main;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Checks the traces of two recordings of {@link BoxOfficeTest} alone: run-clean, with
 * {@link OfficeBinding}, and run-faulty, with {@link FaultyOfficeBinding}. The tests of the sample
 * passed in both recordings, or the build would have failed before this test runs.
 */
class CleanAndFaultyRunAcceptanceTest {

  private static CheckRun clean() throws IOException {
    return CheckRun.of(OfficeModel.class.getName(), System.getProperty("proofware.trace.clean"));
  }

  private static CheckRun faulty() throws IOException {
    return CheckRun.of(OfficeModel.class.getName(), System.getProperty("proofware.trace.faulty"));
  }

  @Test
  void cleanResultSaysOnlyThatNoViolationWasFoundInThisTrace() throws IOException {
    CheckRun run = clean();

    assertThat(run.status()).isEqualTo(Main.NO_VIOLATION);
    assertThat(run.text()).contains("result: no violation found in this trace\n")
        .doesNotContain("VIOLATED ").doesNotContainIgnoringCase("proven")
        .doesNotContainIgnoringCase("proof").doesNotContainIgnoringCase("conform");
    assertThat(run.values("violation found")).containsExactly("false");
    assertThat(run.values("result unreliable")).containsExactly("false");
  }

  @Test
  void failingProbeAndUndeclaredSymbolAreRecorderFaultsAndTheCodeRunsOn() throws IOException {
    CheckRun run = faulty();

    assertThat(run.values("recorder fault"))
        .anySatisfy(fault -> assertThat(fault).startsWith("probe failed at return ")
            .contains("BoxOffice issue").contains("ClassCastException"))
        .anySatisfy(fault -> assertThat(fault).startsWith("probe failed at return ")
            .contains("BoxOffice book")
            .contains("symbol not declared by the binding: Booked"));
    // The code went on: every BoxOffice of BoxOfficeTest opened its world and reported its seats.
    assertThat(run.values("worlds")).containsExactly("5");
    assertThat(run.values("bound symbol never true")).doesNotContain("Blocked");
  }

  @Test
  void recorderFaultIsListedApartFromViolationsAndMakesTheResultUnreliable() throws IOException {
    CheckRun run = faulty();

    assertThat(run.status()).isEqualTo(Main.UNRELIABLE);
    assertThat(run.text()).contains("recorder fault: probe failed at ")
        .contains("result: no violation found in this trace\n")
        .contains("result: unreliable, because the run had a recorder fault\n");
    assertThat(run.all("axiom")).noneSatisfy(row -> assertThat(row.get(1)).isEqualTo("VIOLATED"));
    assertThat(run.values("violation found")).containsExactly("false");
    assertThat(run.values("result unreliable")).containsExactly("true");
  }

  @Test
  void waitingListAxiomIsNotExercisedInCleanAndFaultyRuns() throws IOException {
    for (CheckRun run : new CheckRun[] {clean(), faulty()}) {
      List<List<String>> rows = run.all("axiom").stream()
          .filter(row -> row.getFirst().equals("office.A6")).toList();
      assertThat(rows).containsExactly(
          List.of("office.A6", "NOT EXERCISED", "no world gives the variables a value"));
    }
  }

  @Test
  void machineReportHoldsTheTextOfCleanAndFaultyRuns() throws IOException {
    for (CheckRun run : new CheckRun[] {clean(), faulty()}) {
      assertThat(run.textLines()).containsExactlyElementsOf(run.textLinesOfRows());
      assertThat(run.values("exit status")).containsExactly(Integer.toString(run.status()));
    }
  }
}
