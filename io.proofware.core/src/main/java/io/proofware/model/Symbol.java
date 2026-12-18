package io.proofware.model;

/** A symbol of the signature: a predicate or a function. A binding reports symbols by name. */
public sealed interface Symbol extends Declaration permits Predicate, Function {}
