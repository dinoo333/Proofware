package io.proofware.agent;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.trace.TraceReader;
import io.proofware.trace.TraceRecord;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ProbeTransformerTest {
  private static final String SAMPLE = Sample.class.getName();
  private static final String INTERNAL_NAME = SAMPLE.replace('.', '/');

  @TempDir
  Path directory;

  private final ProbeRegistry registry = new ProbeRegistry();
  private final ProbeTransformer transformer = new ProbeTransformer(registry);
  private Recorder recorder;
  private byte[] original;

  @BeforeEach
  void startTheRecorder() throws IOException {
    recorder = Recorder.start(registry, directory.resolve("trace.jsonl"));
    try (InputStream in = Sample.class.getResourceAsStream("Sample.class")) {
      original = in.readAllBytes();
    }
  }

  @AfterEach
  void closeTheTrace() {
    recorder.finish();
  }

  private List<TraceRecord> closedTrace() throws IOException {
    recorder.finish();
    return TraceReader.read(directory.resolve("trace.jsonl"));
  }

  private byte[] transform(ClassLoader loader, byte[] bytes) {
    return transformer.transform(loader, INTERNAL_NAME, null, null, bytes);
  }

  @Test
  void boundClassIsInstrumented() throws IOException {
    registry.onEnter(SAMPLE, "greet", (call, facts) -> facts.world(call.self()));

    byte[] probed = transform(Sample.class.getClassLoader(), original);

    assertThat(probed).isNotNull().isNotEqualTo(original);
    assertThat(closedTrace()).noneMatch(TraceRecord.Fault.class::isInstance);
  }

  @Test
  void classBoundOnlyByThrowProbeIsInstrumented() throws IOException {
    registry.onThrow(SAMPLE, "fail", (call, facts) -> facts.world(call.self()));

    byte[] probed = transform(Sample.class.getClassLoader(), original);

    assertThat(probed).isNotNull().isNotEqualTo(original);
    assertThat(closedTrace()).noneMatch(TraceRecord.Fault.class::isInstance);
  }

  @Test
  void unboundClassIsLeftUnchanged() throws IOException {
    registry.onEnter("some.other.Type", "greet", (call, facts) -> facts.world(call.self()));

    assertThat(transform(Sample.class.getClassLoader(), original)).isNull();
    assertThat(transformer.transform(Sample.class.getClassLoader(), null, null, null, original))
        .isNull();
    assertThat(closedTrace()).noneMatch(TraceRecord.Fault.class::isInstance);
  }

  @Test
  void classWhoseLoaderDoesNotSeeTheRecorderIsLeftUnchangedAndReported() throws IOException {
    registry.onEnter(SAMPLE, "greet", (call, facts) -> facts.world(call.self()));
    ClassLoader isolated = new ClassLoader(null) {};

    assertThat(transform(null, original)).isNull();
    assertThat(transform(isolated, original)).isNull();

    TraceRecord.Fault fault = new TraceRecord.Fault("cannot instrument " + SAMPLE
        + ": its class loader does not see the recorder");
    assertThat(closedTrace()).containsSubsequence(fault, fault);
  }

  @Test
  void classThatCannotBeInstrumentedIsLeftUnchangedAndReported() throws IOException {
    registry.onEnter(SAMPLE, "greet", (call, facts) -> facts.world(call.self()));

    assertThat(transform(Sample.class.getClassLoader(), new byte[] {1, 2, 3})).isNull();

    assertThat(closedTrace()).anySatisfy(record -> assertThat(record)
        .isInstanceOfSatisfying(TraceRecord.Fault.class, fault -> assertThat(fault.text())
            .startsWith("cannot instrument " + SAMPLE + ": ")));
  }
}
