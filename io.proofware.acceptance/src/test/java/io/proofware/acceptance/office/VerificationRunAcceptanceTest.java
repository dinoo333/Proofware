package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.Probe;
import io.proofware.Probes;
import io.proofware.check.Checker;
import io.proofware.check.Main;
import io.proofware.check.Report;
import io.proofware.check.Verdict;
import io.proofware.model.Definition;
import io.proofware.model.Model;
import io.proofware.trace.TraceReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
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

  private static Report report() throws IOException {
    return Checker.check(OfficeModel.model(), TraceReader.read(TRACE));
  }

  @Test
  void runIsRecordedWithNoRecorderFault() throws IOException {
    Report report = report();

    assertThat(report.unreliable()).isFalse();
    assertThat(report.faults()).isEmpty();
    assertThat(report.worlds()).isEqualTo(6);
    assertThat(report.text())
        .startsWith("trace: 6 worlds, 0 facts dropped outside a world, 0 probe failures\n")
        .contains("bound symbols: Blocked, Issued, seatOf, guestOf, Cancelled\n");
  }

  @Test
  void plantedDefectIsFoundByTheHuntFixture() throws IOException {
    Report.Entry blockedSeat = report().entry("office.A2");

    assertThat(blockedSeat.verdict()).isEqualTo(Verdict.VIOLATED);
    assertThat(blockedSeat.lines().get(0))
        .isEqualTo("in 1 of 6 worlds; first: BoxOfficeHuntTest#blockedSeatBookedTogether");
    assertThat(blockedSeat.lines().get(1)).matches("t=A1  s=2  k=Ticket#\\d+");
    assertThat(blockedSeat.lines()).anySatisfy(line -> assertThat(line)
        .startsWith("Blocked at io.proofware.acceptance.office.BoxOffice.<init>:"));
    assertThat(blockedSeat.lines()).anySatisfy(line -> assertThat(line)
        .startsWith("Issued at io.proofware.acceptance.office.BoxOffice.issue:"));
  }

  @Test
  void axiomTheCodeObeysIsHeld() throws IOException {
    Report.Entry oneTicketPerSeat = report().entry("office.A1");

    assertThat(oneTicketPerSeat.verdict()).isEqualTo(Verdict.HELD);
    assertThat(oneTicketPerSeat.lines()).containsExactly("premise true in 5 of 6 worlds");
  }

  @Test
  void reportSaysWhatTheRunDidNotCheck() throws IOException {
    Report report = report();

    assertThat(report.entry("office.A3").verdict()).isEqualTo(Verdict.NOT_EXERCISED);
    assertThat(report.entry("office.A3").lines())
        .containsExactly("premise never true; first part never met: Cancelled(s1)");
    assertThat(report.entry("office.A4").verdict()).isEqualTo(Verdict.NOT_BOUND);
    assertThat(report.entry("office.A4").lines()).containsExactly("Refunded");
    assertThat(report.neverTrue()).containsExactly("Cancelled");
  }

  @Test
  void checkerSignalsTheViolationToTheBuild() throws IOException {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    ByteArrayOutputStream err = new ByteArrayOutputStream();

    int status = Main.run(new String[] {OfficeModel.class.getName(), TRACE.toString()},
        new PrintStream(out, true, StandardCharsets.UTF_8),
        new PrintStream(err, true, StandardCharsets.UTF_8));

    assertThat(status).isEqualTo(Main.VIOLATED);
    assertThat(out.toString(StandardCharsets.UTF_8))
        .contains("verdicts: 1 VIOLATED, 1 HELD, 1 NOT EXERCISED, 1 NOT BOUND\n")
        .contains("result: 1 violated\n");
    List<String> lines = err.toString(StandardCharsets.UTF_8).lines().toList();
    assertThat(lines).hasSize(1);
    assertThat(lines.getFirst()).startsWith("machine report: ");
    Path written = Path.of(lines.getFirst().substring("machine report: ".length()));
    assertThat(written).isAbsolute().isRegularFile()
        .hasParent(Path.of("target/proofware-reports").toAbsolutePath());
    assertThat(written.getFileName().toString()).endsWith("-report.csv");
    assertThat(Files.readString(written)).startsWith("exit status,1\n")
        .contains("verdict count,NOT EXERCISED,1\n").contains("violation found,true\n");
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
