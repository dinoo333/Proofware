package io.proofware.agent;

import io.proofware.Call;
import io.proofware.Facts;
import io.proofware.Probe;
import io.proofware.trace.TraceRecord;
import io.proofware.trace.TraceWriter;
import java.io.IOException;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Receives the calls the instrumented methods make, runs the probes and writes the trace.
 *
 * <p>Nothing is ever thrown into the code under check. A failure is written to the trace as a
 * recorder fault.
 */
public final class Recorder implements Facts {
  private static final List<String> TEST_CLASS_ENDINGS =
      List.of("Test", "Tests", "TestCase", "IT", "ITCase");
  private static volatile Recorder active;

  private final ProbeRegistry registry;
  private final TraceWriter trace;
  private final Map<Object, WorldState> worlds = new IdentityHashMap<>();
  private final Map<Object, String> objectNames = new IdentityHashMap<>();
  private final ThreadLocal<WorldState> current = new ThreadLocal<>();
  private final ThreadLocal<Boolean> busy = ThreadLocal.withInitial(() -> false);
  private final ThreadLocal<String> site = new ThreadLocal<>();
  private int dropped;
  private int probeFailures;
  private boolean closed;

  private Recorder(ProbeRegistry registry, TraceWriter trace) {
    this.registry = registry;
    this.trace = trace;
  }

  /** Opens the trace with the bound symbols and makes this recorder the one the probes reach. */
  static Recorder start(ProbeRegistry registry, Path traceFile) throws IOException {
    Recorder recorder = new Recorder(registry, new TraceWriter(traceFile));
    recorder.write(new TraceRecord.Bound(registry.declaredSymbols()));
    active = recorder;
    return recorder;
  }

  /** Called at the entry of an instrumented method. */
  public static void enter(String method, Object self, Object[] args) {
    dispatch(ProbeRegistry.ENTER, method, new Call(self, args, null));
  }

  /** Called before a normal return of an instrumented method. */
  public static void exit(Object result, String method, Object self, Object[] args) {
    dispatch(ProbeRegistry.RETURN, method, new Call(self, args, result));
  }

  /**
   * Called by the handler of an instrumented method that ends by throwing, before the same
   * exception goes on to the caller.
   */
  public static void thrown(Throwable thrown, String method, Object self, Object[] args) {
    dispatch(ProbeRegistry.THROW, method, new Call(self, args, null, thrown));
  }

  /** Writes a recorder fault to the trace of the running recorder, and to the error stream. */
  static void report(String fault) {
    System.err.println("[proofware] " + fault);
    Recorder recorder = active;
    if (recorder != null) {
      recorder.write(new TraceRecord.Fault(fault));
    }
  }

  private static void dispatch(String moment, String method, Call call) {
    Recorder recorder = active;
    if (recorder == null) {
      return;
    }
    try {
      List<Probe> probes = recorder.registry.probes(moment, method);
      if (probes.isEmpty() || recorder.busy.get()) {
        return;
      }
      recorder.busy.set(true);
      try {
        recorder.site.set(callSite());
        for (Probe probe : probes) {
          recorder.run(probe, moment + " " + method, call);
        }
      } finally {
        recorder.busy.set(false);
      }
    } catch (Throwable failure) {
      System.err.println("[proofware] the recorder failed at " + method + ": " + failure);
    }
  }

  private void run(Probe probe, String event, Call call) {
    try {
      probe.on(call, this);
    } catch (Throwable failure) {
      synchronized (this) {
        probeFailures++;
      }
      report("probe failed at " + event + ": " + failure);
    }
  }

  /** The instrumented method that called the recorder. */
  private static String callSite() {
    return StackWalker.getInstance().walk(frames -> frames
        .filter(frame -> !frame.getClassName().equals(Recorder.class.getName()))
        .findFirst()
        .map(frame -> frame.getClassName() + "." + frame.getMethodName()
            + (frame.getLineNumber() > 0 ? ":" + frame.getLineNumber() : ""))
        .orElse("?"));
  }

  /** The outermost frame of a test class on this thread, as {@code Class#method}. */
  private static Optional<String> testFrame() {
    return StackWalker.getInstance().walk(frames -> frames
        .filter(frame -> isTestClass(simpleName(frame.getClassName()))
            && !frame.getMethodName().startsWith("lambda$"))
        .reduce((nearer, outer) -> outer)
        .map(frame -> simpleName(frame.getClassName()) + "#" + frame.getMethodName()));
  }

  private static boolean isTestClass(String simpleName) {
    return TEST_CLASS_ENDINGS.stream().anyMatch(simpleName::endsWith);
  }

  private static String simpleName(String className) {
    return className.substring(className.lastIndexOf('.') + 1);
  }

  @Override
  public synchronized void world(Object key) {
    Objects.requireNonNull(key, "the key of a world");
    WorldState world = worlds.get(key);
    if (world == null) {
      world = new WorldState(worlds.size() + 1);
      worlds.put(key, world);
      label(world, true);
    } else if (!world.labelled) {
      label(world, false);
    }
    current.set(world);
  }

  private void label(WorldState world, boolean isNew) {
    Optional<String> test = testFrame();
    world.labelled = test.isPresent();
    if (isNew || test.isPresent()) {
      write(new TraceRecord.WorldOpened(world.id, test.orElse(TraceRecord.UNKNOWN_TEST)));
    }
  }

  @Override
  public synchronized void fact(String symbol, String... names) {
    if (!registry.declares(symbol)) {
      throw new IllegalArgumentException("symbol not declared by the binding: " + symbol);
    }
    for (String name : names) {
      Objects.requireNonNull(name, "a name of " + symbol);
    }
    WorldState world = current.get();
    if (world == null) {
      dropped++;
      return;
    }
    String at = site.get();
    write(new TraceRecord.Fact(world.id, ++world.sequence, symbol, List.of(names),
        at == null ? "?" : at));
  }

  @Override
  public synchronized void element(String sort, String name) {
    Objects.requireNonNull(sort, "sort");
    Objects.requireNonNull(name, "the name of an element of " + sort);
    WorldState world = current.get();
    if (world == null) {
      dropped++;
      return;
    }
    write(new TraceRecord.Element(world.id, sort, name));
  }

  @Override
  public synchronized String nameOf(Object object) {
    Objects.requireNonNull(object, "the object to name");
    return objectNames.computeIfAbsent(object,
        named -> named.getClass().getSimpleName() + "#" + (objectNames.size() + 1));
  }

  /** Closes the trace with its counts. Events after this are ignored. */
  synchronized void finish() {
    if (closed) {
      return;
    }
    write(new TraceRecord.End(dropped, probeFailures));
    closed = true;
    if (active == this) {
      active = null;
    }
    try {
      trace.close();
    } catch (IOException failure) {
      System.err.println("[proofware] cannot close the trace: " + failure);
    }
  }

  private synchronized void write(TraceRecord record) {
    if (closed) {
      return;
    }
    try {
      trace.write(record);
    } catch (IOException failure) {
      System.err.println("[proofware] cannot write the trace: " + failure);
    }
  }

  /** One world of the run: its number, the order of its last fact, whether its test is known. */
  private static final class WorldState {
    private final int id;
    private int sequence;
    private boolean labelled;

    WorldState(int id) {
      this.id = id;
    }
  }
}
