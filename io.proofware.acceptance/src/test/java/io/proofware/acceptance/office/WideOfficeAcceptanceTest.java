package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Main;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks {@link WideOfficeModel} (a predicate of three places, a predicate of four places and a
 * definition of three parameters) against runs of the real {@link BoxOffice}. Each test records
 * its runs in a child JVM with the agent and a binding, then runs the checker's command line on
 * the trace. No pom execution records them.
 */
class WideOfficeAcceptanceTest {
  private static final String WIDE_MODEL = WideOfficeModel.class.getName();

  @TempDir
  Path dir;

  /** Records {@code main} with {@code binding} in a child JVM and returns the trace. */
  private Path record(Class<?> binding, Class<?> main, String traceName)
      throws IOException, InterruptedException {
    Path trace = dir.resolve(traceName);
    ChildJvm.Ended ended = ChildJvm.run(dir, List.of("-javaagent:"
        + System.getProperty("proofware.agent") + "=" + binding.getName() + "," + trace),
        main.getName());
    assertThat(ended.status()).as(ended.err()).isZero();
    return trace;
  }

  private CheckRun check(Class<?> binding, Class<?> main) throws IOException, InterruptedException {
    return CheckRun.of(WIDE_MODEL, record(binding, main, "run.jsonl").toString());
  }

  /** Returns the verdict label and lines of the axiom row of {@code id}. */
  private static List<String> axiom(CheckRun run, String id) {
    List<List<String>> rows = run.all("axiom").stream().filter(row -> row.getFirst().equals(id))
        .toList();
    assertThat(rows).as("axiom rows of " + id).hasSize(1);
    return rows.getFirst().subList(1, rows.getFirst().size());
  }

  /** Asserts {@code run} reports {@code cause} and gives no verdict, in both forms. */
  private static void assertUnusable(CheckRun run, String cause) {
    assertThat(run.status()).isEqualTo(Main.UNREADABLE);
    assertThat(run.text()).isEmpty();
    assertThat(run.errors().lines().toList()).hasSize(2);
    assertThat(run.errors().lines().findFirst().orElseThrow()).isEqualTo(cause);
    assertThat(run.rows()).containsExactly(List.of("exit status", "2"),
        List.of("cause", cause));
  }

  @Test
  void threePlaceAndFourPlaceFluentsGetVerdictsOnHuntAndCleanRuns()
      throws IOException, InterruptedException {
    CheckRun hunt = check(WideOfficeBinding.class, WideHuntNightTest.class);
    CheckRun clean = check(WideOfficeBinding.class, WideCleanNightTest.class);

    assertThat(hunt.all("axiom")).extracting(row -> row.get(0) + " " + row.get(1))
        .containsExactly("wide.A1 VIOLATED", "wide.A2 VIOLATED", "wide.A3 HELD", "wide.A4 HELD");
    assertThat(hunt.status()).isEqualTo(Main.VIOLATED);
    assertThat(clean.all("axiom")).extracting(row -> row.get(0) + " " + row.get(1))
        .containsExactly("wide.A1 HELD", "wide.A2 HELD", "wide.A3 HELD", "wide.A4 HELD");
    assertThat(clean.status()).isEqualTo(Main.NO_VIOLATION);
  }

  @Test
  void axiomOverUnboundThreeParameterDefinitionDecidesVerdict()
      throws IOException, InterruptedException {
    CheckRun hunt = check(WideOfficeBinding.class, WideHuntNightTest.class);

    assertThat(axiom(hunt, "wide.A1").getFirst()).isEqualTo("VIOLATED");
    assertThat(hunt.values("bound symbol"))
        .containsExactly("Blocked", "Issued", "seatOf", "guestOf", "Sold", "IssuedTo")
        .doesNotContain("SoldTicket");
  }

  @Test
  void reportNamesTheTestThePlacesAndTheCodeLocationOfTheViolatingFact()
      throws IOException, InterruptedException {
    CheckRun hunt = check(WideOfficeBinding.class, WideHuntNightTest.class);

    for (String id : List.of("wide.A1", "wide.A2")) {
      List<String> lines = axiom(hunt, id);
      assertThat(lines.getFirst()).as(id).isEqualTo("VIOLATED");
      List<String> detail = lines.subList(1, lines.size());
      assertThat(detail.getFirst()).as(id).startsWith("in 1 of 1 worlds; first: ")
          .contains("WideHuntNightTest");
      // The places of the violating fact: the seat and the guest, by name.
      assertThat(detail).as(id).anySatisfy(line -> assertThat(line)
          .matches("t=A1\\s+s=\\d+\\s+g=ann"));
      // The facts involved, each with the code location that made it.
      assertThat(detail).as(id).anySatisfy(line -> assertThat(line)
          .startsWith("Blocked at io.proofware.acceptance.office.BoxOffice.<init>:"));
    }
    assertThat(axiom(hunt, "wide.A2")).anySatisfy(line -> assertThat(line)
        .startsWith("Sold at io.proofware.acceptance.office.BoxOffice.issue:"));
  }

  /**
   * A fixture result, not a defect of {@link BoxOffice}: {@link FaultyWideOfficeBinding} swaps the
   * guest of {@code Sold}, so {@code wide.A3} is VIOLATED on a clean run. The swapped guest shows
   * as the value of the violating assignment.
   */
  @Test
  void faultyWideBindingViolatesSoldAxiomOnCleanRun()
      throws IOException, InterruptedException {
    CheckRun faulty = check(FaultyWideOfficeBinding.class, WideCleanNightTest.class);

    List<String> lines = axiom(faulty, "wide.A3");
    assertThat(lines.getFirst()).isEqualTo("VIOLATED");
    assertThat(lines).anySatisfy(line -> assertThat(line).matches(".*\\bg=not-ann\\b.*"));
    assertThat(faulty.status()).isEqualTo(Main.VIOLATED);
  }

  @Test
  void modelApplyingThreePlacePredicateToTwoArgumentsIsRejected() throws IOException {
    assertUnusable(CheckRun.of(WrongArityOfficeModel.class.getName(),
        dir.resolve("none.jsonl").toString()),
        "proofware: the model is rejected: axiom wide.A9: Sold takes 3 arguments, found 2");
  }
}
