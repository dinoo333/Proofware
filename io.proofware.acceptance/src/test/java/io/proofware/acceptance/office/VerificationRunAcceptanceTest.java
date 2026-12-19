package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.Probe;
import io.proofware.Probes;
import io.proofware.check.Main;
import io.proofware.model.Definition;
import io.proofware.model.Model;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Checks the trace that {@link BoxOfficeTest} and {@link BoxOfficeHuntTest} left behind when they
 * ran with the agent attached. This test runs afterwards, without the agent.
 */
class VerificationRunAcceptanceTest {
  private static final Path TRACE = Path.of(System.getProperty("proofware.trace"));

  /** Runs the checker's command line on the trace, as a project would. */
  private static CheckRun run() throws IOException {
    return CheckRun.of(OfficeModel.class.getName(), TRACE.toString());
  }

  /** Returns the verdict label and lines of the axiom row of {@code id}. */
  private static List<String> axiom(CheckRun run, String id) {
    List<List<String>> rows = run.all("axiom").stream().filter(row -> row.getFirst().equals(id))
        .toList();
    assertThat(rows).as("axiom rows of " + id).hasSize(1);
    return rows.getFirst().subList(1, rows.getFirst().size());
  }

  @Test
  void runIsRecordedWithNoRecorderFault() throws IOException {
    CheckRun run = run();

    assertThat(run.values("result unreliable")).containsExactly("false");
    assertThat(run.values("recorder fault")).isEmpty();
    assertThat(run.values("worlds")).containsExactly("6");
    assertThat(run.text())
        .startsWith("trace: 6 worlds, 0 facts dropped outside a world, 0 probe failures\n")
        .contains("bound symbols: Blocked, Issued, seatOf, guestOf, Cancelled\n");
  }

  @Test
  void plantedDefectIsFoundByTheHuntFixture() throws IOException {
    List<String> blockedSeat = axiom(run(), "office.A2");

    assertThat(blockedSeat.getFirst()).isEqualTo("VIOLATED");
    List<String> lines = blockedSeat.subList(1, blockedSeat.size());
    assertThat(lines.get(0))
        .isEqualTo("in 1 of 6 worlds; first: BoxOfficeHuntTest#blockedSeatBookedTogether");
    assertThat(lines.get(1)).matches("t=A1  s=2  k=Ticket#\\d+");
    assertThat(lines).anySatisfy(line -> assertThat(line)
        .startsWith("Blocked at io.proofware.acceptance.office.BoxOffice.<init>:"));
    assertThat(lines).anySatisfy(line -> assertThat(line)
        .startsWith("Issued at io.proofware.acceptance.office.BoxOffice.issue:"));
  }

  @Test
  void axiomTheCodeObeysIsHeld() throws IOException {
    assertThat(axiom(run(), "office.A1"))
        .containsExactly("HELD", "premise true in 5 of 6 worlds");
  }

  @Test
  void reportSaysWhatTheRunDidNotCheck() throws IOException {
    CheckRun run = run();

    assertThat(axiom(run, "office.A3")).containsExactly("NOT EXERCISED",
        "premise never true; first part never met: Cancelled(s1)");
    assertThat(axiom(run, "office.A4")).containsExactly("NOT BOUND", "Refunded");
    assertThat(run.values("bound symbol never true")).containsExactly("Cancelled");
  }

  @Test
  void checkerSignalsTheViolationToTheBuild() throws IOException {
    CheckRun run = run();

    assertThat(run.status()).isEqualTo(Main.VIOLATED);
    assertThat(run.text())
        .contains("verdicts: 1 VIOLATED, 1 HELD, 1 NOT EXERCISED, 1 NOT BOUND\n")
        .contains("result: 1 violated\n");
    List<String> lines = run.errors().lines().toList();
    assertThat(lines).hasSize(1);
    assertThat(lines.getFirst()).startsWith(CheckRun.REPORT_LINE);
    Path written = run.report();
    assertThat(written).isAbsolute().isRegularFile()
        .hasParent(Path.of("target/proofware-reports").toAbsolutePath());
    assertThat(written.getFileName().toString()).endsWith("-report.csv");
    assertThat(Files.readString(written)).startsWith("exit status,1\n")
        .contains("verdict count,NOT EXERCISED,1\n").contains("violation found,true\n");
  }

  @Test
  void machineReportFieldsAreDecoded() {
    assertThat(CheckRun.rows("recorder fault,a\\,b \\\\ c\\nd\\re\naxiom,x,HELD\n"))
        .containsExactly(List.of("recorder fault", "a,b \\ c\nd\re"),
            List.of("axiom", "x", "HELD"));
  }

  @Test
  void bindingReportsOnlySymbolsTheModelDeclares() {
    List<String> symbols = new ArrayList<>();
    new OfficeBinding().bind(new Probes() {
      @Override
      public Probes symbols(String... names) {
        symbols.addAll(Arrays.asList(names));
        return this;
      }

      @Override
      public Probes onEnter(String className, String methodName, Probe probe) {
        return this;
      }

      @Override
      public Probes onReturn(String className, String methodName, Probe probe) {
        return this;
      }
    });
    Model model = OfficeModel.model();

    assertThat(symbols).containsExactly("Blocked", "Issued", "seatOf", "guestOf", "Cancelled");
    assertThat(symbols).allSatisfy(symbol -> assertThat(model.symbol(symbol)).as(symbol)
        .isNotNull().isNotInstanceOf(Definition.class));
  }
}
