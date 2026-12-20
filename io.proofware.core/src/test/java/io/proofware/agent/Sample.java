package io.proofware.agent;

/** A class for the instrumentation tests to probe. */
final class Sample {
  private final String greeting;

  Sample(String greeting) {
    this.greeting = greeting;
  }

  String greet(String name) {
    return greeting + " " + name;
  }

  int add(int first, long second, double third, boolean fourth) {
    return first + (int) second + (int) third + (fourth ? 1 : 0);
  }

  static long twice(long value) {
    return value * 2;
  }

  void fail() {
    throw new IllegalStateException("boom");
  }
}
