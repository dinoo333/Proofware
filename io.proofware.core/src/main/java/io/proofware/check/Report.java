package io.proofware.check;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * What a check found: one entry per axiom, and what the trace says about the run itself.
 *
 * <p>A report never says that a statement is proven or that the code conforms.
 */
public final class Report {
  private static final int VERDICT_WIDTH = 15;

  private final List<Entry> entries;
  private final int worlds;
  private final int dropped;
  private final int probeFailures;
  private final boolean closed;
  private final List<String> faults;
  private final List<String> bound;
  private final List<String> neverTrue;

  /**
   * The result for one axiom.
   *
   * @param id the identifier of the axiom
   * @param verdict its verdict
   * @param lines the detail: the reason, or for a violation the test, the values and the code
   *     location of each fact involved
   */
  public record Entry(String id, Verdict verdict, List<String> lines) {}

  Report(List<Entry> entries, Worlds trace, List<String> neverTrue) {
    this.entries = List.copyOf(entries);
    this.worlds = trace.all().size();
    this.dropped = trace.dropped();
    this.probeFailures = trace.probeFailures();
    this.closed = trace.closed();
    this.faults = List.copyOf(trace.faults());
    this.bound = trace.bound();
    this.neverTrue = List.copyOf(neverTrue);
  }

  /** Returns the entries, in the order of the axioms of the model. */
  public List<Entry> entries() {
    return entries;
  }

  /**
   * Returns the entry of one axiom.
   *
   * @throws NoSuchElementException when the report has no entry for {@code id}
   */
  public Entry entry(String id) {
    return entries.stream().filter(entry -> entry.id().equals(id)).findFirst()
        .orElseThrow(() -> new NoSuchElementException("no entry for " + id));
  }

  /** Returns the number of worlds the trace holds. */
  public int worlds() {
    return worlds;
  }

  /** Returns the recorder faults the trace lists. */
  public List<String> faults() {
    return faults;
  }

  /** Returns true when the trace was closed. */
  boolean closed() {
    return closed;
  }

  /** Returns the count of facts dropped outside a world. */
  int dropped() {
    return dropped;
  }

  /** Returns the count of probe failures. */
  int probeFailures() {
    return probeFailures;
  }

  /** Returns the bound symbols the trace declares. */
  List<String> bound() {
    return bound;
  }

  /** Returns the number of entries with {@code verdict}. */
  long count(Verdict verdict) {
    return entries.stream().filter(entry -> entry.verdict() == verdict).count();
  }

  /** Returns the bound symbols that no world ever made true. */
  public List<String> neverTrue() {
    return neverTrue;
  }

  /** Returns true when at least one axiom is VIOLATED. */
  public boolean violated() {
    return count(Verdict.VIOLATED) > 0;
  }

  /**
   * Returns true when the run had a recorder fault, so facts may be missing.
   *
   * <p>A recorder fault is a listed fault, a failed probe, a fact dropped outside a world, or a
   * trace that was not closed.
   */
  public boolean unreliable() {
    return !closed || dropped > 0 || probeFailures > 0 || !faults.isEmpty();
  }

  /** Returns the report as text. */
  public String text() {
    List<String> lines = new ArrayList<>();
    lines.add(closed
        ? "trace: " + worlds + " worlds, " + dropped + " facts dropped outside a world, "
            + probeFailures + " probe failures"
        : "trace: " + worlds
            + " worlds; the trace was not closed, so the run did not end normally");
    faults.forEach(fault -> lines.add("recorder fault: " + fault));
    lines.add("bound symbols: " + String.join(", ", bound));
    lines.add("bound symbols never true in any world: "
        + (neverTrue.isEmpty() ? "none" : String.join(", ", neverTrue)));
    List<String> counts = new ArrayList<>();
    for (Verdict verdict : Verdict.values()) {
      counts.add(count(verdict) + " " + verdict.label());
    }
    lines.add("verdicts: " + String.join(", ", counts));
    lines.add(violated()
        ? "result: " + count(Verdict.VIOLATED) + " violated"
        : "result: no violation found in this trace");
    if (unreliable()) {
      lines.add("result: unreliable, because the run had a recorder fault");
    }
    lines.add("");
    int idWidth = entries.stream().mapToInt(entry -> entry.id().length()).max().orElse(0) + 2;
    entries.stream().filter(entry -> entry.verdict() != Verdict.NOT_BOUND)
        .forEach(entry -> print(entry, idWidth, lines));
    lines.add("");
    entries.stream().filter(entry -> entry.verdict() == Verdict.NOT_BOUND)
        .forEach(entry -> print(entry, idWidth, lines));
    return String.join("\n", lines).stripTrailing() + "\n";
  }

  private static void print(Entry entry, int idWidth, List<String> out) {
    String head = pad(entry.id(), idWidth) + pad(entry.verdict().label(), VERDICT_WIDTH);
    for (int i = 0; i < entry.lines().size(); i++) {
      out.add((i == 0 ? head : " ".repeat(head.length())) + entry.lines().get(i));
    }
  }

  private static String pad(String text, int width) {
    return text + " ".repeat(Math.max(1, width - text.length()));
  }
}
