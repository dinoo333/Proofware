package io.proofware;

/**
 * Says which events of the code make which symbols of a model true.
 *
 * <p>A developer writes one implementation in test scope, with a public no-argument constructor.
 * The agent creates it once, when a verification run starts. A binding holds no formula: the
 * model class is the only copy of each formula.
 */
public interface Binding {

  /** Declares the bound symbols and registers the probes of this binding. */
  void bind(Probes probes);
}
