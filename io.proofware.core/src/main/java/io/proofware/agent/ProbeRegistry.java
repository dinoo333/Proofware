package io.proofware.agent;

import io.proofware.Probe;
import io.proofware.Probes;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** What a binding registered: its symbols and its probes. Read by any thread of the run. */
final class ProbeRegistry implements Probes {
  static final String ENTER = "enter";
  static final String RETURN = "return";
  static final String THROW = "throw";

  private final Set<String> symbols = new LinkedHashSet<>();
  private final Map<String, List<Probe>> probes = new ConcurrentHashMap<>();
  private final Map<String, Set<String>> methodsByClass = new ConcurrentHashMap<>();
  private final Map<String, Set<String>> throwingByClass = new ConcurrentHashMap<>();

  @Override
  public synchronized Probes symbols(String... names) {
    for (String name : names) {
      symbols.add(Objects.requireNonNull(name, "symbol"));
    }
    return this;
  }

  @Override
  public Probes onEnter(String className, String methodName, Probe probe) {
    return add(ENTER, className, methodName, probe);
  }

  @Override
  public Probes onReturn(String className, String methodName, Probe probe) {
    return add(RETURN, className, methodName, probe);
  }

  @Override
  public Probes onThrow(String className, String methodName, Probe probe) {
    add(THROW, className, methodName, probe);
    throwingByClass.computeIfAbsent(className, k -> ConcurrentHashMap.newKeySet()).add(methodName);
    return this;
  }

  private Probes add(String moment, String className, String methodName, Probe probe) {
    Objects.requireNonNull(className, "class name");
    Objects.requireNonNull(methodName, "method name");
    Objects.requireNonNull(probe, "probe");
    probes.computeIfAbsent(key(moment, className + " " + methodName),
        k -> new CopyOnWriteArrayList<>()).add(probe);
    methodsByClass.computeIfAbsent(className, k -> ConcurrentHashMap.newKeySet()).add(methodName);
    return this;
  }

  /** The declared symbols, in the order the binding declared them. */
  synchronized List<String> declaredSymbols() {
    return List.copyOf(symbols);
  }

  synchronized boolean declares(String symbol) {
    return symbols.contains(symbol);
  }

  /** The probes of one moment of one method; {@code method} is "class name, space, method name". */
  List<Probe> probes(String moment, String method) {
    return probes.getOrDefault(key(moment, method), List.of());
  }

  /** The bound method names of a class; empty when the class is not bound. */
  Set<String> methods(String className) {
    return methodsByClass.getOrDefault(className, Set.of());
  }

  /** The bound method names of a class that have a throw probe; empty when there is none. */
  Set<String> throwing(String className) {
    return throwingByClass.getOrDefault(className, Set.of());
  }

  private static String key(String moment, String method) {
    return moment + " " + method;
  }
}
