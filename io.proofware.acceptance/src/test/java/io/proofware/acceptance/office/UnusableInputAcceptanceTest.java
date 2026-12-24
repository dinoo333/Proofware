package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Main;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs the checker on input that cannot be used: each run states the cause, in the text and in
 * the machine report, and gives no verdict.
 */
class UnusableInputAcceptanceTest {
  private static final String TRACE = System.getProperty("proofware.trace.defect");

  @TempDir
  Path dir;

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
  void modelClassThatCannotBeLoaded() throws IOException {
    CheckRun run = CheckRun.of("io.proofware.acceptance.office.TheatreModel", TRACE);

    assertUnusable(run, run.errors().lines().findFirst().orElseThrow());
    assertThat(run.values("cause").getFirst()).startsWith(
        "proofware: cannot load the model class io.proofware.acceptance.office.TheatreModel: ")
        .contains("ClassNotFoundException");
  }

  @Test
  void classThatProvidesNoModel() throws IOException {
    assertUnusable(CheckRun.of(OfficeRulesWithoutModel.class.getName(), TRACE),
        "proofware: " + OfficeRulesWithoutModel.class.getName()
            + " has no public static model() method");
  }

  @Test
  void traceThatCannotBeRead() throws IOException {
    Path missing = dir.resolve("no-run.jsonl");

    CheckRun run = CheckRun.of(OfficeModel.class.getName(), missing.toString());

    assertUnusable(run, run.errors().lines().findFirst().orElseThrow());
    assertThat(run.values("cause").getFirst()).startsWith("proofware: cannot read ")
        .contains(missing.toString());
  }

  @Test
  void malformedTrace() throws IOException {
    Path malformed = Files.writeString(dir.resolve("seats.jsonl"), "A1,B2\n",
        StandardCharsets.UTF_8);

    assertUnusable(CheckRun.of(OfficeModel.class.getName(), malformed.toString()),
        "proofware: line 1: unexpected 'A' at column 1");
  }

  @Test
  void traceNumberBeyondAnInt() throws IOException {
    Path oversized = Files.writeString(dir.resolve("oversized.jsonl"),
        "{\"t\":\"bound\",\"symbols\":[]}\n"
            + "{\"t\":\"world\",\"w\":99999999999,\"test\":\"T#t\"}\n",
        StandardCharsets.UTF_8);

    assertUnusable(CheckRun.of(OfficeModel.class.getName(), oversized.toString()),
        "proofware: line 2: \"w\" is a number that cannot be read: it does not fit in 32 bits");
  }

  @Test
  void traceLineNestedTooDeep() throws IOException {
    Path deep = Files.writeString(dir.resolve("deep.jsonl"),
        "{\"t\":\"fact\",\"w\":1,\"seq\":1,\"p\":\"x\",\"a\":" + "[".repeat(100000)
            + "],\"at\":\"x\"}\n", StandardCharsets.UTF_8);

    CheckRun run = CheckRun.of(OfficeModel.class.getName(), deep.toString());

    assertUnusable(run, run.errors().lines().findFirst().orElseThrow());
    assertThat(run.values("cause").getFirst())
        .startsWith("proofware: line 1: nesting is deeper than 8 levels at column ");
  }

  @Test
  void traceReportingSymbolTheModelDoesNotDeclare() throws IOException {
    assertUnusable(CheckRun.of(NarrowOfficeModel.class.getName(), TRACE),
        "proofware: the binding reports Cancelled, which the model does not declare");
  }

  @Test
  void axiomIdentifierTheModelDoesNotHold() throws IOException {
    assertUnusable(CheckRun.of(OfficeModel.class.getName(), TRACE, "office.A9"),
        "proofware: the model has no axiom office.A9");
  }

  @Test
  void modelWithVariableThatNoQuantifierBindsIsRejected() throws IOException {
    assertUnusable(CheckRun.of(UnboundVariableOfficeModel.class.getName(), TRACE),
        "proofware: the model is rejected: variable k is not bound by a quantifier in axiom "
            + "office.A1");
  }

  @Test
  void modelWithTwoAxiomsOfOneIdentifierIsRejected() throws IOException {
    CheckRun run = CheckRun.of(DuplicateAxiomOfficeModel.class.getName(), TRACE);

    assertUnusable(run, run.errors().lines().findFirst().orElseThrow());
    assertThat(run.values("cause").getFirst()).startsWith("proofware: the model is rejected: ")
        .contains("office.A4");
  }
}
