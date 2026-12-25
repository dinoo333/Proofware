package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Main;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks the axiom of {@link OfficeModel} about a refused seat against two runs that book a blocked
 * seat: the real {@link BoxOffice}, which refuses it with no ticket, and {@link LeakyBoxOffice},
 * which issues the ticket and then throws. Each test records its run in a child JVM with the agent,
 * then runs the checker's command line on the trace.
 *
 * <p>Needs from the Professor, by name: the axiom {@link #REFUSED_SEAT_HAS_NO_TICKET} in
 * {@link OfficeModel}, a symbol it reads that {@link OfficeBinding} reports with
 * {@code onThrow} on {@code book} of {@link BoxOffice}, and a binding {@link #LEAKY_BINDING} that
 * reports the same symbols for {@link LeakyBoxOffice} ({@code <init>}, {@code book},
 * {@code issue}).
 */
class RefusedSeatAcceptanceTest {
  /** The id of the axiom "a refused seat has no ticket"; to be set to the Professor's id. */
  private static final String REFUSED_SEAT_HAS_NO_TICKET = "office.A7";
  private static final String LEAKY_BINDING = "io.proofware.acceptance.office.LeakyOfficeBinding";

  @TempDir
  Path dir;

  /** Records {@code main} with the binding named {@code binding} in a child JVM. */
  private Path record(String binding, Class<?> main) throws IOException, InterruptedException {
    Path trace = dir.resolve("run.jsonl");
    ChildJvm.Ended ended = ChildJvm.run(dir, List.of("-javaagent:"
        + System.getProperty("proofware.agent") + "=" + binding + "," + trace), main.getName());
    assertThat(ended.status()).as(ended.err()).isZero();
    return trace;
  }

  private CheckRun check(String binding, Class<?> main) throws IOException, InterruptedException {
    return CheckRun.of(OfficeModel.class.getName(), record(binding, main).toString());
  }

  private static List<String> axiom(CheckRun run, String id) {
    List<List<String>> rows = run.all("axiom").stream().filter(row -> row.getFirst().equals(id))
        .toList();
    assertThat(rows).as("axiom rows of " + id).hasSize(1);
    return rows.getFirst().subList(1, rows.getFirst().size());
  }

  @Test
  void refusedSeatHasNoTicketIsHeldAtTheRealBoxOffice() throws IOException, InterruptedException {
    CheckRun run = check(OfficeBinding.class.getName(), RefusalNightTest.class);

    assertThat(axiom(run, REFUSED_SEAT_HAS_NO_TICKET).getFirst()).isEqualTo("HELD");
    assertThat(run.values("recorder fault")).isEmpty();
  }

  @Test
  void refusedSeatHasNoTicketIsViolatedWhenTheTicketIsIssuedThenTheCallThrows()
      throws IOException, InterruptedException {
    CheckRun run = check(LEAKY_BINDING, LeakyRefusalNightTest.class);

    assertThat(axiom(run, REFUSED_SEAT_HAS_NO_TICKET).getFirst()).isEqualTo("VIOLATED");
    assertThat(run.status()).isEqualTo(Main.VIOLATED);
    assertThat(run.values("recorder fault")).isEmpty();
  }
}
