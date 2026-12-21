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
- One record per width: the DSL has `Pred0` to `Pred4`, `Func1` to `Func3` (`Const` is a function
  without arguments) and `Def0` to `Def3`. The sealed `permits` of `Predicate`, `Definition` and
  `Function` list them. `Model`, `Evaluation`, `Worlds`, `Checker`, `Text`, the trace and `Facts`
  read the places as lists. A new width needs only a record, a permit and a `Dsl` overload.
- Null-tolerant parts: the DSL records copy their lists with `Parts`, which keeps a null element.
  `Model.of` then reports "has a null part" instead of a `NullPointerException` thrown inside
  `model()`.
- Self-check binding probes by string: `CheckerBinding` names checker classes by string constants,
  so loading the binding at `premain` loads no checker class before the agent instruments it.
- Self-check failure policy: the self-check is a test of Proofware's own build, not a product use
  case. `SelfCheckPolicy.judge` runs `Main.run` on the self-check trace and reads the machine report
  that run names; it adds no exit status and no option to the checker. The build fails when the run
  names no machine report, the report cannot be read, it has a `cause` row (model or trace cannot be
  used), an axiom is not HELD (VIOLATED, NOT BOUND or NOT EXERCISED), the `result unreliable` row is
  missing, repeated or `true` (recorder fault), a bound symbol is never true without a written reason
  in `NeverTrueReasons`, or a written reason is stale (its symbol is true in some world or no longer
  bound). A written reason waives only the build failure; the checker's report still names the
  symbol. `SelfCheckJudge` applies the policy to the recorded trace in `self-check-judge`.

## 3 Coding problems

- The self-check's recorded run needs the packaged core JAR for `-javaagent`. It therefore cannot run
  in surefire's `test` phase; it runs after `package`. Status: by design.
- Failsafe merges an execution's results into an existing summary file, including one an earlier
  build left. The self-check's trace and summary files carry `maven.build.timestamp` in their names,
  so a stale trace is never judged and a stale summary never merged. `io.proofware.acceptance/pom.xml`
  names each recording's trace and every failsafe summary the same way. Status: solved.
- Residual coupling of the self-check to checker internals. Status: accepted, guarded.
  - `CheckerBinding` names private methods: `Checker.judge`, `Evaluation.holds`, plus `Main.run`,
    `Checker.check` and `Report.text`. It opens a world only on the six-argument `Main.run`, which
    every run passes once; it records `Exit0` to `Exit4` from its return. A rename makes `CheckerBindingTest#everyProbedMethodExists`
    fail, and the symbols it reported become never true or NOT BOUND, which the policy fails.
  - `Checker.judge` must have one overload: its entry probe reads argument 0 as an `Axiom`.
  - `CheckerBinding` casts the return of `Checker.check` to `Report` and of `Checker.judge` to
    `Report.Entry`, so `Report`, `Report.Entry`, its accessors, `Verdict` and `Report.neverTrue` stay
    public. Every other member of `Checker` and `Report` is package-private.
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

- The report of a violation lists only the facts an axiom reads directly. It omits those read through
  the body of a definition, because `Checker.sites` skips definitions. This is the behaviour for
  every definition. Status: accepted.
- Known limits, not covered by tests: a definition head that repeats a letter, an atom over a
  function that has no value, and `State` outside the first place. Status: accepted.

## 4 Release notes

- 2026-12-17 / Code agent: Models are Java. `io.proofware.model` (DSL and `Model`) replaces
  `io.proofware.theory`, which is deleted with its tests. `Checker.check` takes a `Model`. `Main`
  takes `<model class> <trace file> [axiom id ...]`. The NOT EVALUABLE verdict is removed. The
  self-check runs in core's build.
- 2026-12-18 / Code agent: The checker writes a machine report for every run and prints its path on
  the error stream; exit status 4 means it could not be written. The self-check model gains `Exit4`
  and pw.A19; pw.A5 and pw.A6 allow 4.
- 2026-12-18 / Code agent: The two-argument `Checker.check` is deleted. The three-argument
  `Checker.check` and `Report.entries`, `entry`, `worlds`, `faults`, `violated`, `unreliable` and
  `text` are package-private. `SelfCheckPolicy` and `VerificationRunAcceptanceTest` run `Main.run`
  and read its text output and machine report; `SelfCheckPolicy.judge` takes a model class name.
