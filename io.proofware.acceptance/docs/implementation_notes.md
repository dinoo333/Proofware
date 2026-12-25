# io.proofware.acceptance — implementation notes

## 1 Frameworks used

- maven-failsafe-plugin: `pom.xml`. Three recordings run with `-javaagent:` on the packaged core JAR:
  `run-defect` (`BoxOfficeTest` and `BoxOfficeHuntTest`, `OfficeBinding`), `run-clean`
  (`BoxOfficeTest`, `OfficeBinding`) and `run-faulty` (`BoxOfficeTest`, `FaultyOfficeBinding`).
  Then `check` runs every `*AcceptanceTest` without the agent, given the three trace paths and the
  agent path as system properties. `verify` merges the four summaries.

## 2 Coding patterns

- Checker in the test JVM: `CheckRun` calls the public `Main.run` and reads the machine report at
  the path the run printed on stderr.
- Child JVM: `ChildJvm` starts `${java.home}/bin/java` with the class path failsafe gives in
  `surefire.test.class.path`, the options given and a working directory. It carries an agent only
  when an option names one. Tests use it only to observe an exit status, a working directory,
  several JVMs or the start of the agent.
- Text and machine report compared: `CheckRun#textLinesOfRows` builds the text lines from the
  machine report rows alone. A test asserts they equal the text output line for line, spaces
  collapsed.
- Failures come from real artefacts: a class name that does not exist, a class with no `model()`,
  model classes the DSL rejects, a file that is not a trace, a read-only reports directory, probes
  that throw, concurrent JVMs.
- Self-check coverage: how much of `io.proofware.selfcheck.CheckerModel` the acceptance tests
  exercise. Run from the repo root, with `<jar>` the core JAR and `<tc>` the core
  `target/test-classes`:
  1. `mvn -q -pl io.proofware.core install -DskipTests`, so `<jar>` and `<tc>` match the sources.
  2. `mvn -pl io.proofware.acceptance verify -DargLine="-javaagent:<jar>=io.proofware.selfcheck.CheckerBinding,<trace>"
     -Dmaven.test.additionalClasspath=<tc>`. Only the `check` execution takes this `argLine`; the
     three recordings keep their own.
  3. `java -cp <jar>:<tc> io.proofware.check.Main io.proofware.selfcheck.CheckerModel <trace>`, from
     a directory outside the repo: the machine report goes to `target/proofware-reports` of the
     working directory.

  Read a NOT EXERCISED axiom as "no test in the `check` JVM reaches it", not as "untested". The trace
  records only the `check` JVM; a `ChildJvm` run is not recorded. On 2026-12-19 the trace had 25
  worlds, all from `CleanAndFaultyRunAcceptanceTest`, `UnusableInputAcceptanceTest` and
  `VerificationRunAcceptanceTest`. 15 of the 16 axioms were HELD. `pw.A19` (exit status 4) was NOT
  EXERCISED; `CheckerProcessAcceptanceTest#machineReportThatCannotBeWrittenFailsTheBuild` reaches it
  in a child JVM.

## 3 Coding problems

- Acceptance criteria no acceptance test reaches without a mock or a hook. Status: accepted; the
  unit tests in `io.proofware.core` cover them.
  - A machine report only partly written: it needs the checker to stop between writing and moving
    the file. `MainTest#partlyWrittenReportNeverHasReportName` covers it.
  - Two reports in one millisecond of one JVM in one directory: the clock cannot be fixed from
    outside. `MainTest#twoReportsInOneMillisecondAndOneDirectoryGetTwoNames` covers it.
- `CheckerProcessAcceptanceTest#machineReportThatCannotBeWrittenFailsTheBuild` needs a directory the
  user cannot write. For root every directory is writable, so the test is skipped, with a reason,
  when the directory stays writable. Status: accepted.

## 4 Release notes

- 2026-12-18 / Code agent: Every testable acceptance criterion of `docs/business_use_cases.md` has
  an acceptance test. Three recordings replace the one; traces and summaries carry
  `maven.build.timestamp`. `bindingReportsOnlySymbolsTheModelDeclares` reads the `bound symbol`
  rows instead of calling the binding with a stub.
