package io.proofware.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class AgentTest {
  @TempDir
  Path directory;

  @Test
  void unknownBindingClassStopsTheRun() {
    Path trace = directory.resolve("trace.jsonl");

    assertThatThrownBy(() -> Agent.premain("no.such.Binding," + trace, null))
        .isInstanceOf(ClassNotFoundException.class);
    assertThat(trace).doesNotExist();
  }

  @Test
  void classThatIsNoBindingStopsTheRun() {
    Path trace = directory.resolve("trace.jsonl");

    assertThatThrownBy(() -> Agent.premain("java.lang.String," + trace, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("does not implement io.proofware.Binding");
    assertThat(trace).doesNotExist();
  }

  @Test
  void missingOptionsStopTheRun() {
    assertThatThrownBy(() -> Agent.premain(null, null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("usage:");
    assertThatThrownBy(() -> Agent.premain("only.a.Binding", null))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageStartingWith("usage:");
  }
}
