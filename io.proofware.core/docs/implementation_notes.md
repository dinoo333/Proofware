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
- "TODO: every run of `Main.run` writes a machine report, a CSV file at
  `target/proofware-reports/<yyyyMMdd-HHmmssSSS>-<pid>-report.csv`. `target` is resolved against
  the working directory of the JVM, the time is UTC and the pid is the JVM's process id. There is no
  option for another place. Earlier reports are kept. In a field, a comma is written `\,`, a
  backslash `\\` and a line break as an escape. Tests will need a package-private entry with the
  base directory, the clock and the pid as parameters, so that they write into a `@TempDir` and know
  the file name. Without it, `MainTest`, `VerificationRunAcceptanceTest` and the self-check's
  recorded run each leave files in the module's `target`. A test will need to assert the name from a
  fixed clock and pid, and that two runs in one millisecond with two pids give two files."
- "TODO: after the machine report is in place under its final name, the checker prints one line on
  the error stream: `machine report: <absolute path>`. It is the last line on the error stream, so on
  exit 2 it follows the cause. Cause lines begin with `proofware: ` or `usage: ` (`Main.java` 46, 58
  and 61), so a tool tells the path line by its prefix. A tool takes that path. When no such line is
  printed, the run wrote no report. The text report on the output stream is unchanged. Tests will
  need to assert the line's form and that it is last. Tests that assert the error stream exactly will
  need the path line: `MainTest` lines 154, 227, 244 and 256, and
  `VerificationRunAcceptanceTest#checkerSignalsTheViolationToTheBuild`, which asserts it is empty."
- "TODO: acceptance tests for the machine report will need to read the file at the printed path and
  compare it, field by field, with `Report.text()` of the same run (trace closed or not, worlds,
  facts dropped, probe failures, recorder faults, bound symbols, bound symbols never true, verdict
  counts, one entry per axiom with its detail lines), for one run each with exit 0, 1 and 3 and for
  a named-axioms run. Every such test will need to assert the printed path is the one file the run
  added and the status it states equals the return value of `Main.run`. The exit-2 tests will need
  one run for each catch block of `Main.run` (`IOException`; `TraceFormatException |
  CheckInputException`) and one for missing arguments: each file states the cause, status 2 and no
  verdict. A unit test will need fields holding a comma, a backslash and a line break to read back
  unchanged."
- "TODO: partial-file guard: the writer writes to a temporary name in the same directory that does
  not end in `-report.csv`, then moves it to its final name with `ATOMIC_MOVE`. Only then is the path
  printed, so a printed path never names a partial file. The time and pid in the name keep names
  unique; the move does not, because on POSIX it can replace an existing file. Any failure around
  writing (directory not creatable, write, move) prints no path, puts the cause on the error stream
  and ends with the status of precedence 2 > 1 > 4 > 3 > 0. Tests will need one run each with input
  unusable (2), an axiom VIOLATED (1), a recorder fault (4) and a clean run (4), each with a report
  of an earlier run already in the directory. Each will need to assert that no path is printed, no
  temporary file is left and the earlier report is unchanged. `Main`'s class javadoc lists the exit
  statuses and will need 4."
