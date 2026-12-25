package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Checks that the code under check behaves the same with the agent and a throw probe attached: the
 * caller of {@link BoxOffice#book} gets the failure it gets without the agent. The failure is
 * described by {@link ThrownFailureNightTest} in two child JVMs, one with no agent and one with the
 * agent and {@link OfficeBinding}, which probes the throw of {@code book}. The descriptions must be
 * equal, line by line: the class, the message, the cause, the suppressed failures and every frame
 * of the stack trace.
 */
class ThrownFailureAcceptanceTest {
  private static final String AGENT = System.getProperty("proofware.agent");

  @TempDir
  Path dir;

  private ChildJvm.Ended run(List<String> options) throws IOException, InterruptedException {
    ChildJvm.Ended ended = ChildJvm.run(dir, options, ThrownFailureNightTest.class.getName());
    assertThat(ended.status()).as(ended.err()).isZero();
    return ended;
  }

  private ChildJvm.Ended runWithTheAgent(Path trace) throws IOException, InterruptedException {
    return run(List.of("-javaagent:" + AGENT + "=" + OfficeBinding.class.getName() + "," + trace));
  }

  @Test
  void callerGetsSameFailureWithTheAgentAndThrowProbe()
      throws IOException, InterruptedException {
    ChildJvm.Ended plain = run(List.of());
    ChildJvm.Ended probed = runWithTheAgent(dir.resolve("run.jsonl"));

    assertThat(probed.out().lines().toList()).isEqualTo(plain.out().lines().toList());
    List<String> lines = probed.out().lines().toList();
    assertThat(lines.stream().filter(line -> line.startsWith("failure ")))
        .containsExactly("failure " + SeatUnavailableException.class.getName(),
            "failure " + SeatUnavailableException.class.getName(),
            "failure " + SeatUnavailableException.class.getName());
    assertThat(lines).contains("message seat A1 is not available",
        "message seat B2 is not available");
    assertThat(lines.stream().filter(line -> line.equals("suppressed 0"))).hasSize(3);
    assertThat(lines.stream().filter(line -> line.equals("cause null"))).hasSize(3);
  }

  @Test
  void stackTraceOfTheFailureStartsInBookAndHoldsNoFrameOfTheAgent()
      throws IOException, InterruptedException {
    ChildJvm.Ended probed = runWithTheAgent(dir.resolve("run.jsonl"));

    List<String> lines = probed.out().lines().toList();
    List<String> topFrames = lines.stream().filter(line -> line.startsWith("failure "))
        .map(line -> lines.get(lines.indexOf(line) + 4)).toList();
    assertThat(lines.stream().filter(line -> line.startsWith("  at "))).isNotEmpty()
        .allSatisfy(frame -> assertThat(frame).doesNotContain("proofware.agent")
            .doesNotContain("Recorder").doesNotContain("Instrumenter"));
    assertThat(lines.stream().filter(line -> line.startsWith("  at io.proofware.acceptance.office"
        + ".BoxOffice.book(BoxOffice.java:"))).hasSize(3);
    assertThat(topFrames).isNotEmpty().allSatisfy(frame -> assertThat(frame)
        .startsWith("  at io.proofware.acceptance.office.BoxOffice.book(BoxOffice.java:"));
  }

  @Test
  void theThrowsAreRecordedWhileTheCallerGetsTheSameFailures()
      throws IOException, InterruptedException {
    Path trace = dir.resolve("run.jsonl");

    runWithTheAgent(trace);

    List<String> records = Files.readAllLines(trace);
    assertThat(records.stream().filter(line -> line.contains("\"p\":\"Refused\""))).hasSize(3);
    assertThat(records).noneMatch(line -> line.contains("\"t\":\"fault\""));
  }
}
