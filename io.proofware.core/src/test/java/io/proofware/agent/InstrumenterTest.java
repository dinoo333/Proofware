package io.proofware.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.proofware.Call;
import io.proofware.trace.TraceReader;
import io.proofware.trace.TraceRecord;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstrumenterTest {
  private static final String SAMPLE = Sample.class.getName();

  @TempDir
  Path directory;

  private final ProbeRegistry registry = new ProbeRegistry();
  private final List<Call> entries = new ArrayList<>();
  private final List<Call> returns = new ArrayList<>();
  private Recorder recorder;

  @AfterEach
  void closeTheTrace() {
    if (recorder != null) {
      recorder.finish();
    }
  }

  @Test
  void probeSeesReceiverArgumentsAndResult() throws Exception {
    registry.onReturn(SAMPLE, "greet", (call, facts) -> returns.add(call));
    Object sample = newSample(instrumented("greet"), "hello");

    Object result = call(sample, "greet", "bob");

    assertThat(result).isEqualTo("hello bob");
    assertThat(returns).hasSize(1);
    assertThat(returns.get(0).self()).isSameAs(sample);
    assertThat(returns.get(0).args()).containsExactly("bob");
    assertThat(returns.get(0).result()).isEqualTo("hello bob");
    assertThat(returns.get(0).<String>arg(0)).isEqualTo("bob");
  }

  @Test
  void primitiveArgumentsAndResultsAreBoxed() throws Exception {
    registry.onEnter(SAMPLE, "add", (call, facts) -> entries.add(call));
    registry.onReturn(SAMPLE, "add", (call, facts) -> returns.add(call));
    registry.onReturn(SAMPLE, "twice", (call, facts) -> returns.add(call));
    Class<?> type = instrumented("add", "twice");
    Object sample = newSample(type, "hello");

    Object sum = call(sample, "add", 1, 2L, 3.0, true);
    Object doubled = call(type, "twice", 21L);

    assertThat(sum).isEqualTo(7);
    assertThat(doubled).isEqualTo(42L);
    assertThat(entries.get(0).args()).containsExactly(1, 2L, 3.0, true);
    assertThat(entries.get(0).result()).isNull();
    assertThat(returns.get(0).args()).containsExactly(1, 2L, 3.0, true);
    assertThat(returns.get(0).result()).isEqualTo(7);
    assertThat(returns.get(1).args()).containsExactly(21L);
    assertThat(returns.get(1).result()).isEqualTo(42L);
  }

  @Test
  void constructorHasNoReceiverAtEntryAndOneAtReturn() throws Exception {
    registry.onEnter(SAMPLE, "<init>", (call, facts) -> entries.add(call));
    registry.onReturn(SAMPLE, "<init>", (call, facts) -> returns.add(call));

    Object sample = newSample(instrumented("<init>"), "hello");

    assertThat(entries).hasSize(1);
    assertThat(entries.get(0).self()).isNull();
    assertThat(entries.get(0).args()).containsExactly("hello");
    assertThat(returns).hasSize(1);
    assertThat(returns.get(0).self()).isSameAs(sample);
    assertThat(returns.get(0).result()).isNull();
  }

  @Test
  void staticMethodHasNoReceiver() throws Exception {
    registry.onEnter(SAMPLE, "twice", (call, facts) -> entries.add(call));

    call(instrumented("twice"), "twice", 4L);

    assertThat(entries).hasSize(1);
    assertThat(entries.get(0).self()).isNull();
    assertThat(entries.get(0).args()).containsExactly(4L);
  }

  @Test
  void instrumentedMethodsReturnAndThrowAsBefore() throws Exception {
    registry.onEnter(SAMPLE, "fail", (call, facts) -> entries.add(call));
    registry.onReturn(SAMPLE, "fail", (call, facts) -> returns.add(call));
    Sample plain = new Sample("hello");
    Class<?> type = instrumented("<init>", "greet", "add", "twice", "fail");
    Object sample = newSample(type, "hello");

    assertThat(call(sample, "greet", "bob")).isEqualTo(plain.greet("bob"));
    assertThat(call(sample, "add", 5, 6L, 7.9, false)).isEqualTo(plain.add(5, 6L, 7.9, false));
    assertThat(call(type, "twice", -3L)).isEqualTo(Sample.twice(-3L));
    assertThatThrownBy(() -> call(sample, "fail"))
        .isInstanceOf(IllegalStateException.class)
        .hasMessage("boom");
    assertThat(entries).hasSize(1);
    assertThat(returns).isEmpty();
  }

  @Test
  void failingProbeDoesNotDisturbTheCode() throws Exception {
    registry.onReturn(SAMPLE, "greet", (call, facts) -> {
      throw new IllegalStateException("broken probe");
    });
    registry.onReturn(SAMPLE, "greet", (call, facts) -> returns.add(call));
    Object sample = newSample(instrumented("greet"), "hello");

    Object result = call(sample, "greet", "bob");
    recorder.finish();

    assertThat(result).isEqualTo("hello bob");
    assertThat(returns).hasSize(1);
    List<TraceRecord> trace = TraceReader.read(directory.resolve("trace.jsonl"));
    assertThat(trace).contains(new TraceRecord.Fault("probe failed at return " + SAMPLE
        + " greet: java.lang.IllegalStateException: broken probe"));
    assertThat(trace.get(trace.size() - 1)).isEqualTo(new TraceRecord.End(0, 1));
  }

  /** Starts a recorder and loads a copy of {@link Sample} with the given methods probed. */
  private Class<?> instrumented(String... methods) throws Exception {
    recorder = Recorder.start(registry, directory.resolve("trace.jsonl"));
    byte[] original;
    try (InputStream in = Sample.class.getResourceAsStream("Sample.class")) {
      original = in.readAllBytes();
    }
    byte[] probed = Instrumenter.instrument(original, SAMPLE, Set.of(methods),
        Sample.class.getClassLoader());
    return new ClassLoader(Sample.class.getClassLoader()) {
      @Override
      protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (!name.equals(SAMPLE)) {
          return super.loadClass(name, resolve);
        }
        synchronized (getClassLoadingLock(name)) {
          Class<?> loaded = findLoadedClass(name);
          return loaded != null ? loaded : defineClass(name, probed, 0, probed.length);
        }
      }
    }.loadClass(SAMPLE);
  }

  private static Object newSample(Class<?> type, String greeting) throws Exception {
    Constructor<?> constructor = type.getDeclaredConstructor(String.class);
    constructor.setAccessible(true);
    return constructor.newInstance(greeting);
  }

  /** Calls the method of that name on an instance, or on a class when it is static. */
  private static Object call(Object target, String name, Object... arguments) throws Exception {
    Class<?> type = target instanceof Class<?> ? (Class<?>) target : target.getClass();
    for (Method method : type.getDeclaredMethods()) {
      if (method.getName().equals(name)) {
        method.setAccessible(true);
        try {
          return method.invoke(target instanceof Class<?> ? null : target, arguments);
        } catch (InvocationTargetException thrown) {
          if (thrown.getCause() instanceof Exception cause) {
            throw cause;
          }
          throw thrown;
        }
      }
    }
    throw new NoSuchMethodException(name);
  }
}
