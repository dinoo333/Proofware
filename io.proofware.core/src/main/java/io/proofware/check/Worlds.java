package io.proofware.check;

import io.proofware.model.Definition;
import io.proofware.model.Dsl;
import io.proofware.model.Function;
import io.proofware.model.Model;
import io.proofware.model.Sort;
import io.proofware.model.Symbol;
import io.proofware.trace.TraceRecord;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A trace, read against a model: its worlds, its bound symbols and its recorder faults. */
final class Worlds {
  private final Model model;
  private final Map<Integer, World> worlds = new LinkedHashMap<>();
  private final List<String> faults = new ArrayList<>();
  private List<String> bound = List.of();
  private int dropped;
  private int probeFailures;
  private boolean closed;

  private Worlds(Model model) {
    this.model = model;
  }

  /**
   * Rebuilds the worlds of a trace.
   *
   * @throws CheckInputException when the trace does not fit the model
   */
  static Worlds load(Model model, List<TraceRecord> trace) {
    if (trace.isEmpty() || !(trace.get(0) instanceof TraceRecord.Bound)) {
      throw new CheckInputException("the trace does not start with the bound symbols");
    }
    Worlds out = new Worlds(model);
    for (TraceRecord record : trace) {
      if (out.closed) {
        break;
      }
      out.read(record);
    }
    return out;
  }

  private void read(TraceRecord record) {
    switch (record) {
      case TraceRecord.Bound symbols -> bind(symbols.symbols());
      case TraceRecord.WorldOpened opened -> world(opened.world()).test(opened.test());
      case TraceRecord.Element element -> {
        if (!model.hasSort(element.sort())) {
          throw new CheckInputException("the trace holds an element of sort " + element.sort()
              + ", which the model does not use");
        }
        if (element.sort().equals(Dsl.NAT.name())) {
          natural(element.name(), "the element of sort " + element.sort());
        }
        world(element.world()).add(element);
      }
      case TraceRecord.Fact fact -> add(fact);
      case TraceRecord.Fault fault -> faults.add(fault.text());
      case TraceRecord.End end -> {
        closed = true;
        dropped = end.dropped();
        probeFailures = end.probeFailures();
      }
    }
  }

  private void bind(List<String> symbols) {
    for (String symbol : symbols) {
      Symbol declared = model.symbol(symbol);
      if (declared instanceof Definition) {
        throw new CheckInputException("the binding reports " + symbol
            + ", which the model defines by a formula");
      }
      if (declared == null) {
        throw new CheckInputException("the binding reports " + symbol
            + ", which the model does not declare");
      }
    }
    bound = List.copyOf(symbols);
  }

  private void add(TraceRecord.Fact fact) {
    if (!bound.contains(fact.symbol())) {
      throw new CheckInputException("the trace holds a fact of " + fact.symbol()
          + ", which the binding did not declare");
    }
    int size = model.factSize(fact.symbol());
    if (fact.names().size() != size) {
      throw new CheckInputException("a fact of " + fact.symbol() + " has " + fact.names().size()
          + " names, and the model declares " + size);
    }
    List<Sort<?>> sorts = model.factSorts(fact.symbol());
    for (int i = 0; i < size; i++) {
      if (sorts.get(i).equals(Dsl.NAT)) {
        natural(fact.names().get(i), "place " + (i + 1) + " of the fact of " + fact.symbol());
      }
    }
    World world = world(fact.world());
    if (model.symbol(fact.symbol()) instanceof Function) {
      List<String> arguments = fact.names().subList(0, size - 1);
      String value = fact.names().get(size - 1);
      for (List<String> known : world.facts(fact.symbol()).keySet()) {
        if (known.subList(0, size - 1).equals(arguments) && !known.get(size - 1).equals(value)) {
          faults.add("function " + fact.symbol() + " has two values for " + arguments
              + " in world " + world.id() + ": " + known.get(size - 1) + " and " + value);
        }
      }
    }
    world.add(fact);
  }

  /**
   * Returns the number {@code name} stands for.
   *
   * @throws CheckInputException when {@code name} is not a natural number in canonical decimal
   *     form: digits only, no sign, no leading zero, and at most {@code Long.MAX_VALUE}
   */
  static long natural(String name, String where) {
    boolean canonical = !name.isEmpty() && (name.equals("0") || name.charAt(0) != '0');
    for (int i = 0; canonical && i < name.length(); i++) {
      canonical = name.charAt(i) >= '0' && name.charAt(i) <= '9';
    }
    if (canonical) {
      try {
        return Long.parseLong(name);
      } catch (NumberFormatException tooLarge) {
        canonical = false;
      }
    }
    throw new CheckInputException("the trace holds \"" + name + "\" in " + where
        + ", which is not a natural number in decimal form");
  }

  private World world(int id) {
    return worlds.computeIfAbsent(id, World::new);
  }

  Collection<World> all() {
    return worlds.values();
  }

  List<String> bound() {
    return bound;
  }

  List<String> faults() {
    return faults;
  }

  int dropped() {
    return dropped;
  }

  int probeFailures() {
    return probeFailures;
  }

  /** True when the run ended normally and closed its trace. */
  boolean closed() {
    return closed;
  }
}