- 2026-12-20 / Code agent: `Pred3`, `Pred4`, `Def3` and `Func3` are added, with their `Dsl`
  overloads and permits. New tests: `DslTest#widerSymbolsListTheirSortsAndParametersInOrder`,
  `#widerSymbolsBuildAtomsAndTermsWithArgumentsInOrder`, `#textRendersThreePlaceAtomAndThreeArgumentTerm`;
  `ModelTest#wideSymbolsHaveOneFactNamePerPlaceMinusTheStateOfFluent`,
  `#wideSymbolAppliedToWrongArgumentsIsRejected`, `#nullInTheLastNewPlaceOfWideSymbolIsRejected`,
  `#threeParameterDefinitionPassesTheScopeCheck`; `CheckerTest#threePlaceFluentVerdictDependsOnItsThirdPlace`,
  `#fourPlacePredicateVerdictDependsOnItsFourthPlace`,
  `#threeArgumentFunctionGivesItsValueFromItsThreeArguments`,
  `#missingThreeArgumentFunctionValueMakesEqAndNeFalse`,
  `#threeParameterDefinitionIsReplacedByItsBodyInOrder`,
  `#factOfWidePredicateOrFunctionWithWrongNumberOfNamesIsRejected`,
  `#threeArgumentFunctionWithTwoValuesIsRecorderFault`. The self-check records the new `CheckerTest`
  cases and still judges 16 HELD. A test method name must avoid consecutive capital letters
  (checkstyle `AbbreviationAsWordInName`).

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
- Every run of `Main.run` writes one machine report, a CSV file at
  `target/proofware-reports/<yyyyMMdd-HHmmssSSS>-<pid>-report.csv`, through `MachineReport`.
  `target` is resolved against the working directory of the JVM, the time is UTC and the pid is the
  JVM's process id. There is no option for another place. Earlier reports are kept. In a field, a
  comma is written `\,`, a backslash `\\`, a line feed `\n` and a carriage return `\r`.
  `MainTest#fieldsHoldingCommaBackslashAndLineBreaksReadBackUnchanged` reads them back unchanged.
- The public `Main.run(args, out, err)` calls the package-private
  `Main.run(args, out, err, base, clock, pid)`. `MainTest` calls the second one with a `@TempDir`, a
  fixed clock and a fixed pid, so it knows each file name. The tests of `io.proofware.acceptance` and
  `SelfCheckPolicy` call the public one and leave files in their module's `target`. Each reads the
  report at the path its run printed on stderr, through its module's test class `CheckRun`. The two
  copies decode the machine report with the same code, because no test code is shared between
  modules.
- Names are unique: the pid separates JVMs, and within one JVM `MachineReport` keeps, under a lock,
  the last millisecond it used per reports directory and uses one past it when the clock has not
  moved on. The time in a name can therefore be a few milliseconds later than the clock.
  `MainTest#twoPidsInOneMillisecondGiveTwoFiles` and
  `MainTest#twoReportsInOneMillisecondAndOneDirectoryGetTwoNames` assert it.
- Partial-file guard: `MachineReport.write` writes to a temporary file in the reports directory whose
  name does not end in `-report.csv`, then moves it to its final name with `ATOMIC_MOVE`, and removes
  the temporary file when any step fails. Only after the move does `Main` print the last line on the
  error stream, `machine report: <absolute path>`. Cause lines begin with `proofware: ` or `usage: `,
  so a tool tells the path line by its prefix. When no such line is printed, the run wrote no report.
  The text report on the output stream is unchanged. `MainTest#partlyWrittenReportNeverHasReportName`
  asserts the guard.
- One method, `Main.status`, decides the exit status after the write, in the precedence
  2 > 1 > 4 > 3 > 0. A write failure (directory not creatable, write, move, a path holding a line
  break) is caught apart from the exit-2 catches, prints
  `proofware: cannot write the machine report: <cause>`, prints no path and gives
  `MACHINE_REPORT_NOT_WRITTEN` (4) unless 2 or 1 applies. The status a file states is therefore
  0, 1, 2 or 3. `MainTest`'s `unwritableMachineReport*` tests make the move fail with an earlier
  report in the directory and assert the status, no path line, no temporary file and the earlier
  report kept; `MainTest#unwritableMachineReportOfCleanRunGivesExitStatusFour` asserts it is
  byte-identical.
- Every build failure the self-check failure policy names has a test in `SelfCheckPolicyTest`:
  `violatedAxiomFailsTheBuild`, `notBoundAxiomFailsTheBuild`, `notExercisedAxiomFailsTheBuild`,
  `modelOrTraceThatCannotBeUsedFailsTheBuild`, `recorderFaultFailsTheBuild`,
  `neverTrueSymbolWithoutReasonFailsTheBuild`, `staleReasonFailsTheBuild`.
  `SelfCheckJudge#selfCheckFindsNothingThatFailsTheBuild` runs the policy on the build's own trace.
  `SelfCheckJudge#selfCheckReportSaysOnlyThatNoViolationWasFoundInThisTrace` asserts the report of a
  self-check that fails nothing claims only that no violation was found in this trace.
  `CheckerBindingTest#everyProbedMethodExists`, `#probedClassesAreCheckerClassesOnly` and
  `#boundSymbolsAreTheDeclaredSymbolsOfTheModel` assert the binding matches the checker and the model.
  `MainCodeTest#mainCodeNamesNothingOfTheSelfCheck` asserts the main code names nothing of it.
- A HELD verdict of the self-check is additional evidence, never the proof, that the checker
  behaves as specified. A test that does not rely on the self-check confirms the checker still gives
  VIOLATED to the axiom a known defect breaks:
  `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture` in `io.proofware.acceptance`.
