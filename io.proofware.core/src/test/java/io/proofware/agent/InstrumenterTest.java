package io.proofware.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.proofware.Call;
import io.proofware.trace.TraceReader;
import io.proofware.trace.TraceRecord;
import java.io.InputStream;
import java.lang.classfile.ClassFile;
import java.lang.classfile.CodeBuilder;
import java.lang.classfile.MethodModel;
import java.lang.classfile.instruction.ExceptionCatch;
import java.lang.constant.ClassDesc;
import java.lang.constant.MethodTypeDesc;
import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class InstrumenterTest {
  private static final String SAMPLE = Sample.class.getName();
  private static final String THROWING = Throwing.class.getName();
  private static final String CHILD = Throwing.Child.class.getName();
  private static final String EARLY = Throwing.Early.class.getName();

  @TempDir
  Path directory;

  private final ProbeRegistry registry = new ProbeRegistry();
  private final List<Call> entries = new ArrayList<>();
  private final List<Call> returns = new ArrayList<>();
  private final List<Call> throwns = new ArrayList<>();
  private final List<String> order = new ArrayList<>();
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
    registry.onThrow(SAMPLE, "fail", (call, facts) -> throwns.add(call));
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
    assertThat(throwns).hasSize(1);
    assertThat(throwns.get(0).thrown()).isInstanceOf(IllegalStateException.class);
    assertThat(throwns.get(0).self()).isSameAs(sample);
    assertThat(throwns.get(0).result()).isNull();
  }

  @Test
  void throwProbeSeesTheThrownObjectTheReceiverAndTheArguments() throws Exception {
    registry.onThrow(SAMPLE, "fail", (call, facts) -> throwns.add(call));
    Object sample = newSample(instrumented("fail"), "hello");

    Exception caught = catchFrom(() -> call(sample, "fail"));

    assertThat(throwns).hasSize(1);
    assertThat(throwns.get(0).thrown()).isSameAs(caught);
    assertThat(throwns.get(0).self()).isSameAs(sample);
    assertThat(throwns.get(0).args()).isEmpty();
  }

  @Test
  void throwProbeReadsLongAndDoubleArgumentsOfSynchronizedMethod() throws Exception {
    registry.onThrow(THROWING, "mixed", (call, facts) -> throwns.add(call));
    Class<?> type = instrumented(Throwing.class, "mixed");

    Exception caught = catchFrom(() -> call(type, "mixed", 5L, 2.5, 1));

    assertThat(caught).hasMessage("mixed");
    assertThat(throwns).hasSize(1);
    assertThat(throwns.get(0).args()).containsExactly(5L, 2.5, 1);
    assertThat(throwns.get(0).self()).isNull();
    assertThat(call(type, "mixed", 5L, 2.5, 0)).isEqualTo(7.5);
    assertThat(throwns).hasSize(1);
  }

  @Test
  void sameExceptionWithItsStackTraceAndSuppressedReachesTheCaller() throws Exception {
    List<StackTraceElement[]> traces = new ArrayList<>();
    List<List<Throwable>> suppressed = new ArrayList<>();
    registry.onThrow(THROWING, "suppressing", (call, facts) -> {
      throwns.add(call);
      traces.add(call.thrown().getStackTrace());
      suppressed.add(List.of(call.thrown().getSuppressed()));
    });
    Class<?> type = instrumented(Throwing.class, "suppressing");
    Exception plain = catchFrom(() -> Throwing.suppressing(1));

    Exception caught = catchFrom(() -> call(type, "suppressing", 1));

    assertThat(throwns).hasSize(1);
    assertThat(caught).isSameAs(throwns.get(0).thrown());
    assertThat(caught.getStackTrace()).isEqualTo(traces.get(0));
    assertThat(List.of(caught.getSuppressed())).isEqualTo(suppressed.get(0)).hasSize(1);
    assertThat(caught.getSuppressed()[0]).hasMessage("kept");
    assertThat(caught.getSuppressed()[0].getSuppressed()).isEmpty();
    StackTraceElement top = caught.getStackTrace()[0];
    StackTraceElement plainTop = plain.getStackTrace()[0];
    assertThat(top.getMethodName()).isEqualTo(plainTop.getMethodName());
    assertThat(top.getLineNumber()).isEqualTo(plainTop.getLineNumber());
  }

  @Test
  void exceptionCaughtInsideTheMethodRecordsNoThrowOfTheCaller() throws Exception {
    registry.onThrow(THROWING, "caught", (call, facts) -> order.add("caught"));
    registry.onThrow(THROWING, "boom", (call, facts) -> order.add("boom"));
    Class<?> type = instrumented(Throwing.class, "caught", "boom");

    assertThat(call(type, "caught", 1)).isEqualTo(-1);

    assertThat(order).containsExactly("boom");
  }

  @Test
  void normalReturnRecordsNoThrowAndThrowRecordsNoReturn() throws Exception {
    registry.onThrow(THROWING, "fine", (call, facts) -> order.add("throw fine"));
    registry.onReturn(THROWING, "fine", (call, facts) -> order.add("return fine"));
    registry.onThrow(THROWING, "boom", (call, facts) -> order.add("throw boom"));
    registry.onReturn(THROWING, "boom", (call, facts) -> order.add("return boom"));
    Class<?> type = instrumented(Throwing.class, "fine", "boom");

    assertThat(call(type, "fine", 1)).isEqualTo(2);
    catchFrom(() -> call(type, "boom", 1));

    assertThat(order).containsExactly("return fine", "throw boom");
  }

  @Test
  void nestedCallsReportInUnwindingOrderOneFactPerFrame() throws Exception {
    registry.onThrow(THROWING, "boom", (call, facts) -> order.add("boom"));
    registry.onThrow(THROWING, "inner", (call, facts) -> order.add("inner"));
    registry.onThrow(THROWING, "outer", (call, facts) -> order.add("outer"));
    Class<?> type = instrumented(Throwing.class, "boom", "inner", "outer");

    catchFrom(() -> call(type, "outer", 1));

    assertThat(order).containsExactly("boom", "inner", "outer");
  }

  @Test
  void finallyThatRethrowsAndReplacedExceptionAreEachOneThrow() throws Exception {
    registry.onThrow(THROWING, "cleanedUp", (call, facts) -> throwns.add(call));
    registry.onThrow(THROWING, "replaced", (call, facts) -> throwns.add(call));
    Class<?> type = instrumented(Throwing.class, "cleanedUp", "replaced");

    Exception cleaned = catchFrom(() -> call(type, "cleanedUp", 1));
    Exception swapped = catchFrom(() -> call(type, "replaced", 1));

    assertThat(throwns).hasSize(2);
    assertThat(throwns.get(0).thrown()).isSameAs(cleaned).isInstanceOf(IllegalStateException.class);
    assertThat(throwns.get(1).thrown()).isSameAs(swapped).isInstanceOf(
        IllegalArgumentException.class);
    assertThat(swapped.getCause()).isInstanceOf(IllegalStateException.class);
  }

  @Test
  void constructorThrowAfterSuperCallHasNoReceiverAndIsReportedOnce() throws Exception {
    registry.onEnter(CHILD, "<init>", (call, facts) -> entries.add(call));
    registry.onReturn(CHILD, "<init>", (call, facts) -> returns.add(call));
    registry.onThrow(CHILD, "<init>", (call, facts) -> throwns.add(call));
    Class<?> type = instrumented(Throwing.Child.class, "<init>");

    Exception caught = catchFrom(() -> construct(type, boolean.class, true));
    construct(type, boolean.class, false);
    Exception delegated = catchFrom(() -> construct(type, int.class, 1));

    assertThat(caught).isInstanceOf(IllegalStateException.class).hasMessage("after super");
    assertThat(delegated).hasMessage("after super");
    assertThat(throwns).hasSize(2);
    assertThat(throwns.get(0).thrown()).isSameAs(caught);
    assertThat(throwns.get(0).self()).isNull();
    assertThat(throwns.get(0).args()).containsExactly(true);
    assertThat(throwns.get(1).thrown()).isSameAs(delegated);
    assertThat(throwns.get(1).args()).containsExactly(true);
    assertThat(returns).hasSize(1);
    assertThat(entries).hasSize(4);
  }

  @Test
  void constructorThrowBeforeTheSuperCallIsNotReported() throws Exception {
    registry.onEnter(EARLY, "<init>", (call, facts) -> entries.add(call));
    registry.onThrow(EARLY, "<init>", (call, facts) -> throwns.add(call));
    Class<?> type = instrumented(Throwing.Early.class, "<init>");

    Exception before = catchFrom(() -> construct(type, int.class, -1));
    Exception after = catchFrom(() -> construct(type, int.class, 0));

    assertThat(before).isInstanceOf(IllegalArgumentException.class).hasMessage("before super");
    assertThat(after).hasMessage("after super");
    assertThat(entries).hasSize(2);
    assertThat(throwns).hasSize(1);
    assertThat(throwns.get(0).thrown()).isSameAs(after);
  }

  @Test
  void throwFactIsLocatedInTheProbedMethodAtItsFirstLine() throws Exception {
    registry.symbols("Ended");
    registry.onThrow(THROWING, "cleanedUp", (call, facts) -> {
      facts.world(call.args()[0]);
      facts.fact("Ended");
    });
    Class<?> type = instrumented(Throwing.class, "cleanedUp");
    Exception plain = catchFrom(() -> Throwing.cleanedUp(1));
    int firstLine = Arrays.stream(plain.getStackTrace())
        .filter(frame -> frame.getMethodName().equals("cleanedUp")).findFirst().orElseThrow()
        .getLineNumber();

    catchFrom(() -> call(type, "cleanedUp", 1));
    recorder.finish();

    assertThat(TraceReader.read(directory.resolve("trace.jsonl")))
        .filteredOn(TraceRecord.Fact.class::isInstance)
        .extracting(record -> ((TraceRecord.Fact) record).site())
        .containsExactly(THROWING + ".cleanedUp:" + firstLine);
  }

  @Test
  void bindingWithNoThrowProbeGetsNoHandler() throws Exception {
    registry.onEnter(THROWING, "boom", (call, facts) -> entries.add(call));
    registry.onThrow(THROWING, "inner", (call, facts) -> throwns.add(call));

    Map<String, Integer> handlers = handlers(Throwing.class, "boom", "inner", "outer");

    assertThat(handlers).containsEntry("boom", 0).containsEntry("outer", 0);
    assertThat(handlers.get("inner")).isPositive();
  }

  @Test
  void failingThrowProbeIsRecorderFaultAndOriginalReachesTheCaller() throws Exception {
    registry.onThrow(SAMPLE, "fail", (call, facts) -> {
      throw new IllegalArgumentException("broken probe");
    });
    registry.onThrow(SAMPLE, "fail", (call, facts) -> throwns.add(call));
    Object sample = newSample(instrumented("fail"), "hello");

    Exception caught = catchFrom(() -> call(sample, "fail"));
    recorder.finish();

    assertThat(caught).isInstanceOf(IllegalStateException.class).hasMessage("boom");
    assertThat(caught.getSuppressed()).isEmpty();
    assertThat(throwns).hasSize(1);
    assertThat(throwns.get(0).thrown()).isSameAs(caught);
    assertThat(TraceReader.read(directory.resolve("trace.jsonl"))).contains(
        new TraceRecord.Fault("probe failed at throw " + SAMPLE
            + " fail: java.lang.IllegalArgumentException: broken probe"));
  }

  @Test
  void hookThatFailsInsideTheHandlerCannotReplaceTheOriginal() throws Exception {
    registry.onThrow(THROWING, "boom", (call, facts) -> throwns.add(call));
    byte[] stub = ClassFile.of().build(ClassDesc.of(Recorder.class.getName()), builder -> {
      builder.withMethodBody("enter", MethodTypeDesc.ofDescriptor(
          "(Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;)V"), 0x9, CodeBuilder::return_);
      builder.withMethodBody("exit", MethodTypeDesc.ofDescriptor(
          "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;)V"), 0x9,
          CodeBuilder::return_);
      builder.withMethodBody("thrown", MethodTypeDesc.ofDescriptor(
          "(Ljava/lang/Throwable;Ljava/lang/String;Ljava/lang/Object;[Ljava/lang/Object;)V"), 0x9,
          code -> code.new_(ClassDesc.of("java.lang.StackOverflowError")).dup()
              .invokespecial(ClassDesc.of("java.lang.StackOverflowError"), "<init>",
                  MethodTypeDesc.ofDescriptor("()V"))
              .athrow());
    });
    Class<?> type = instrumented(Throwing.class, stub, "boom");

    Exception caught = catchFrom(() -> call(type, "boom", 1));

    assertThat(caught).isInstanceOf(IllegalStateException.class).hasMessage("boom 1");
    assertThat(caught.getSuppressed()).isEmpty();
    assertThat(caught.getStackTrace()[0].getMethodName()).isEqualTo("boom");
    assertThat(throwns).isEmpty();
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
    return instrumented(Sample.class, methods);
  }

  /**
   * Starts a recorder and loads a copy of {@code original} under a loader of its own, so that the
   * verifier checks the instrumented class. The methods with a throw probe get a handler.
   */
  private Class<?> instrumented(Class<?> original, String... methods) throws Exception {
    return instrumented(original, null, methods);
  }

  /** As above; a non-null {@code recorderStub} is defined, in the loader, as the recorder class. */
  private Class<?> instrumented(Class<?> original, byte[] recorderStub, String... methods)
      throws Exception {
    recorder = Recorder.start(registry, directory.resolve("trace.jsonl"));
    String name = original.getName();
    String resource = name.substring(name.lastIndexOf('.') + 1) + ".class";
    byte[] bytes;
    try (InputStream in = original.getResourceAsStream(resource)) {
      bytes = in.readAllBytes();
    }
    byte[] probed = Instrumenter.instrument(bytes, name, Set.of(methods), registry.throwing(name),
        original.getClassLoader());
    return new ClassLoader(original.getClassLoader()) {
      @Override
      protected Class<?> loadClass(String requested, boolean resolve)
          throws ClassNotFoundException {
        byte[] definition = requested.equals(name) ? probed
            : requested.equals(Recorder.class.getName()) ? recorderStub : null;
        if (definition == null) {
          return super.loadClass(requested, resolve);
        }
        synchronized (getClassLoadingLock(requested)) {
          Class<?> loaded = findLoadedClass(requested);
          return loaded != null ? loaded
              : defineClass(requested, definition, 0, definition.length);
        }
      }
    }.loadClass(name);
  }

  /** Runs the action and returns the exception it threw; fails when it threw none. */
  private static <T extends Throwable> T catchFrom(ThrowingAction action) {
    try {
      action.run();
    } catch (Throwable thrown) {
      @SuppressWarnings("unchecked")
      T result = (T) thrown;
      return result;
    }
    throw new AssertionError("nothing was thrown");
  }

  /** An action that may throw. */
  private interface ThrowingAction {
    void run() throws Exception;
  }

  private static Object construct(Class<?> type, Class<?> parameter, Object argument)
      throws Exception {
    Constructor<?> constructor = type.getDeclaredConstructor(parameter);
    constructor.setAccessible(true);
    try {
      return constructor.newInstance(argument);
    } catch (InvocationTargetException thrown) {
      if (thrown.getCause() instanceof Exception cause) {
        throw cause;
      }
      throw thrown;
    }
  }

  /** The number of exception handlers each named method of the instrumented class has. */
  private Map<String, Integer> handlers(Class<?> original, String... methods) throws Exception {
    String name = original.getName();
    byte[] bytes;
    try (InputStream in = original.getResourceAsStream(
        name.substring(name.lastIndexOf('.') + 1) + ".class")) {
      bytes = in.readAllBytes();
    }
    byte[] probed = Instrumenter.instrument(bytes, name, Set.of(methods), registry.throwing(name),
        original.getClassLoader());
    Map<String, Integer> counts = new HashMap<>();
    for (MethodModel method : ClassFile.of().parse(probed).methods()) {
      method.code().ifPresent(code -> counts.put(method.methodName().stringValue(),
          (int) code.elementList().stream().filter(ExceptionCatch.class::isInstance).count()));
    }
    return counts;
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
