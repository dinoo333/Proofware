package io.proofware.acceptance.office;

import io.proofware.Facts;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * The state a binding of a box office keeps to tell that a call of {@code book} it saw enter has
 * ended, normally or by throwing. It is the pairing of an entry with its end: the entry names an
 * attempt and pushes it for the thread; each end pops it. An end with no entry on the thread is a
 * non-event: it names no attempt and reports nothing. It holds no formula.
 */
final class Attempts {
  private final AtomicInteger count = new AtomicInteger();
  private final ThreadLocal<Deque<String>> open = ThreadLocal.withInitial(ArrayDeque::new);

  /** Names the attempt that starts now and makes it the current one of this thread. */
  void enter() {
    open.get().push("attempt#" + count.incrementAndGet());
  }

  /** The current attempt of this thread, or null when none is open. */
  String current() {
    return open.get().peek();
  }

  /** Ends the current attempt of this thread and returns it, or null when none is open. */
  String end() {
    return open.get().poll();
  }

  /** Reports {@code IssuedFor(ticket, current)} when an attempt is open; else nothing. */
  void issued(Facts facts, String ticket) {
    String attempt = current();
    if (attempt != null) {
      facts.fact("IssuedFor", ticket, attempt);
    }
  }

  /** Reports {@code Refused(attempt)} for the attempt that ended by throwing, if one was seen. */
  void refused(Facts facts) {
    String attempt = end();
    if (attempt != null) {
      facts.fact("Refused", attempt);
    }
  }
}
