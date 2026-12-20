package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Starts a verification run of {@link OpeningNight} in its own JVM, with the packaged agent on its
 * command line, as a build does.
 */
class AgentProcessAcceptanceTest {
  private static final String AGENT = System.getProperty("proofware.agent");
  private static final String TICKET = "Ticket[seat=B2, guest=ann]";

  @TempDir
  Path dir;

  private ChildJvm.Ended runWith(String binding, Path trace)
      throws IOException, InterruptedException {
    return ChildJvm.run(dir, List.of("-javaagent:" + AGENT + "=" + binding + "," + trace),
        OpeningNight.class.getName());
  }

  @Test
  void runStartsWithBindingThatCanBeLoaded() throws IOException, InterruptedException {
    Path trace = dir.resolve("run.jsonl");

    ChildJvm.Ended ended = runWith(OfficeBinding.class.getName(), trace);

    assertThat(ended.status()).as(ended.err()).isZero();
    assertThat(ended.out()).contains(TICKET);
    assertThat(trace).isRegularFile();
  }

  @Test
  void bindingThatCannotBeLoadedStopsTheRunBeforeItStarts()
      throws IOException, InterruptedException {
    Path trace = dir.resolve("run.jsonl");

    ChildJvm.Ended ended = runWith("io.proofware.acceptance.office.TheatreBinding", trace);

    assertThat(ended.status()).isNotZero();
    assertThat(ended.err()).contains("ClassNotFoundException")
        .contains("io.proofware.acceptance.office.TheatreBinding");
    assertThat(ended.out()).doesNotContain(TICKET);
    assertThat(trace).doesNotExist();
  }

  @Test
  void classThatIsNoBindingStopsTheRunBeforeItStarts() throws IOException, InterruptedException {
    Path trace = dir.resolve("run.jsonl");

    ChildJvm.Ended ended = runWith(BoxOffice.class.getName(), trace);

    assertThat(ended.status()).isNotZero();
    assertThat(ended.err()).contains(BoxOffice.class.getName() + " does not implement "
        + "io.proofware.Binding");
    assertThat(ended.out()).doesNotContain(TICKET);
    assertThat(trace).doesNotExist();
  }
}
