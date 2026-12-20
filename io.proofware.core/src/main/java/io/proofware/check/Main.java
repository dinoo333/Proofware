package io.proofware.check;

import io.proofware.model.Model;
import io.proofware.model.ModelException;
import io.proofware.trace.TraceFormatException;
import io.proofware.trace.TraceReader;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Command line of the checker.
 *
 * <p>Usage: {@code <model class> <trace file> [axiom id ...]}. The model class is named by its
 * binary name and provides {@code public static Model model()}. The report goes as text to the
 * output stream. Every run also writes it as a machine report to
 * {@code target/proofware-reports/<yyyyMMdd-HHmmssSSS>-<pid>-report.csv}, with {@code target} in
 * the working directory and the time in UTC. After the file is in place, the last line on the
 * error stream is {@code machine report: <absolute path>}.
 *
 * <p>Exit status, in this precedence: 2 when the input cannot be used; 1 when an axiom is
 * VIOLATED; 4 when the machine report could not be written; 3 when the run had a recorder fault;
 * 0 otherwise.
 */
public final class Main {

  /** No violation was found, and the run had no recorder fault. */
  public static final int NO_VIOLATION = 0;
  /** At least one axiom is VIOLATED. */
  public static final int VIOLATED = 1;
  /** The model class, its model, the trace or the axiom identifiers cannot be used. */
  public static final int UNREADABLE = 2;
  /** No axiom is VIOLATED, and the run had a recorder fault. */
  public static final int UNRELIABLE = 3;
  /** The input can be used, no axiom is VIOLATED, and the machine report could not be written. */
  public static final int MACHINE_REPORT_NOT_WRITTEN = 4;

  /** The result of the check before the machine report: a report, or the cause on exit 2. */
  private record Checked(Report report, String cause) {}

  private Main() {}

  /** Runs the checker and ends the JVM with its exit status. */
  public static void main(String[] args) {
    System.exit(run(args, System.out, System.err));
  }

  /**
   * Runs the checker: the report goes to {@code out}, a failure to {@code err}, and the machine
   * report under {@code target/proofware-reports} in the working directory.
   */
  public static int run(String[] args, PrintStream out, PrintStream err) {
    return run(args, out, err, Path.of("").toAbsolutePath(), Clock.systemUTC(),
        ProcessHandle.current().pid());
  }

  /**
   * Runs the checker and writes the machine report under {@code base/target/proofware-reports},
   * named from {@code clock} and {@code pid}.
   */
  static int run(String[] args, PrintStream out, PrintStream err, Path base, Clock clock,
      long pid) {
    Checked checked = check(args, out, err);
    List<List<String>> rows = checked.report() == null
        ? MachineReport.rows(checked.cause())
        : MachineReport.rows(checked.report(), status(checked.report(), true));
    boolean written;
    try {
      Path file = MachineReport.write(base.resolve("target").resolve("proofware-reports"), clock,
          pid, rows);
      err.println("machine report: " + file);
      written = true;
    } catch (IOException | RuntimeException failed) {
      err.println("proofware: cannot write the machine report: " + failed);
      written = false;
    }
    return checked.report() == null ? UNREADABLE : status(checked.report(), written);
  }

  /** The exit status of a check that produced {@code report}: 1 before 4 before 3 before 0. */
  private static int status(Report report, boolean written) {
    if (report.violated()) {
      return VIOLATED;
    }
    if (!written) {
      return MACHINE_REPORT_NOT_WRITTEN;
    }
    return report.unreliable() ? UNRELIABLE : NO_VIOLATION;
  }

  /** Checks the input, prints the report or the cause, and returns either. */
  private static Checked check(String[] args, PrintStream out, PrintStream err) {
    if (args.length < 2) {
      return unusable("usage: <model class> <trace file> [axiom id ...]", err);
    }
    try {
      Set<String> only = new LinkedHashSet<>(Arrays.asList(args).subList(2, args.length));
      Report report = Checker.check(model(args[0]), TraceReader.read(Path.of(args[1])), only);
      out.print(report.text());
      return new Checked(report, null);
    } catch (IOException unreadable) {
      return unusable("proofware: cannot read " + unreadable.getMessage(), err);
    } catch (TraceFormatException | CheckInputException unfit) {
      return unusable("proofware: " + unfit.getMessage(), err);
    }
  }

  private static Checked unusable(String cause, PrintStream err) {
    err.println(cause);
    return new Checked(null, cause);
  }

  /**
   * Loads the model class named {@code className} and returns the model it provides.
   *
   * @throws CheckInputException when the class cannot be loaded, has no public static
   *     {@code model()}, or its {@code model()} fails, returns null or returns no model
   */
  private static Model model(String className) {
    Method method;
    try {
      Class<?> type = Class.forName(className, true,
          Thread.currentThread().getContextClassLoader());
      method = type.getMethod("model");
    } catch (ClassNotFoundException | LinkageError unloadable) {
      throw failure("cannot load the model class " + className, unloadable);
    } catch (NoSuchMethodException missing) {
      throw new CheckInputException(className + " has no public static model() method");
    }
    if (!Modifier.isStatic(method.getModifiers())) {
      throw new CheckInputException(className + " has no public static model() method");
    }
    Object model;
    try {
      model = method.invoke(null);
    } catch (InvocationTargetException failed) {
      throw failure(className + ".model() failed", failed.getCause());
    } catch (IllegalAccessException | LinkageError inaccessible) {
      throw failure("cannot call " + className + ".model()", inaccessible);
    }
    if (model == null) {
      throw new CheckInputException(className + ".model() returned null");
    }
    if (!(model instanceof Model built)) {
      throw new CheckInputException(className + ".model() returned a "
          + model.getClass().getName() + ", not a model");
    }
    return built;
  }

  /** The cause in words: a rejected model is named as such, any other failure as it is. */
  private static CheckInputException failure(String what, Throwable cause) {
    for (Throwable at = cause; at != null; at = at.getCause()) {
      if (at instanceof ModelException rejected) {
        return new CheckInputException("the model is rejected: " + rejected.getMessage());
      }
    }
    return new CheckInputException(what + ": " + cause);
  }
}
