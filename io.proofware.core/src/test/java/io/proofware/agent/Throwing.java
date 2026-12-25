package io.proofware.agent;

/** A class for the instrumentation tests of a throw: each method ends in a different way. */
final class Throwing {
  /** A superclass whose constructors take an argument. */
  public static class Base {
    public Base() {}

    public Base(Object argument) {}
  }

  /** A constructor whose super call has a {@code new} among its arguments. */
  static final class Child extends Base {
    Child(boolean fail) {
      super(new Base());
      if (fail) {
        throw new IllegalStateException("after super");
      }
    }

    Child(int mode) {
      this(mode > 0);
    }
  }

  /** A constructor whose super call is preceded by a statement and an argument that throws. */
  static final class Early extends Base {
    Early(int mode) {
      super(refuse(mode));
      if (mode == 0) {
        throw new IllegalStateException("after super");
      }
    }

    private static Object refuse(int mode) {
      if (mode < 0) {
        throw new IllegalArgumentException("before super");
      }
      return mode;
    }
  }

  static int counter;

  static int boom(int value) {
    throw new IllegalStateException("boom " + value);
  }

  static int fine(int value) {
    return value + 1;
  }

  static int caught(int value) {
    try {
      return boom(value);
    } catch (IllegalStateException refused) {
      return -1;
    }
  }

  static int cleanedUp(int value) {
    try {
      return boom(value);
    } finally {
      counter++;
    }
  }

  static int replaced(int value) {
    try {
      return boom(value);
    } catch (IllegalStateException refused) {
      throw new IllegalArgumentException("replaced", refused);
    }
  }

  static synchronized double mixed(long first, double second, int third) {
    if (third > 0) {
      throw new IllegalStateException("mixed");
    }
    return first + second;
  }

  static void outer(int value) {
    inner(value);
  }

  static void inner(int value) {
    boom(value);
  }

  static int suppressing(int value) {
    int unused = value + 1;
    IllegalStateException failure = new IllegalStateException("with suppressed");
    failure.addSuppressed(new IllegalArgumentException("kept"));
    throw failure;
  }
}
