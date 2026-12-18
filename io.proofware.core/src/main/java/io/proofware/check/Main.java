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
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Command line of the checker.
 *
 * <p>Usage: {@code <model class> <trace file> [axiom id ...]}. The model class is named by its
 * binary name and provides {@code public static Model model()}. Exit status: 0 when no violation
 * was found, 1 when an axiom is VIOLATED, 2 when the input cannot be used, 3 when no axiom is
 * VIOLATED and the run had a recorder fault.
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

  private Main() {}

  /** Runs the checker and ends the JVM with its exit status. */
  public static void main(String[] args) {
    System.exit(run(args, System.out, System.err));
  }

  /** Runs the checker: the report goes to {@code out}, a failure to {@code err}. */
  public static int run(String[] args, PrintStream out, PrintStream err) {
    if (args.length < 2) {
      err.println("usage: <model class> <trace file> [axiom id ...]");
      return UNREADABLE;
    }
    try {
      Set<String> only = new LinkedHashSet<>(Arrays.asList(args).subList(2, args.length));
      Report report = Checker.check(model(args[0]), TraceReader.read(Path.of(args[1])), only);
      out.print(report.text());
      if (report.violated()) {
        return VIOLATED;
      }
      return report.unreliable() ? UNRELIABLE : NO_VIOLATION;
    } catch (IOException unreadable) {
      err.println("proofware: cannot read " + unreadable.getMessage());
      return UNREADABLE;
    } catch (TraceFormatException | CheckInputException unfit) {
      err.println("proofware: " + unfit.getMessage());
      return UNREADABLE;
    }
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