- 2026-12-19 / Code agent: `OfficeModel` has two axioms without a premise. `office.A5` is HELD in
  every recording. `office.A6` is NOT EXERCISED in every recording: `OfficeBinding` and
  `FaultyOfficeBinding` declare `requestedSeat`, but `BoxOffice` has no waiting list, so no world
  gives sort `Request` a value.
- 2026-12-19 / Code agent: `CleanAndFaultyRunAcceptanceTest` pins `office.A6` as NOT EXERCISED in
  run-clean and run-faulty. `malformedTrace` pins the full cause. The Javadoc of `OfficeModel`,
  `NarrowOfficeModel` and `FaultyOfficeBinding` names the waiting list the sample lacks, the
  symbols the narrow model leaves out, and why `requestedSeat` has no probe.
- 2026-12-19 / Code agent: Section 2 says how to measure self-check coverage and how to read the
  result.
- 2026-12-20 / Code agent: The wide fixture checks predicates of three and four places and a
  definition of three parameters. `WideOfficeModel`, `WideOfficeBinding`, `FaultyWideOfficeBinding`
  and `WrongArityOfficeModel` are the Professor's. `WideHuntNightTest` and `WideCleanNightTest` are
  mains that drive the public API of `BoxOffice`; their names end with `Test` so that the recorder
  names them as the opener of the world. `WideOfficeAcceptanceTest` records each run in a child
  JVM with the agent, not by a pom execution, and checks it with the command line of the checker.
  `threePlaceAndFourPlaceFluentsGetVerdictsOnHuntAndCleanRuns` pins the verdicts of the four axioms
  on both runs. `axiomOverUnboundThreeParameterDefinitionDecidesVerdict` shows `wide.A1`, written
  over the unbound `SoldTicket`, is VIOLATED. `reportNamesTheTestThePlacesAndTheCodeLocationOfTheViolatingFact`
  pins the opener, the seat and the guest, and the code location of `Blocked` and `Sold`.
  `faultyWideBindingViolatesSoldAxiomOnCleanRun` is a result about the fixture, not about
  `BoxOffice`. `modelApplyingThreePlacePredicateToTwoArgumentsIsRejected` pins the rejection, in
  the text and in the machine report. The two-place acceptance tests are unchanged.
- 2026-12-23 / Code agent: A throw probe is proven on the sample. `LeakyBoxOffice` issues the ticket and then throws; `RefusalNightTest` and `LeakyRefusalNightTest` are the two mains; `RefusedSeatAcceptanceTest` records each in a child JVM and expects `office.A7` HELD at `BoxOffice` and VIOLATED at `LeakyBoxOffice`. `VerificationRunAcceptanceTest` counts 8 bound symbols and 3 HELD, and expects the `Refused` fact at the method `BoxOffice.book`.
- 2026-12-24 / Code agent: `UnusableInputAcceptanceTest#traceNumberBeyondAnInt` and `#traceLineNestedTooDeep` run the checker on a trace with a world number above the `int` range and a line of 100,000 `[`: each gives exit status 2, the cause naming the line, a machine report and no verdict.

## 5 AI Invariants: correctness, precision, testability

- No test double of `Main`, the checker, the recorder, the agent or `Probes`.
- The tests use only the public `Main.run` and `Main.main`, the agent JAR on a command line, the
  binding API, the model DSL and the files a run writes. They use no core test class, no
  package-private member and no reflection.
- Each recording has its own trace; no trace serves scenarios with conflicting verdicts. The
  `check` execution carries no agent.
- Proofware is verification only; like Mockito, it is a test-scope dependency and is never added to
  production. `ProductionCodeAcceptanceTest#productionRunLoadsNoClassOfProofware` stands in for a
  production run with a JVM that runs `OpeningNight` without the agent, on the full test class path,
  and asserts with `-verbose:class` that it loads no class of Proofware.
- A probe gets the receiver: `VerificationRunAcceptanceTest#probeIsGivenTheReceiverOfTheCall`
  records `OpeningNight` with `TicketBinding` in a child JVM. The receiver of the `Ticket`
  constructor and the result of `issue` get one name.
- `CheckRun#textLinesOfRows` rebuilds every non-blank line of `Report.text`, in its order. Blank
  lines and runs of spaces are layout; both sides drop them before the comparison.
- `src/main` is the code under check. It names nothing of Proofware outside its own package
  `io.proofware.acceptance`; `ProductionCodeAcceptanceTest` asserts this on sources and class files.
