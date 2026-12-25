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
- A new kind of term is a new permit of the sealed `Term` and a new case in every switch over a term, so the build fails until all close. The numeral (`Numeral`) and the successor (`Successor`) are two such kinds, not a `Const` and not a built-in function. The switches are `Model.symbolsOf` (its helper `collect`, `Model.java:244`), `Model.Scope.term` (`Model.java:359`), `Model.reach` and `Model.nesting`, which list every term kind with no default, `Text.of` (`Text.java:21`), `Checker.free` (`Checker.java:259`) and `Evaluation.value` (`Evaluation.java:228`). `Formula`, `Report`, `MachineReport`, `Worlds` and the trace classes switch over no term. Their changes are not switches: `Model.Scope.formula` allows `lt` on the numeric sort and on `State` (`Model.java:292`), `Worlds.add` and `Worlds.read` check the name of a number through `Worlds.natural`, and `Report` and `MachineReport` carry the segment. `Dsl.num` and `Dsl.succ` build the terms and `Dsl.lt` takes two terms of a sort that extends `Ordered` (`State`, `Nat`). `Model.usesNat`, `largestNumeral` and `deepestSuccessor` give the checker what it needs of the model; `Model.factSorts` gives the sort of each name of a fact, for `Worlds` and `Evaluation`.
- A throw probe is one catch-all exception handler over the whole body, emitted in `ProbeCalls.atEnd`, so it is the last row of the exception table and the method's own handlers and `finally` handlers run first. The handler stores the thrown object, runs the hook and rethrows the same reference with `athrow`; it never wraps it and never calls `addSuppressed`.
- The handler is emitted only for a method where a throw probe is registered, so a binding that uses only `onEnter` and `onReturn` keeps identical bytecode. `Instrumenter.instrument` takes this decision per method.
- In a constructor the range starts after the `super()` or `this()` call, because a handler that covers the uninitialized `this` fails verification (`VerifyError`, stack map flag `flagThisUninit`) and rejects the whole class. The start is the first `invokespecial <init>` whose receiver is `uninitializedThis`; a count of `new` instructions not yet matched by their `<init>` keeps `super(new Base())` from starting the range early (one count, not one per owner). The receiver passed to the hook is null.
- The handler has its own inner catch-all around the hook, so that a `StackOverflowError` or `OutOfMemoryError` at the hook cannot replace the original exception. The original is kept in a new local and reloaded for `athrow`.
- The handler emits a line entry with the first line of the method, so the code location of a throw fact names the probed method at that line and not the line that happens to precede the handler.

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

- The numeric segment 0..B is computed once in the `Evaluation` constructor, per world, from the names recorded in numeric places and elements, the largest numeral of the model and its deepest successor nesting. `forEach` then reads it like any other domain. A model that does not use the numeric sort computes no segment (`Evaluation.segment` is empty, the `Report` holds no segment). Cost: one list of B+1 numbers per world. The cap on B is a parameter of the code: `Checker.check(model, trace, only, cap)` takes it, and the three-argument `Checker.check`, which `Main` calls, passes `Evaluation.DEFAULT_CAP`, 1,000. It has no command-line option, no DSL declaration and no system property. A cap below 0 or above `Long.MAX_VALUE / 2` is an `IllegalArgumentException`, so that no successor in the model overflows. When B is above the cap, `Evaluation` throws a `CheckInputException` naming the world, the number B and the cap, and no verdict is given. A number is a `Long` everywhere: `Worlds.natural` has checked each name in a numeric place, `Evaluation` parses the name of such a place when it builds the segment, and `Evaluation.value` parses a function value of numeric result sort through `valueOf`, because `compare` uses `equals` and a `Long` never equals a `String`. `names` keeps the canonical decimal name of a `Long`, so a recorded fact is found by it. The deepest successor nesting follows a path through function arguments: `succ(f(succ(x)))` nests twice. It is computed in the `Model` constructor by `Model.reach`, which expands each definition applied in an axiom with each parameter at the nesting of its argument (`Step(succ(n), k)` with `k = succ(n)` nests twice) and also reads every declared definition body alone. A definition holds only definitions built before it, so the expansion is structural and ends. B is therefore never smaller than a plain count of nested `succ` and may be larger than a strict chain count.
- The unit tests of the numeric sort cover: the shape of `core.A35`, where `k+1` is not recorded and the violation lies at it, so B must include the successor nesting (`CheckerTest#unrecordedSuccessorOfTheLargestNumberIsInTheSegment`; a definition body with `succ` applied to a `succ` term, with the cap counting the larger B, `CheckerTest#successorInDefinitionBodyAppliedToSuccessorIsInTheSegment`; nesting through definitions, also one using another, `ModelTest#definitionBodiesCountTowardNestingWhenApplied`; with the nesting left out of B six `CheckerTest` cases fail, this one included); the verdict following the numbers recorded; a segment that is downward closed; a number with no facts making every predicate false; successor never 0 and injective, as separate cases; a numeral needing no fact; a comparison above B decided numerically; a missing operand, false for `lt`, `eq` and `ne`; a numeric function value and a numeric function argument; an element of the numeric sort; the cap at 1,000 allowed and 1,001 rejected, with a recorded 1,000 and one successor rejected, a model numeral above the cap, a cap given as a parameter and a cap out of range; names that are not canonical (sign, leading zero, text, empty, a space, an exponent, a non-ASCII digit, above `Long.MAX_VALUE`) in a fact place, a function value, a function argument and an element; the segment line of each world; no segment for a model with no numeric sort (`CheckerTest`). `ModelTest` covers `lt` on `State`, on the numeric sort and rejected on another sort, a number against a state rejected, a numeral or successor in a place of another sort, the reserved name, the accessors of the model and the places that are never fluents. `DslTest` covers the terms, the order on numbers and the text of a successor of a successor with each operator. `MainTest` covers the segment line and row, exit status 2 for a number above the cap and for a name that is not a natural, and no segment for a model with no numeric sort.
- The numeric tests extend `CheckerTest`, `ModelTest`, `DslTest` and `MainTest`. No `*Test` class is added to `io.proofware.check`, so `SelfCheckJudge` still finds the recorded and compiled test classes equal. The self-check judged 16 HELD then. Since 2026-12-23 it judges 17 HELD: `CheckerModel` has the symbol `Rejected` (`pw.V37`) and the axiom `pw.A20`, and `CheckerBinding` has an `onThrow` probe on `Checker.check`. The checker itself emits no new event.
- A throw is not reported when it happens before or inside `super()` or `this()`: the call has an entry and no return or throw. A call that entered before a retransform, or while the recorder was stopped, can end with no entry seen.
- In a synchronized method the throw probe runs before the monitor is released, as an `onReturn` probe does.
- The existing `enter` and `exit` hooks have no inner guard against `StackOverflowError` or `OutOfMemoryError` before `Recorder.dispatch` runs. This is outside the goal and stays.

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
  cases and still judges 16 HELD (17 since 2026-12-23). A test method name must avoid consecutive capital letters
  (checkstyle `AbbreviationAsWordInName`).
