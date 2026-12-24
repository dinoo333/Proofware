package io.proofware.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.Set;

/** Instruments each bound class as the JVM loads or retransforms it. */
final class ProbeTransformer implements ClassFileTransformer {
  private final ProbeRegistry registry;

  ProbeTransformer(ProbeRegistry registry) {
    this.registry = registry;
  }

  @Override
  public byte[] transform(ClassLoader loader, String internalName, Class<?> redefined,
      ProtectionDomain domain, byte[] bytes) {
    if (internalName == null) {
      return null;
    }
    String className = internalName.replace('/', '.');
    Set<String> methods = registry.methods(className);
    if (methods.isEmpty()) {
      return null;
    }
    if (!seesRecorder(loader)) {
      Recorder.report("cannot instrument " + className
          + ": its class loader does not see the recorder");
      return null;
    }
    try {
      return Instrumenter.instrument(bytes, className, methods,
          registry.throwing(className), loader);
    } catch (Throwable failure) {
      Recorder.report("cannot instrument " + className + ": " + failure);
      return null;
    }
  }

  /** An instrumented class calls the recorder, so its loader must resolve this very class. */
  private static boolean seesRecorder(ClassLoader loader) {
    if (loader == null) {
      return false;
    }
    try {
      return Class.forName(Recorder.class.getName(), false, loader) == Recorder.class;
    } catch (ClassNotFoundException | LinkageError unseen) {
      return false;
    }
  }
}
