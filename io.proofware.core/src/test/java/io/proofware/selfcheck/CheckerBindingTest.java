package io.proofware.selfcheck;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.Probe;
import io.proofware.Probes;
import io.proofware.model.Definition;
import io.proofware.model.Model;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CheckerBindingTest {

  /** What the binding registers. */
  private static final class Registered implements Probes {
    private final List<String> symbols = new ArrayList<>();
    private final List<String> methods = new ArrayList<>();

    @Override
    public Probes symbols(String... names) {
      symbols.addAll(Arrays.asList(names));
      return this;
    }

    @Override
    public Probes onEnter(String className, String methodName, Probe probe) {
      methods.add(className + " " + methodName);
      return this;
    }

    @Override
    public Probes onReturn(String className, String methodName, Probe probe) {
      methods.add(className + " " + methodName);
      return this;
    }
  }

  private static Registered registered() {
    Registered registered = new Registered();
    new CheckerBinding().bind(registered);
    return registered;
  }

  @Test
  void everyProbedMethodExists() throws ClassNotFoundException {
    for (String method : registered().methods) {
      String[] parts = method.split(" ");
      Method[] declared = Class.forName(parts[0]).getDeclaredMethods();

      assertThat(declared).as(method).extracting(Method::getName).contains(parts[1]);
    }
  }

  @Test
  void probedClassesAreCheckerClassesOnly() {
    assertThat(registered().methods).allSatisfy(method ->
        assertThat(method).startsWith("io.proofware.check."));
  }

  @Test
  void boundSymbolsAreTheDeclaredSymbolsOfTheModel() {
    Model model = CheckerModel.model();
    List<String> bound = registered().symbols;

    assertThat(bound).allSatisfy(symbol -> assertThat(model.symbol(symbol)).as(symbol)
        .isNotNull().isNotInstanceOf(Definition.class));
    assertThat(model.axioms()).allSatisfy(axiom ->
        assertThat(bound).containsAll(Model.symbolsOf(axiom.formula())));
  }
}
