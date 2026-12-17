# io.proofware.core — implementation notes

## 1 Frameworks used

## 2 Coding patterns

## 3 Coding problems

- "TODO: The self-check's recorded run needs the packaged core JAR for `-javaagent`. It therefore
  cannot run in surefire's `test` phase; it runs after `package`."

## 4 Release notes

## 5 AI Invariants: correctness, precision, testability

- "TODO: The self-check's model class, binding, written reasons for never-true bound symbols and
  failure policy are test scope of `io.proofware.core`. Proofware's main code and JAR hold nothing
  that exists for the self-check."
- "TODO: The only JVM recorded for the self-check runs every `*Test` class in the package
  `io.proofware.check`, selected by package, not by class name. It carries exactly one agent and
  runs no test that starts a recorder."
- "TODO: In the DSL every variable carries its sort (`Var<S>` holds a `Sort<S>`), so a variable
  with no determined sort cannot occur. Building a model rejects, as input that cannot be used, a
  variable that no quantifier or `forAll` binds, one letter bound with two sorts in one axiom,
  two symbols or sorts with one identifier, two axioms with one identifier, and a null part."
- "TODO: Each rejection of a model at build time has a test that builds such a model and asserts
  the reported cause, and a `Main` test asserts exit 2 with no verdict."
