package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Main;
import io.proofware.model.Definition;
import io.proofware.model.Model;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the trace that {@link BoxOfficeTest} and {@link BoxOfficeHuntTest} left behind when they
 * ran with the agent and {@link OfficeBinding} attached (recording run-defect). This test runs
 * afterwards, without the agent.
 */
class VerificationRunAcceptanceTest {
  private static final Path TRACE = Path.of(System.getProperty("proofware.trace.defect"));
  private static final Pattern FACT = Pattern.compile(
      "\\{\"t\":\"fact\",\"w\":(\\d+),\"seq\":(\\d+),\"p\":\"([^\"]*)\",\"a\":\\[([^\\]]*)\\],"
          + "\"at\":\"([^\"]*)\"\\}");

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
        .contains("bound symbols: Blocked, Issued, seatOf, guestOf, Cancelled, requestedSeat, "
            + "IssuedFor, Refused\n");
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
  void axiomAboutRefusedAttemptIsHeldWhereTheCodeIssuesNoTicketForIt() throws IOException {
    // Refused is reported at the throw of book: the two tests that refuse a seat make the premise
    // true. Without onThrow the axiom would be NOT EXERCISED.
    assertThat(axiom(run(), "office.A7"))
        .containsExactly("HELD", "premise true in 2 of 6 worlds");
  }

  @Test
  void reportSaysWhatTheRunDidNotCheck() throws IOException {
    CheckRun run = run();

    assertThat(axiom(run, "office.A3")).containsExactly("NOT EXERCISED",
        "premise never true; first part never met: Cancelled(s1)");
    assertThat(axiom(run, "office.A4")).containsExactly("NOT BOUND", "Refunded");
    assertThat(run.values("bound symbol never true"))
        .containsExactly("Cancelled", "requestedSeat");
  }

  @Test
  void axiomWithoutPremiseIsHeldOnlyWhenSomeWorldGaveItsVariablesValues() throws IOException {
    CheckRun run = run();

    assertThat(axiom(run, "office.A5")).containsExactly("HELD", "evaluated in 6 of 6 worlds");
    assertThat(axiom(run, "office.A6")).containsExactly("NOT EXERCISED",
        "no world gives the variables a value");
  }

  @Test
  void checkerSignalsTheViolationToTheBuild() throws IOException {
    CheckRun run = run();

    assertThat(run.status()).isEqualTo(Main.VIOLATED);
    assertThat(run.text())
        .contains("verdicts: 1 VIOLATED, 3 HELD, 2 NOT EXERCISED, 1 NOT BOUND\n")
        .contains("result: 1 violated\n");
    List<String> lines = run.errors().lines().toList();
    assertThat(lines).hasSize(1);
    assertThat(lines.getFirst()).startsWith(CheckRun.REPORT_LINE);
    Path written = run.report();
    assertThat(written).isAbsolute().isRegularFile()
        .hasParent(Path.of("target/proofware-reports").toAbsolutePath());
    assertThat(written.getFileName().toString()).endsWith("-report.csv");
    assertThat(Files.readString(written)).startsWith("exit status,1\n")
        .contains("verdict count,NOT EXERCISED,2\n").contains("violation found,true\n");
  }

  @Test
  void machineReportFieldsAreDecoded() {
    assertThat(CheckRun.rows("recorder fault,a\\,b \\\\ c\\nd\\re\naxiom,x,HELD\n"))
        .containsExactly(List.of("recorder fault", "a,b \\ c\nd\re"),
            List.of("axiom", "x", "HELD"));
  }

  @Test
  void bindingReportsOnlySymbolsTheModelDeclares() throws IOException {
    List<String> bound = run().values("bound symbol");
    Model model = OfficeModel.model();

    assertThat(bound).containsExactly("Blocked", "Issued", "seatOf", "guestOf", "Cancelled",
        "requestedSeat", "IssuedFor", "Refused");
    assertThat(bound).allSatisfy(symbol -> assertThat(model.symbol(symbol)).as(symbol)
        .isNotNull().isNotInstanceOf(Definition.class));
  }

