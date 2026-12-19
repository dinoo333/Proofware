package io.proofware.acceptance.office;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * A JVM started on the command line, as a build starts one: the java binary of this JVM, the test
 * class path, the options given and nothing else. It carries no agent unless an option names one.
 */
final class ChildJvm {
  private static final long TIMEOUT_SECONDS = 60;

  private final Process process;
  private final Path out;
  private final Path err;

  private ChildJvm(Process process, Path out, Path err) {
    this.process = process;
    this.out = out;
    this.err = err;
  }

  /**
   * The end of a child JVM.
   *
   * @param status the exit status of the process
   * @param out what it printed on stdout
   * @param err what it printed on stderr
   */
  record Ended(int status, String out, String err) {}

  /** Starts {@code mainClass} with {@code args} after {@code options} in a working directory. */
  static ChildJvm start(Path workingDirectory, List<String> options, String mainClass,
      String... args) throws IOException {
    List<String> command = new ArrayList<>();
    command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
    command.add("-cp");
    command.add(testClassPath());
    command.addAll(options);
    command.add(mainClass);
    command.addAll(List.of(args));
    Path out = Files.createTempFile("child-jvm-", ".out");
    Path err = Files.createTempFile("child-jvm-", ".err");
    Process process = new ProcessBuilder(command).directory(workingDirectory.toFile())
        .redirectOutput(out.toFile()).redirectError(err.toFile()).start();
    return new ChildJvm(process, out, err);
  }

  /** Starts the JVM and waits for its end. */
  static Ended run(Path workingDirectory, List<String> options, String mainClass,
      String... args) throws IOException, InterruptedException {
    return start(workingDirectory, options, mainClass, args).end();
  }

  /** Waits for the end of the JVM and returns its exit status and output. */
  Ended end() throws IOException, InterruptedException {
    if (!process.waitFor(TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
      process.destroyForcibly();
      throw new IllegalStateException("the child JVM did not end in " + TIMEOUT_SECONDS + " s");
    }
    try {
      return new Ended(process.exitValue(), Files.readString(out, StandardCharsets.UTF_8),
          Files.readString(err, StandardCharsets.UTF_8));
    } finally {
      Files.delete(out);
      Files.delete(err);
    }
  }

  /** The class path of the tests, as failsafe gives it; the class path of this JVM is a jar. */
  private static String testClassPath() {
    String classPath = System.getProperty("surefire.test.class.path");
    if (classPath == null || classPath.isBlank()) {
      throw new IllegalStateException("surefire.test.class.path is not set: run under failsafe");
    }
    return classPath;
  }
}
