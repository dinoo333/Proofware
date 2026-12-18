package io.proofware.model;

/** A part of the signature of a model: a sort or a symbol. */
public sealed interface Declaration permits Sort, Symbol {

  /** Returns the identifier of the declaration, unique in its model. */
  String id();

  /** Returns the name the declaration is known by. */
  String name();
}