  @Test
  void everyAxiomGetsExactlyOneVerdict() throws IOException {
    CheckRun run = run();

    assertThat(run.all("axiom")).extracting(row -> row.get(0) + " " + row.get(1))
        .containsExactly("office.A1 HELD", "office.A2 VIOLATED", "office.A3 NOT EXERCISED",
            "office.A4 NOT BOUND", "office.A5 HELD", "office.A6 NOT EXERCISED",
            "office.A7 HELD");
  }

  @Test
  void onlyNamedAxiomsGetVerdicts() throws IOException {
    CheckRun run = CheckRun.of(OfficeModel.class.getName(), TRACE.toString(), "office.A3",
        "office.A1");

    assertThat(run.all("axiom")).extracting(row -> row.get(0) + " " + row.get(1))
        .containsExactlyInAnyOrder("office.A1 HELD", "office.A3 NOT EXERCISED");
    assertThat(run.text()).doesNotContain("office.A2").doesNotContain("office.A4");
    assertThat(run.status()).isEqualTo(Main.NO_VIOLATION);
  }

  @Test
  void machineReportHoldsTheTextAndTheSameVerdicts() throws IOException {
    CheckRun run = run();

    assertThat(run.textLines()).containsExactlyElementsOf(run.textLinesOfRows());
    assertThat(run.values("exit status")).containsExactly(Integer.toString(run.status()));
  }

  @Test
  void traceHoldsEachFactWithItsWorldItsOrderAndItsCodeLocation() throws IOException {
    List<Matcher> facts = facts();
    Map<String, Integer> lastSequence = new LinkedHashMap<>();

    assertThat(facts).isNotEmpty();
    for (Matcher fact : facts) {
      int sequence = Integer.parseInt(fact.group(2));
      Integer last = lastSequence.put(fact.group(1), sequence);
      assertThat(sequence).as("order in world " + fact.group(1))
          .isEqualTo(last == null ? 1 : last + 1);
      // A fact of Refused is reported at the throw of book, whose location is the method.
      assertThat(fact.group(5)).as("code location of " + fact.group(3))
          .matches("io\\.proofware\\.acceptance\\.office\\.BoxOffice\\."
              + (fact.group(3).equals("Refused") ? "book" : "(<init>|issue)") + ":\\d+");
    }
    assertThat(lastSequence).hasSize(6);
  }

  @Test
  void probesAreGivenTheArgumentsAndTheResult() throws IOException {
    List<String> facts = facts().stream().map(f -> f.group(3) + "(" + f.group(4) + ")").toList();

    // Argument: the blocked seats given to the constructor.
    assertThat(facts).contains("Blocked(\"A1\")");
    // Result: the ticket issue returns, with its seat and guest.
    assertThat(facts).anySatisfy(fact -> assertThat(fact).matches(
        "seatOf\\(\"Ticket#\\d+\",\"B2\"\\)"));
    assertThat(facts).anySatisfy(fact -> assertThat(fact).matches(
        "guestOf\\(\"Ticket#\\d+\",\"ann\"\\)"));
  }

  @Test
  void probeIsGivenTheReceiverOfTheCall(@TempDir Path dir)
      throws IOException, InterruptedException {
    Path trace = dir.resolve("run.jsonl");

    ChildJvm.Ended ended = ChildJvm.run(dir, List.of("-javaagent:"
        + System.getProperty("proofware.agent") + "=" + TicketBinding.class.getName() + ","
        + trace), OpeningNight.class.getName());

    assertThat(ended.status()).as(ended.err()).isZero();
    List<String> facts = facts(trace).stream().map(f -> f.group(3) + "(" + f.group(4) + ")")
        .toList();
    // The receiver of the Ticket constructor is the object issue returns: one name for both.
    assertThat(facts).containsExactly("seatOf(\"Ticket#1\",\"B2\")", "Issued(\"Ticket#1\")");
  }

  /** Returns a match per fact line of the trace of run-defect, in file order. */
  private static List<Matcher> facts() throws IOException {
    return facts(TRACE);
  }

  /** Returns a match per fact line of {@code trace}, in file order. */
  private static List<Matcher> facts(Path trace) throws IOException {
    return Files.readAllLines(trace, StandardCharsets.UTF_8).stream()
        .filter(line -> line.startsWith("{\"t\":\"fact\""))
        .map(line -> {
          Matcher matcher = FACT.matcher(line);
          assertThat(matcher.matches()).as(line).isTrue();
          return matcher;
        }).toList();
  }
}
