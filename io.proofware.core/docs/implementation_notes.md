# io.proofware.core — implementation notes

## 1 Frameworks used

- maven-failsafe-plugin: core's `pom.xml`, for the self-check. `self-check-record` runs every
  `io/proofware/check/*Test.java` with `-javaagent:` on the core JAR and
  `io.proofware.selfcheck.CheckerBinding`. `self-check-judge` runs `SelfCheckJudge` without the agent.
  `verify` fails the build on either.

## 2 Coding patterns

- Sealed model tree: `io.proofware.model` holds the only formula and term types (`Formula`, `Atom`,
  `Term` and the declaration records). `Model`, `Text`, `Checker` and `Evaluation` switch over them
  exhaustively, so a new kind of formula does not compile until every switch handles it.
- Null-tolerant parts: the DSL records copy their lists with `Parts`, which keeps a null element.
  `Model.of` then reports "has a null part" instead of a `NullPointerException` thrown inside
  `model()`.
- Self-check binding probes by string: `CheckerBinding` names checker classes by string constants,
  so loading the binding at `premain` loads no checker class before the agent instruments it.

## 3 Coding problems

- The self-check's recorded run needs the packaged core JAR for `-javaagent`. It therefore cannot run
  in surefire's `test` phase; it runs after `package`. Status: by design.
- Failsafe merges an execution's results into an existing summary file, including one an earlier
  build left. The self-check's trace and summary files carry `maven.build.timestamp` in their names,
  so a stale trace is never judged and a stale summary never merged. Status: solved in core.
  `io.proofware.acceptance/pom.xml` keeps fixed summary names, so after a failed acceptance build the
  next one fails until `clean`. Status: open.
- Residual coupling of the self-check to checker internals. Status: accepted, guarded.
  - `CheckerBinding` names private methods: `Checker.judge`, `Evaluation.holds`, plus `Main.run`,
    `Checker.check` and `Report.text`. A rename makes `CheckerBindingTest#everyProbedMethodExists`
    fail, and the symbols it reported become never true or NOT BOUND, which the policy fails.
  - `Checker.judge` must have one overload: its entry probe reads argument 0 as an `Axiom`.
  - `PremiseTrue` is the top-level `Evaluation.holds` returning true for the last premise conjunct.
    `Valued` is the top-level `Evaluation.holds` entered with the conclusion of an axiom without a
    premise. Top-level means exactly one `holds` frame on the stack. Formulas are matched by
    identity. An axiom that repeats one formula object among its last conjunct and an earlier
    conjunct can give a wrong `PremiseTrue`. No model of `io.proofware.check`'s tests does.
  - `CheckerBinding.Judged` repeats the checker's reading of an axiom (leading `∀`, premise
    conjuncts, conclusion). `HasPremise` comes from it.
  - `Checkable` uses `Model.symbolsOf`, the function `Checker.judge` uses for NOT BOUND.
  - `RecorderFaulted` is read from the trace argument: a fault line, no end line, dropped facts,
    failed probes, or a function with two values. This repeats the reading in `Worlds`.
  - `Printed` is attributed to the world current on the thread, which is the last check. A test
    that prints an earlier report after a later check would attribute it wrongly. None does.

## 4 Release notes

- 2026-12-17 / Code agent: Models are Java. `io.proofware.model` (DSL and `Model`) replaces
  `io.proofware.theory`, which is deleted with its tests. `Checker.check` takes a `Model`. `Main`
  takes `<model class> <trace file> [axiom id ...]`. The NOT EVALUABLE verdict is removed. The
  self-check runs in core's build.

## 5 AI Invariants: correctness, precision, testability

- The self-check's model class, binding, written reasons for never-true bound symbols and failure
  policy are in test scope of `io.proofware.core` (`io.proofware.selfcheck`). Proofware's main code
  and JAR hold nothing that exists for the self-check.
- The only JVM recorded for the self-check runs every `*Test` class in the package
  `io.proofware.check`, selected by package, not by class name. It carries exactly one agent and
  runs no test that starts a recorder. `SelfCheckJudge#traceIsTheRecordedRunOfTheCheckerTests`
  asserts the recorded test classes equal the compiled `*Test` classes of that package.
- In the DSL every variable carries its sort (`Var<S>` holds a `Sort<S>`), so a variable with no
  determined sort cannot occur. `Model.of` rejects, as input that cannot be used, a variable that no
  quantifier or `forAll` binds, one letter bound with two sorts in one axiom or definition, two
  declarations or axioms with one identifier, two symbols or two sorts with one name, a symbol
  the model does not declare, a symbol applied to the wrong number or sorts of arguments, and a
  null part. NOT BOUND therefore arises only from a binding that does not declare a symbol the
  model declares.
- Each rejection of a model at build time has a test in `ModelTest` that builds such a model and
  asserts the reported cause. `MainTest#rejectedModelGivesExitStatusTwo` asserts exit 2 with no
  verdict.
- `Main` reaches a model class only by name, through the context class loader. Every failure to get
  a model (class not loadable, no public static `model()`, `model()` throws, returns null or returns
  no `Model`, model rejected) is a `CheckInputException`: exit 2, cause on the error stream, nothing
  on the output stream.
- No self-check fact is read from the verdict it checks: inputs come from the arguments of
  `Checker.check`, `HasVerdict` from the return of `Checker.judge`, `PremiseTrue` and `Valued` from
  `Evaluation.holds`.
- "TODO: acceptance tests for the machine report will need to parse the written file and compare
  it, field by field, with the text `Report` of the same run (recorder faults, never-true bound
  symbols, verdict counts, one entry per axiom), for one run each with exit 0, 1 and 3 and for a
  named-axioms run. Every test that finds a file will need to assert the outcome it states equals
  the return value of `Main.run`, exit 2 included. The exit-2 tests will need to cover both catch
  blocks of `Main.run` (`IOException`; `TraceFormatException | CheckInputException`): the file
  states the cause and no verdict. The place to write the file is optional. Tests will need to
  assert that no file is written and the exit status is unchanged when no place is given, for one
  run each with exit 0, 1, 3 and 2, the usage branch for missing arguments included."
- "TODO: a run whose machine report cannot be written will need tests that it reports the cause and
  ends with the status of precedence 2 > 1 > 4 > 3 > 0: 2 when the input cannot be used, 1 with an
  axiom VIOLATED, 4 otherwise, recorder fault or not. They will need to assert a reader cannot take
  a file left by an earlier run, or a partly written file, for this run's result. `Main`'s class
  javadoc lists the exit statuses and will need 4."
