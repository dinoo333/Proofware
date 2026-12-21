package io.proofware.model;

import java.util.List;
import java.util.stream.Collectors;

/** Renders a formula or a term as text, with the parentheses its structure needs. */
final class Text {
  private static final int QUANTIFIED = 0;
  private static final int IFF = 1;
  private static final int IMPLIES = 2;
  private static final int OR = 3;
  private static final int AND = 4;
  private static final int UNARY = 5;

  private Text() {}

  static String of(Formula formula) {
    return text(formula, QUANTIFIED);
  }

  static String of(Term<?> term) {
    return switch (term) {
      case null -> "null";
      case Var<?> variable -> variable.letter();
      case Const<?> constant -> constant.name();
      case Numeral numeral -> Long.toString(numeral.value());
      case Successor successor -> "succ(" + of(successor.of()) + ")";
      case AppliedFunction<?> applied -> (applied.function() == null
          ? "null" : applied.function().name()) + "(" + terms(applied.arguments()) + ")";
    };
  }

  private static String text(Formula formula, int needed) {
    String text = switch (formula) {
      case null -> "null";
      case Atom atom -> atom.arguments().isEmpty() ? name(atom)
          : name(atom) + "(" + terms(atom.arguments()) + ")";
      case Formula.Comparison comparison -> of(comparison.left()) + " "
          + (comparison.operator() == null ? "null" : comparison.operator().symbol()) + " "
          + of(comparison.right());
      case Formula.Not not -> not.body() instanceof Formula.Comparison
          ? "¬(" + text(not.body(), QUANTIFIED) + ")" : "¬" + text(not.body(), UNARY);
      case Formula.And and -> joined(and.parts(), " ∧ ", UNARY);
      case Formula.Or or -> joined(or.parts(), " ∨ ", AND);
      case Formula.Implies implies ->
          text(implies.premise(), OR) + " → " + text(implies.conclusion(), IMPLIES);
      case Formula.Iff iff -> text(iff.left(), IMPLIES) + " ↔ " + text(iff.right(), IMPLIES);
      case Formula.Quantified quantified -> (quantified.universal() ? "∀" : "∃")
          + quantified.variables().stream().map(v -> v == null ? "null" : v.letter())
              .collect(Collectors.joining(","))
          + ". " + text(quantified.body(), QUANTIFIED);
    };
    return level(formula) < needed ? "(" + text + ")" : text;
  }

  private static String name(Atom atom) {
    return atom.predicate() == null ? "null" : atom.predicate().name();
  }

  private static int level(Formula formula) {
    return switch (formula) {
      case Formula.Quantified quantified -> QUANTIFIED;
      case Formula.Iff iff -> IFF;
      case Formula.Implies implies -> IMPLIES;
      case Formula.Or or -> OR;
      case Formula.And and -> AND;
      case null, default -> UNARY;
    };
  }

  private static String joined(List<Formula> parts, String separator, int needed) {
    return parts.stream().map(part -> text(part, needed)).collect(Collectors.joining(separator));
  }

  private static String terms(List<Term<?>> terms) {
    return terms.stream().map(Text::of).collect(Collectors.joining(","));
  }
}
