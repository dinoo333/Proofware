# Proofware — Business Use Cases

Structure per business use case: **Role → Business Use Case (+ Value, linked to
`architecture.md`) → Acceptance Criteria → Sequence Diagram → Code → Existing test coverage.**

A system use case is described once, in [`architecture.md`](architecture.md). This file points at it and
never restates it. Terms are defined in [`domain_spec.md`](domain_spec.md).

---

## As a Developer

### Bind the symbols of a model to events of the code

**Value:** so that a model judges the code as it is: no statement is added to the code under check,
and no formula is copied out of the model.

**System use cases:** [Record a Verification Run](architecture.md#use-case-record-a-verification-run).

**Acceptance criteria:**
- Given a binding names a method of a class, when that method is entered or returns normally in a
  verification run, then the binding's probe is given the receiver, the arguments and the result of
  the call.
- Given a probe reports a fact, when the run is recorded, then the trace holds the fact with its world,
  its order in that world and the code location of the call.
- Given a class the binding names, when it runs in a verification run, then each call returns or throws
  what it would in a normal run.
- Given a probe fails, or reports a symbol the binding did not declare, when the run goes on, then the
  code under check is not disturbed and the failure is recorded as a recorder fault.
- Given the binding cannot be loaded, when a verification run is started, then the run does not start.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.Binding`, `io.proofware.Probes`, `io.proofware.Probe`, `io.proofware.Call` and
`io.proofware.Facts` (what the developer writes against); `io.proofware.agent.Agent` (loads the binding,
starts the recorder, instruments the bound classes); `io.proofware.agent.Instrumenter` (adds the entry
and return calls); `io.proofware.agent.Recorder` (runs the probes and writes the trace).

**Existing test coverage:**
- Receiver, arguments and result: `InstrumenterTest#probeSeesReceiverArgumentsAndResult`,
  `InstrumenterTest#primitiveArgumentsAndResultsAreBoxed`,
  `InstrumenterTest#constructorHasNoReceiverAtEntryAndOneAtReturn`,
  `InstrumenterTest#staticMethodHasNoReceiver`.
- World, order and code location: `RecorderTest#factCarriesItsWorldItsOrderAndItsCodeLocation`;
  `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture` asserts that the location is the
  bound method.
- Returns and throws as in a normal run: `InstrumenterTest#instrumentedMethodsReturnAndThrowAsBefore`;
  `BoxOfficeTest`, whose assertions pass while the agent is attached.
- Probe failure and undeclared symbol: `InstrumenterTest#failingProbeDoesNotDisturbTheCode`,
  `RecorderTest#undeclaredSymbolIsRecordedAsFault`.
- Binding that cannot be loaded: `AgentTest#unknownBindingClassStopsTheRun`,
  `AgentTest#classThatIsNoBindingStopsTheRun`.

### Check a verification run against the model

**Value:** so that the tests a project already has become checks of its model, and a disagreement
between the model and the code fails the build. A build, CI or a Verifier's tool reads the result of a
check from the checker's output.

**System use cases:** [Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given a model class and the trace of a verification run, when the checker runs, then every axiom of
  the model gets exactly one verdict: VIOLATED, HELD, NOT EXERCISED or NOT BOUND. When
  the check names axiom identifiers, each named axiom gets exactly one verdict and no other axiom gets
  one.
- Given an axiom is violated, when the report is written, then it names the test that opened the world,
  the values of one violating assignment and the code location of each fact involved.
- Given an axiom is violated, when the checker ends, then it signals failure to the build.
- Given the input of the check cannot be used, such as a model class that cannot be loaded or does not
  provide a model, a trace that cannot be read, a trace that reports a symbol the model does not declare,
  or an axiom identifier the model does not hold, when the checker runs, then it reports the cause and gives no verdict.
- Given a model the checker cannot evaluate, such as one with a variable that no quantifier binds or two
  axioms with one identifier, when the checker builds the model, then it is rejected as input that cannot be used and no verdict is given.
- Given a model class and the trace of a verification run, when the checker ends, then it writes the
  report in two forms: as text and as a machine report. The machine report holds everything the text
  holds, gives each axiom that gets a verdict the same verdict and states the outcome the checker
  signals to the build.
- Given the input of the check cannot be used, when the checker ends, then the machine report is still
  written, states the cause and the outcome the checker signals to the build, and gives no verdict.
- Given the machine report cannot be written, when the checker ends, then it reports the cause and
  signals failure to the build, even if the check found no violation. When the check found a violation,
  the checker signals the violation. When the input of the check cannot be used, the checker signals
  that. Otherwise it signals that the machine report could not be written, and the build can tell that
  signal from every other signal of the checker.
- Given a machine report left by an earlier run, or a machine report only partly written, when the
  checker ends, then no reader can take it for the result of this run.
- Given the checker wrote a machine report, when it ends, then a reader finds that machine report from
  the checker's output, even when other checks write machine reports at the same time.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.model.Model` and `io.proofware.model.Dsl` (the model and its rejections);
`io.proofware.trace.TraceReader` (reads the trace); `io.proofware.check.Checker` (gives each axiom its
verdict); `io.proofware.check.Report` (the text of the result); `io.proofware.check.Main` (loads the model
class by name; command line and exit status); `io.proofware.check.MachineReport` (the machine report).

**Existing test coverage:**
- One verdict per axiom: `CheckerTest#everyAxiomGetsExactlyOneVerdict`.
- Named axioms only: `CheckerTest#namedAxiomsGetOneVerdictEachAndNoOtherAxiomGetsOne`.
- Test, values and code locations of a violation: `CheckerTest#violationNamesTestValuesAndCodeLocations`,
  `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture`.
- Failure signalled to the build: `MainTest#violationGivesExitStatusOne`,
  `VerificationRunAcceptanceTest#checkerSignalsTheViolationToTheBuild`.
- Input that cannot be used: `MainTest#modelClassThatCannotBeLoadedGivesExitStatusTwo`,
  `MainTest#classThatProvidesNoModelGivesExitStatusTwo`, `MainTest#rejectedModelGivesExitStatusTwo`,
  `MainTest#modelUsingUndeclaredSymbolGivesExitStatusTwo`, `MainTest#malformedTraceGivesExitStatusTwo`,
  `CheckerTest#traceThatDoesNotFitTheModelIsRejected`, `MainTest#namedAxiomsOnlyAreChecked`,
  `MainTest#missingArgumentsGiveExitStatusTwo`.
- Model rejected when built: `ModelTest#variableThatNoQuantifierBindsIsRejected`,
  `ModelTest#oneLetterWithTwoSortsInOneAxiomIsRejected`,
  `ModelTest#twoDeclarationsOrAxiomsWithOneIdentifierAreRejected`,
  `ModelTest#twoSymbolsOrSortsWithOneNameAreRejected`, `ModelTest#nullPartIsRejected`,
  `ModelTest#symbolAppliedToWrongArgumentsIsRejected`, `ModelTest#symbolTheModelDoesNotDeclareIsRejected`,
  `MainTest#rejectedModelGivesExitStatusTwo`.
- Machine report with everything the text holds, the same verdicts and the outcome:
  `MainTest#machineReportOfCleanRunHoldsTheReportAndExitStatusZero`,
  `MainTest#machineReportOfViolationHoldsTheReportAndExitStatusOne`,
  `MainTest#machineReportOfRecorderFaultHoldsTheReportAndExitStatusThree`,
  `MainTest#machineReportOfAnUnclosedTraceHoldsTheReportAndExitStatusOne`,
  `MainTest#machineReportOfNamedAxiomsHoldsOnlyTheirVerdicts`,
  `MainTest#machineReportKeepsRecorderFaultsApartFromViolations`,
  `VerificationRunAcceptanceTest#checkerSignalsTheViolationToTheBuild`.
- Machine report of input that cannot be used: `MainTest#machineReportOfUnusableInputStatesTheCauseAndNoVerdict`.
- Machine report that cannot be written: `MainTest#unwritableMachineReportOfUnusableInputGivesExitStatusTwo`,
  `MainTest#unwritableMachineReportOfViolationGivesExitStatusOne`,
  `MainTest#unwritableMachineReportOfRecorderFaultGivesExitStatusFour`,
  `MainTest#unwritableMachineReportOfCleanRunGivesExitStatusFour`,
  `MainTest#workingDirectoryHoldingLineBreakGivesExitStatusFour`.
- Machine report of an earlier run or partly written: `MainTest#unwritableMachineReportOfCleanRunGivesExitStatusFour`
  (the earlier report is unchanged and no path is printed), `MainTest#partlyWrittenReportNeverHasReportName`.
- Finding this run's machine report from the checker's output: `MainTest#nameIsUtcTimeWithMillisAndPid`,
  `MainTest#twoPidsInOneMillisecondGiveTwoFiles`,
  `MainTest#twoReportsInOneMillisecondAndOneDirectoryGetTwoNames`,
  `VerificationRunAcceptanceTest#checkerSignalsTheViolationToTheBuild`.

### Ship production code that carries no part of the product

**Value:** so that adopting the product adds no cost, no dependency and no risk to the running service.

**System use cases:** [Record a Verification Run](architecture.md#use-case-record-a-verification-run).

**Acceptance criteria:**
- Given a project that uses the product, when its code under check is read, then it holds no statement
  that exists for the product.
- Given a normal run, when a bound class is loaded, then its bytecode is the bytecode the compiler
  produced.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.Probes` names a class and a method by their names, so the code under check
refers to nothing of the product. `io.proofware.acceptance/pom.xml` declares the product in test scope
only.

**Existing test coverage:** Not yet covered by a test.

### Check Proofware against its own model

**Value:** so that a change that makes Proofware's tested behaviour differ from its own model fails
Proofware's build.

**System use cases:** [Record a Verification Run](architecture.md#use-case-record-a-verification-run),
[Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given Proofware's model class provides a model of the checker's behaviour, when Proofware's build runs, then
  Proofware's checker tests are verification runs with the agent and a binding over the checker, and the
  checker built in the same build judges their traces against that model. Only runs that call the
  checker are recorded. This is the self-check.
- Given an axiom of Proofware's model is VIOLATED, when the self-check ends, then Proofware's build
  fails.
- Given an axiom of Proofware's model is NOT BOUND or NOT EXERCISED, when the self-check ends, then Proofware's build fails.
- Given Proofware's model class or a trace of the self-check cannot be used, or a trace holds a recorder
  fault, when the self-check ends, then Proofware's build fails.
- Given a bound symbol was never true in any world of the self-check and the developer has not written
  down why that symbol may stay never true, when the self-check ends, then Proofware's build fails. A
  written reason waives only the build failure; the checker's report still names the symbol.
- Given the developer has written down why a bound symbol may stay never true, and that symbol is now
  true in some world of the self-check or is no longer bound, when the self-check ends, then Proofware's
  build fails.
- Given the self-check finds nothing that fails the build, when the checker's report is written, then
  its wording follows [Hunt for a counterexample](#hunt-for-a-counterexample).
- Given Proofware's checker judges Proofware, when Proofware's build runs, then a test that asserts, and
  does not rely on the self-check, confirms that the checker still gives VIOLATED to the axiom that a
  known defect breaks.
- Given an acceptance criterion of this use case, when it is credited as met, then a test that asserts
  shows it. A HELD verdict of the self-check is additional evidence, never the proof.
- Given Proofware's main code, when it is read, then it holds no statement that exists for the
  self-check, as
  [Ship production code that carries no part of the product](#ship-production-code-that-carries-no-part-of-the-product)
  asks of every project.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.selfcheck` in the test scope of `io.proofware.core`: `CheckerModel`,
`CheckerBinding`, `NeverTrueReasons`, `SelfCheckPolicy`, `SelfCheckJudge`. The failsafe executions
`self-check-record` and `self-check-judge` in `io.proofware.core/pom.xml`. `MainCodeTest`
(`io.proofware.core/src/test/java/io/proofware/selfcheck/MainCodeTest.java`), test
`mainCodeNamesNothingOfTheSelfCheck`.

**Existing test coverage:**
- The self-check is wired: `SelfCheckJudge#traceIsTheRecordedRunOfTheCheckerTests`,
  `CheckerBindingTest#everyProbedMethodExists`, `CheckerBindingTest#probedClassesAreCheckerClassesOnly`,
  `CheckerBindingTest#boundSymbolsAreTheDeclaredSymbolsOfTheModel`.
- Verdicts and inputs that fail the build: `SelfCheckPolicyTest#violatedAxiomFailsTheBuild`,
  `SelfCheckPolicyTest#notBoundAxiomFailsTheBuild`, `SelfCheckPolicyTest#notExercisedAxiomFailsTheBuild`,
  `SelfCheckPolicyTest#modelOrTraceThatCannotBeUsedFailsTheBuild`,
  `SelfCheckPolicyTest#recorderFaultFailsTheBuild`,
  `SelfCheckPolicyTest#neverTrueSymbolWithoutReasonFailsTheBuild`,
  `SelfCheckPolicyTest#staleReasonFailsTheBuild`.
- The build runs the self-check: `SelfCheckJudge#selfCheckFindsNothingThatFailsTheBuild`.
- Known defect still VIOLATED: `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture`.
- The report of a self-check that fails nothing follows Hunt for a counterexample:
  `SelfCheckJudge#selfCheckReportSaysOnlyThatNoViolationWasFoundInThisTrace`.
- Main code holds nothing for the self-check: `MainCodeTest#mainCodeNamesNothingOfTheSelfCheck`.

---

## As a Verifier (an AI or a person)

### Hunt for a counterexample

**Value:** so that a disagreement between the model and the code is found as a run that fails, not as
an opinion from reading.

**System use cases:** [Record a Verification Run](architecture.md#use-case-record-a-verification-run),
[Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given a hunt fixture drives the code into breaking an axiom, when the run is checked, then the axiom
  is VIOLATED and the report names the fixture. The fixture needs no assertion.
- Given a check finds no violation, when the report is written, then it says that no violation was
  found in that trace. It does not say the model is proven or the code conforms.
- Given the product itself failed during the run in a way the trace shows, when the report is written,
  then the failure is listed as a recorder fault and not as a violation, and the checker signals that
  the result is unreliable.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.check.Checker`, `io.proofware.check.Report`, `io.proofware.check.Main`. The
acceptance fixture is `io.proofware.acceptance.office.BoxOffice`, whose `bookTogether` holds a defect
that no assertion covers.

**Existing test coverage:**
- Violation found by a fixture without an assertion: `BoxOfficeHuntTest#blockedSeatBookedTogether`
  drives the run; `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture` asserts the
  verdict.
- Wording of a clean result: `MainTest#cleanTraceGivesExitStatusZeroAndClaimsNoProof`.
- Recorder fault: `MainTest#recorderFaultGivesExitStatusThree`, `CheckerTest#traceThatWasNotClosedIsUnreliable`.

### Know what a run did not check

**Value:** so that a clean result is not read as wider than it is.

**System use cases:** [Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given no world made the premise of an axiom true, when the report is written, then the axiom is NOT
  EXERCISED and the report names the first part of the premise that was never met.
- Given an axiom uses a symbol the binding does not declare, when the report is written, then the axiom
  is NOT BOUND and the report lists the symbols it lacks.
- Given a bound symbol was never true in any world, when the report is written, then the report names
  that symbol.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.check.Checker`, `io.proofware.check.Report`.

**Existing test coverage:**
- NOT EXERCISED with the unmet part: `CheckerTest#unmetPremiseIsNotExercisedAndNamesTheUnmetPart`,
  `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`.
- NOT BOUND with the missing symbols: `CheckerTest#unboundSymbolIsNotBoundAndListed`,
  `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`.
- Bound symbol never true: `CheckerTest#boundSymbolThatWasNeverTrueIsNamed`,
  `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`.
