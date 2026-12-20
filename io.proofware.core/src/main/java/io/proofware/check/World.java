package io.proofware.check;

import io.proofware.trace.TraceRecord;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** One world of a trace: its facts, its elements and the test that opened it. */
final class World {

  /** Where and when a fact became true. */
  record FactAt(int sequence, String site) {}

  private final int id;
  private final Map<String, Map<List<String>, FactAt>> facts = new LinkedHashMap<>();
  private final Map<String, Set<String>> elements = new LinkedHashMap<>();
  private String test = TraceRecord.UNKNOWN_TEST;
  private int last;

  World(int id) {
    this.id = id;
  }

  int id() {
    return id;
  }

  String test() {
    return test;
  }

  /** Keeps the first test that is known. */
  void test(String name) {
    if (test.equals(TraceRecord.UNKNOWN_TEST)) {
      test = name;
    }
  }

  /** The order of the last fact of this world; 0 when it has none. */
  int last() {
    return last;
  }

  /** Adds a fact. A fact recorded twice keeps its first order and location. */
  void add(TraceRecord.Fact fact) {
    facts.computeIfAbsent(fact.symbol(), symbol -> new LinkedHashMap<>())
        .putIfAbsent(fact.names(), new FactAt(fact.sequence(), fact.site()));
    last = Math.max(last, fact.sequence());
  }

  void add(TraceRecord.Element element) {
    elements.computeIfAbsent(element.sort(), sort -> new LinkedHashSet<>()).add(element.name());
  }

  /** The recorded facts of a symbol, by the names of their arguments. */
  Map<List<String>, FactAt> facts(String symbol) {
    return facts.getOrDefault(symbol, Map.of());
  }

  Set<String> symbolsWithFacts() {
    return facts.keySet();
  }

  Map<String, Set<String>> elements() {
    return elements;
  }
}
