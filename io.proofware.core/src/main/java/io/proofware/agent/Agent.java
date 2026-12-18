package io.proofware.agent;

import io.proofware.Binding;
import java.lang.instrument.Instrumentation;
import java.nio.file.Path;

/**
 * Java agent of a verification run.
 *
 * <p>Usage: {@code -javaagent:<proofware jar>=<binding class>,<trace file>}. The binding class must
 * be on the class path of the JVM. A failure here stops the JVM before the run starts.
 */
public final class Agent {
  private static final String USAGE =
      "usage: -javaagent:<proofware jar>=<binding class>,<trace file>";

  private Agent() {}

  /** Agent entry point: loads the binding, opens the trace and instruments the bound classes. */
  public static void premain(String options, Instrumentation instrumentation) throws Exception {
    String[] parts = options == null ? new String[0] : options.split(",", 2);
    if (parts.length != 2 || parts[0].isBlank() || parts[1].isBlank()) {
      throw new IllegalArgumentException(USAGE);
    }
    ProbeRegistry registry = new ProbeRegistry();
    binding(parts[0].trim()).bind(registry);
    Recorder recorder = Recorder.start(registry, Path.of(parts[1].trim()));
    Runtime.getRuntime().addShutdownHook(new Thread(recorder::finish, "proofware-trace"));
    instrumentation.addTransformer(new ProbeTransformer(registry), true);
    for (Class<?> loaded : instrumentation.getAllLoadedClasses()) {
      if (!registry.methods(loaded.getName()).isEmpty()
          && instrumentation.isModifiableClass(loaded)) {
        instrumentation.retransformClasses(loaded);
      }
    }
  }

  private static Binding binding(String className) throws ReflectiveOperationException {
    Class<?> type = Class.forName(className, true, ClassLoader.getSystemClassLoader());
    if (!Binding.class.isAssignableFrom(type)) {
      throw new IllegalArgumentException(
          className + " does not implement " + Binding.class.getName());
    }
    return (Binding) type.getDeclaredConstructor().newInstance();
  }
}