- 2026-12-21 / Code agent: The built-in numeric sort `Dsl.NAT` (marker `Nat`), the terms `Numeral` and `Successor` (`Dsl.num`, `Dsl.succ`) and `lt` on numbers. `Dsl.lt` is generic over the marker `Ordered`, which `State` and `Nat` extend. `Worlds` rejects a name in a numeric place that is not a natural number. `Evaluation` takes a cap and builds the segment of each world; `Report.segments`, a `world N: numbers 0..B in this world` line and a `segment` row of the machine report carry it. The package-private four-argument `Checker.check` takes the cap. `Model.of` rejects a sort named `Nat` and a comparison of a number with a state. There was no earlier test for `lt` on a sort other than `State`; `ModelTest#orderOnAnyOtherSortIsRejected` is new.
- 2026-12-23 / Code agent: `Probes.onThrow` and `Call.thrown()` (the three-argument `Call` constructor stays). `Instrumenter.instrument` takes the set of methods with a throw probe; only those get a whole-body handler. `Recorder.thrown` is the third entry of the recorder. `ProbeRegistry` has a `throw` moment and `throwing(className)`. `CheckerBindingTest.Registered` implements `onThrow`; `CheckerBinding` is unchanged. Handler tests load the class under a loader of their own, so the verifier runs.
- 2026-12-23 / Code agent: The self-check has the throw probe. `CheckerBindingTest` has three tests on `pw.A20` with a hand-written trace: a check that judged an axiom and then rejected its input is VIOLATED (the trace has `Rejected` twice, as the real run has, because the three-argument `Checker.check` calls the four-argument one and each is probed); a rejection with no verdict is HELD; no rejection leaves it NOT EXERCISED. Weakening the conclusion of `pw.A20` to a tautology turns the first red.
- 2026-12-24 / Code agent: A trace line that cannot be read ends the check with exit status 2, never with an uncaught exception. `TraceReader.number` throws `IllegalArgumentException` naming the key when a number does not fit an `int` (it replaced `Math.toIntExact`; `Integer.MIN_VALUE` and `Integer.MAX_VALUE` are still read), and `TraceReader.read` already wraps it as `TraceFormatException` with the line. `Json` limits nesting: `Json.DEFAULT_DEPTH` is 8, the top object is level 1, a string or a number is no level, and `Json.object(String, int)` takes another limit (below 1 is rejected). A line nested deeper than the limit is "nesting is deeper than N levels at column C", and before this limit about 10,000 `[` ended in a `StackOverflowError` and exit status 1. The limit is a constant of the reader, not a model setting; no option sets it. `TraceRoundTripTest`, `MainTest` (`#traceLineNestedTooDeepGivesExitStatusTwoAndNoStackTrace`, `#traceNumberBeyondAnIntGivesExitStatusTwoNamingTheLineAndTheKey`) cover it. Seven mutations, each turning a test red: `>` to `>=`, `<` to `<=`, no range check, no `depth--`, no check, the check in one container only (twice), and a default of 9.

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
- The same exception object, with the same stack trace and suppressed exceptions, reaches the caller of an instrumented method. Tests compare the stack trace elements and the suppressed list, not only the type.
- For a covered call, exactly one of a normal return or a throw follows its entry. A normal return records no throw fact, a throw records no return fact, and an exception caught inside the method records no throw fact.
- A probe that fails while the method ends by throwing is a recorder fault, and the original exception still reaches the caller.
- A test of the handler loads and runs the instrumented class under an application loader, so that the verifier runs. It covers a constructor (a statement before `super()`, and `super(new Base())`), a caught exception, a `finally`, nested frames, a synchronized method, and `long` and `double` parameters. It extends `InstrumenterTest#instrumentedMethodsReturnAndThrowAsBefore`, adds `InstrumenterTest#constructorThrowAfterSuperCallHasNoReceiverAndIsReportedOnce` (with `super(new Base())` and a `this(...)` call), `#constructorThrowBeforeTheSuperCallIsNotReported`, `#hookThatFailsInsideTheHandlerCannotReplaceTheOriginal` (a stub recorder whose throw entry fails), `#bindingWithNoThrowProbeGetsNoHandler` and `RecorderTest#throwFactsFollowTheEntriesInUnwindingOrderAndSeeTheThrownObject`. A wrong range start (no count of `new`) and a missing inner catch-all each make one of these fail.
