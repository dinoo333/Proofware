# Proofware — Business Use Cases

Structure per business use case: **Role → Business Use Case (+ Value, linked to
`architecture.md`) → Acceptance Criteria → Sequence Diagram → Code → Existing test coverage.**

A system use case is described once, in [`architecture.md`](architecture.md). This file points at it and
never restates it. Terms are defined in [`domain_spec.md`](domain_spec.md).

An acceptance test exercises a business use case: it shows that an acceptance criterion holds.
A unit test covers the behaviour of a class and is not an acceptance test.

---

## As a Developer

### State a relation of more than two places in a model

**Value:** so that a model covers more of what a developer can state about the code, and the run still
judges it. The verdicts speak of the runs checked only: they do not say the code conforms to the model.
The number of places is not unbounded.

**System use cases:** [Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given a model with a predicate of three places, or of four places, when the checker runs on the trace
  of a verification run, then its axioms get verdicts like any other axiom.
- Given a model with a definition of three parameters, when the checker runs on the trace of a
  verification run, then its axioms get verdicts.
- Given a model with a function of three arguments, when the checker runs on the trace of a verification
  run, then its axioms get verdicts.
- Given an axiom is violated through such a symbol, when the report is written, then it names the test
  that opened the world, the name of every place of the violating fact and the code location of each
  recorded fact the axiom reads directly. Facts read through the body of a definition are not listed:
  the checker lists only the facts an axiom reads directly, as it does for every definition.
- Given a symbol applied to a different number of arguments than it declares, when the checker builds
  the model, then the model is rejected as input that cannot be used and no verdict is given.
- Given a model whose symbols have two places or fewer, when the checker runs, then its verdicts and
  rejections are those it had before.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.model.Pred3`, `io.proofware.model.Pred4`, `io.proofware.model.Def3` and
`io.proofware.model.Func3` (the symbols of more places); the permits of `io.proofware.model.Predicate`,
`io.proofware.model.Definition` and `io.proofware.model.Function`; the overloads of
`io.proofware.model.Dsl` (`pred` with three and four sorts, `def` with three parameters, `func` with
three arguments).

**Existing test coverage:** acceptance tests first; unit tests are labelled. The verdicts are evidence
of the runs checked only.
- Predicate of three or of four places gets verdicts:
  `WideOfficeAcceptanceTest#threePlaceAndFourPlaceFluentsGetVerdictsOnHuntAndCleanRuns`. Unit tests:
  `CheckerTest#threePlaceFluentVerdictDependsOnItsThirdPlace`,
  `CheckerTest#fourPlacePredicateVerdictDependsOnItsFourthPlace`,
  `DslTest#widerSymbolsListTheirSortsAndParametersInOrder`,
  `DslTest#widerSymbolsBuildAtomsAndTermsWithArgumentsInOrder`,
  `DslTest#textRendersThreePlaceAtomAndThreeArgumentTerm`,
  `ModelTest#wideSymbolsHaveOneFactNamePerPlaceMinusTheStateOfFluent`,
  `ModelTest#nullInTheLastNewPlaceOfWideSymbolIsRejected`.
- Definition of three parameters gets verdicts:
  `WideOfficeAcceptanceTest#axiomOverUnboundThreeParameterDefinitionDecidesVerdict`. Unit tests:
  `CheckerTest#threeParameterDefinitionIsReplacedByItsBodyInOrder`,
  `ModelTest#threeParameterDefinitionPassesTheScopeCheck`.
- Function of three arguments gets verdicts. Partial: the Box Office fixture has no function of three
  arguments, so no acceptance test covers it. Unit tests:
  `CheckerTest#threeArgumentFunctionGivesItsValueFromItsThreeArguments`,
  `CheckerTest#missingThreeArgumentFunctionValueMakesEqAndNeFalse`,
  `CheckerTest#threeArgumentFunctionWithTwoValuesIsRecorderFault`.
- Violation through such a symbol names the test, every place and the code location of each fact the
  axiom reads directly: `WideOfficeAcceptanceTest#reportNamesTheTestThePlacesAndTheCodeLocationOfTheViolatingFact`.
  It does not show that facts read through a definition body are left out.
- Symbol applied to a different number of arguments than it declares is rejected:
  `WideOfficeAcceptanceTest#modelApplyingThreePlacePredicateToTwoArgumentsIsRejected`. Unit tests:
  `ModelTest#wideSymbolAppliedToWrongArgumentsIsRejected`,
  `CheckerTest#factOfWidePredicateOrFunctionWithWrongNumberOfNamesIsRejected`.
- Models of two places or fewer keep their verdicts and rejections, shown by the existing acceptance
  tests of the two-place Box Office model: `VerificationRunAcceptanceTest#everyAxiomGetsExactlyOneVerdict`,
  `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture`,
  `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`,
  `UnusableInputAcceptanceTest#modelWithVariableThatNoQuantifierBindsIsRejected`.

### Bind the symbols of a model to events of the code

**Value:** so that a model judges the code as it is: no statement is added to the code under check,
and no formula is copied out of the model.

**System use cases:** [Record a Verification Run](architecture.md#use-case-record-a-verification-run).

**Acceptance criteria:**
- Given a binding names a method of a class, when that method is entered, returns normally or ends by
  throwing in a verification run, then the binding's probe is given the receiver and the arguments of
  the call, and the result on a normal return or the thrown exception on a throw.
- Given a probe reports a fact, when the run is recorded, then the trace holds the fact with its world,
  its order in that world and the code location of the call.
- Given a class the binding names, when it runs in a verification run, then each call returns or throws
  what it would in a normal run: the exception that reaches the caller is the same exception object, with
  the same stack trace and the same suppressed exceptions.
- Given a binding reports a fact when a named method ends by throwing, when that method throws in a
  verification run, then the trace holds that fact.
- Given a named method returns normally, when the run is recorded, then the trace holds no fact that
  the binding reports for a throw of that call.
- Given a binding saw a covered call enter, when that call ends, normally or by throwing, then the
  binding can tell that the call has ended.
- Given a probe fails, or reports a symbol the binding did not declare, when the run goes on, then the
  code under check is not disturbed and the failure is recorded as a recorder fault. This holds when
  the probe fails while the method ends by throwing: the caller still gets the original exception.
- Given the binding cannot be loaded, when a verification run is started, then the run does not start.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.Binding`, `io.proofware.Probes`, `io.proofware.Probe`, `io.proofware.Call` and
`io.proofware.Facts` (what the developer writes against); `io.proofware.agent.Agent` (loads the binding,
starts the recorder, instruments the bound classes); `io.proofware.agent.Instrumenter` (adds the entry
and return calls); `io.proofware.agent.Recorder` (runs the probes and writes the trace). The throw moment is `Probes#onThrow`
and `Call#thrown`; `Instrumenter` adds the throw call and `ProbeRegistry` holds the throw probes. No call
is made for the end of a call: the binding derives it from its return and throw probes (the sample
binding `io.proofware.acceptance.office.OfficeBinding`, with `Attempts`).

**Existing test coverage:** acceptance tests first; unit tests are labelled.
- Receiver, arguments and result: `VerificationRunAcceptanceTest#probeIsGivenTheReceiverOfTheCall`,
  `VerificationRunAcceptanceTest#probesAreGivenTheArgumentsAndTheResult`. Unit tests:
  `InstrumenterTest#probeSeesReceiverArgumentsAndResult`,
  `InstrumenterTest#primitiveArgumentsAndResultsAreBoxed`,
  `InstrumenterTest#constructorHasNoReceiverAtEntryAndOneAtReturn`,
  `InstrumenterTest#staticMethodHasNoReceiver`.
- World, order and code location:
  `VerificationRunAcceptanceTest#traceHoldsEachFactWithItsWorldItsOrderAndItsCodeLocation`,
  `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture`. Unit test:
  `RecorderTest#factCarriesItsWorldItsOrderAndItsCodeLocation`.
- Returns and throws as in a normal run: the acceptance evidence is the runs of `BoxOfficeTest` in the
  recordings run-defect, run-clean and run-faulty of `io.proofware.acceptance`. Each recording runs its
  methods with the agent attached, and the build fails if one fails. `BoxOfficeTest#bookingTakenSeatIsRefused`
  and `BoxOfficeTest#bookingBlockedSeatIsRefused` cover throws. Unit test:
  `InstrumenterTest#instrumentedMethodsReturnAndThrowAsBefore`.
- Ends by throwing (the Box Office sample, fixture axiom office.A7, which is a fixture and no business
  use case): a fact reported when `book` throws is held at the real office and violated at one that
  issues the ticket and then throws: `RefusedSeatAcceptanceTest#refusedSeatHasNoTicketIsHeldAtTheRealBoxOffice`,
  `RefusedSeatAcceptanceTest#refusedSeatHasNoTicketIsViolatedWhenTheTicketIsIssuedThenTheCallThrows`
  (driven by `RefusalNightTest` and `LeakyRefusalNightTest`). Unit tests:
  `InstrumenterTest#throwProbeSeesTheThrownObjectTheReceiverAndTheArguments`,
  `RecorderTest#throwFactsFollowTheEntriesInUnwindingOrderAndSeeTheThrownObject`,
  `ProbeTransformerTest#classBoundOnlyByThrowProbeIsInstrumented`.
- Same exception as in a normal run: `ThrownFailureAcceptanceTest#callerGetsSameFailureWithTheAgentAndThrowProbe`
  runs the Box Office sample in two JVMs, one with no agent and one with the agent and a throw probe, and
  the printed class, message, cause, suppressed count and every stack frame are equal;
  `ThrownFailureAcceptanceTest#stackTraceOfTheFailureStartsInBookAndHoldsNoFrameOfTheAgent` and
  `ThrownFailureAcceptanceTest#theThrowsAreRecordedWhileTheCallerGetsTheSameFailures` (the throws are
  recorded, with no recorder fault). Partial: across two JVMs the sameness is shown by equal
  description, not by identity of the object, and the sample's exceptions carry no cause and no
  suppressed exception, so those two are compared only as null and zero. Identity, a non-empty
  suppressed list and a rethrow are proved by unit tests:
  `InstrumenterTest#sameExceptionWithItsStackTraceAndSuppressedReachesTheCaller`,
  `InstrumenterTest#finallyThatRethrowsAndReplacedExceptionAreEachOneThrow`,
  `InstrumenterTest#hookThatFailsInsideTheHandlerCannotReplaceTheOriginal`.
- No throw fact on a normal return. Partial: no acceptance test asserts it directly (the real office
  holds A7 only because normal bookings add no `Refused`). Unit tests:
  `InstrumenterTest#normalReturnRecordsNoThrowAndThrowRecordsNoReturn`,
  `InstrumenterTest#exceptionCaughtInsideTheMethodRecordsNoThrowOfTheCaller`.
- The call has ended. Partial: there is no end probe; the sample binding pairs each entry with its
  return or throw, and its `Refused` fact names the attempt that entered, so the throwing end is shown by
  the two acceptance tests above. No test asserts the normal end alone or an end with no entry. Limits
  of a covered call (a throw before or inside the superclass or own constructor call): unit tests
  `InstrumenterTest#constructorThrowAfterSuperCallHasNoReceiverAndIsReportedOnce`,
  `InstrumenterTest#constructorThrowBeforeTheSuperCallIsNotReported`.
- Probe that fails while the method ends by throwing. Partial: acceptance covers a failing probe at the
  other moments only. Unit test: `InstrumenterTest#failingThrowProbeIsRecorderFaultAndOriginalReachesTheCaller`.
- Probe failure and undeclared symbol:
  `CleanAndFaultyRunAcceptanceTest#failingProbeAndUndeclaredSymbolAreRecorderFaultsAndTheCodeRunsOn`.
  Unit tests: `InstrumenterTest#failingProbeDoesNotDisturbTheCode`,
  `RecorderTest#undeclaredSymbolIsRecordedAsFault`.
- Binding that cannot be loaded: `AgentProcessAcceptanceTest#bindingThatCannotBeLoadedStopsTheRunBeforeItStarts`,
  `AgentProcessAcceptanceTest#classThatIsNoBindingStopsTheRunBeforeItStarts`; the control is
  `AgentProcessAcceptanceTest#runStartsWithBindingThatCanBeLoaded`. Unit tests:
  `AgentTest#unknownBindingClassStopsTheRun`, `AgentTest#classThatIsNoBindingStopsTheRun`.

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

**Existing test coverage:** acceptance tests first; unit tests are labelled.
- One verdict per axiom: `VerificationRunAcceptanceTest#everyAxiomGetsExactlyOneVerdict`. Unit test:
  `CheckerTest#everyAxiomGetsExactlyOneVerdict`.
- Named axioms only: `VerificationRunAcceptanceTest#onlyNamedAxiomsGetVerdicts`. Unit test:
  `CheckerTest#namedAxiomsGetOneVerdictEachAndNoOtherAxiomGetsOne`.
- Test, values and code locations of a violation:
  `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture`. Unit test:
  `CheckerTest#violationNamesTestValuesAndCodeLocations`.
- Failure signalled to the build: `CheckerProcessAcceptanceTest#exitStatusSignalsTheOutcomeToTheBuild`,
  `VerificationRunAcceptanceTest#checkerSignalsTheViolationToTheBuild`. Unit test:
  `MainTest#violationGivesExitStatusOne`.
- Input that cannot be used: `UnusableInputAcceptanceTest#modelClassThatCannotBeLoaded`, `UnusableInputAcceptanceTest#classThatProvidesNoModel`, `UnusableInputAcceptanceTest#traceThatCannotBeRead`, `UnusableInputAcceptanceTest#malformedTrace`, `UnusableInputAcceptanceTest#traceReportingSymbolTheModelDoesNotDeclare`, `UnusableInputAcceptanceTest#axiomIdentifierTheModelDoesNotHold`. Unit tests: `MainTest#modelClassThatCannotBeLoadedGivesExitStatusTwo`,
  `MainTest#classThatProvidesNoModelGivesExitStatusTwo`, `MainTest#modelUsingUndeclaredSymbolGivesExitStatusTwo`,
  `MainTest#malformedTraceGivesExitStatusTwo`, `CheckerTest#traceThatDoesNotFitTheModelIsRejected`,
  `MainTest#namedAxiomsOnlyAreChecked`, `MainTest#missingArgumentsGiveExitStatusTwo`.
- Model rejected when built: `UnusableInputAcceptanceTest#modelWithVariableThatNoQuantifierBindsIsRejected`,
  `UnusableInputAcceptanceTest#modelWithTwoAxiomsOfOneIdentifierIsRejected`. Unit tests:
  `ModelTest#variableThatNoQuantifierBindsIsRejected`, `ModelTest#oneLetterWithTwoSortsInOneAxiomIsRejected`,
  `ModelTest#twoDeclarationsOrAxiomsWithOneIdentifierAreRejected`,
  `ModelTest#twoSymbolsOrSortsWithOneNameAreRejected`, `ModelTest#nullPartIsRejected`,
  `ModelTest#symbolAppliedToWrongArgumentsIsRejected`, `ModelTest#symbolTheModelDoesNotDeclareIsRejected`,
  `MainTest#rejectedModelGivesExitStatusTwo`.
- Machine report with everything the text holds, the same verdicts and the outcome:
  `VerificationRunAcceptanceTest#machineReportHoldsTheTextAndTheSameVerdicts`,
  `CleanAndFaultyRunAcceptanceTest#machineReportHoldsTheTextOfCleanAndFaultyRuns`,
  `CheckerProcessAcceptanceTest#machineReportStatesTheExitStatusOfItsProcess`. Unit tests:
  `MainTest#machineReportOfCleanRunHoldsTheReportAndExitStatusZero`,
  `MainTest#machineReportOfViolationHoldsTheReportAndExitStatusOne`,
  `MainTest#machineReportOfRecorderFaultHoldsTheReportAndExitStatusThree`,
  `MainTest#machineReportOfAnUnclosedTraceHoldsTheReportAndExitStatusOne`,
  `MainTest#machineReportOfNamedAxiomsHoldsOnlyTheirVerdicts`,
  `MainTest#machineReportKeepsRecorderFaultsApartFromViolations`.
- Machine report of input that cannot be used: `UnusableInputAcceptanceTest#modelClassThatCannotBeLoaded`, `UnusableInputAcceptanceTest#classThatProvidesNoModel`, `UnusableInputAcceptanceTest#traceThatCannotBeRead`, `UnusableInputAcceptanceTest#malformedTrace`, `UnusableInputAcceptanceTest#traceReportingSymbolTheModelDoesNotDeclare`, `UnusableInputAcceptanceTest#axiomIdentifierTheModelDoesNotHold`. Unit test:
  `MainTest#machineReportOfUnusableInputStatesTheCauseAndNoVerdict`.
- Machine report that cannot be written: `CheckerProcessAcceptanceTest#machineReportThatCannotBeWrittenFailsTheBuild`.
  Partial: the test is skipped, with its reason shown, when the user can still write to a read-only
  directory, as root can. Unit tests: `MainTest#unwritableMachineReportOfUnusableInputGivesExitStatusTwo`,
  `MainTest#unwritableMachineReportOfViolationGivesExitStatusOne`,
  `MainTest#unwritableMachineReportOfRecorderFaultGivesExitStatusFour`,
  `MainTest#unwritableMachineReportOfCleanRunGivesExitStatusFour`,
  `MainTest#workingDirectoryHoldingLineBreakGivesExitStatusFour`.
- Machine report of an earlier run: `CheckerProcessAcceptanceTest#earlierMachineReportIsNeverTakenForThisRun`,
  `CheckerProcessAcceptanceTest#machineReportThatCannotBeWrittenFailsTheBuild`. Unit test:
  `MainTest#unwritableMachineReportOfCleanRunGivesExitStatusFour`.
- Machine report only partly written: no acceptance test. Unreachable from outside: it needs the
  checker to stop between writing the report and giving it its name. Unit test:
  `MainTest#partlyWrittenReportNeverHasReportName`.
- Finding this run's machine report from the checker's output:
  `CheckerProcessAcceptanceTest#concurrentChecksEachFindTheirOwnMachineReport`,
  `VerificationRunAcceptanceTest#checkerSignalsTheViolationToTheBuild`. Partial: two reports in one
  millisecond of one JVM and one directory are unreachable from outside, because a test cannot fix
  the clock. Unit tests: `MainTest#nameIsUtcTimeWithMillisAndPid`, `MainTest#twoPidsInOneMillisecondGiveTwoFiles`,
  `MainTest#twoReportsInOneMillisecondAndOneDirectoryGetTwoNames`.

### Order the numbers in a model

**Value:** so that a model states what the code does with counts, positions and ranks, as an order on
numbers with literals and successor, and the run still judges it. The verdicts speak of the runs checked
only, and of the numbers 0 up to the bound the report names, never of all the natural numbers. They do
not say the code conforms to the model.

**System use cases:** [Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given a model that orders numbers, when the checker runs on the trace of a verification run, then its
  axioms get verdicts like any other axiom.
- Given a model that writes a number literal, when the checker runs, then the literal means that
  natural number, and it needs no recorded fact.
- Given a model that writes the successor of a number, when the checker runs, then it means the next
  natural number, and it needs no recorded fact.
- Given the recorded numbers differ between two runs, when the checker runs on each, then the verdict of
  an axiom that orders them follows the numbers recorded.
- Given an axiom quantifies over the numbers with no guard, when the report is written, then the verdict
  is evidence over the numbers 0 up to the bound the report names. It says nothing of larger numbers.
- Given a verdict, when the report is written, then it names the numbers it covers (for example "numbers
  0..7 in this world"), the test that opened the world, the places and numbers of the violating fact and
  the code location of each recorded fact the axiom reads directly. Facts read through the body of a
  definition are not listed.
- Given a model compares by order two terms of a sort that is neither a number nor a state, or of two
  different sorts, when the checker builds the model, then the model is rejected as input that cannot be
  used and no verdict is given.
- Given a model compares states by order, when the checker runs, then its verdicts are those it had
  before.
- Given a model with no number sort, when the checker runs, then its verdicts and rejections are those
  it had before.
- Given a name that is not a natural number stands in a numeric place, when the checker runs, then the
  input cannot be used: the cause names it, and no verdict is given.
- Given the segment would need a number above 1,000, when the checker runs, then the input cannot be
  used: the cause names that number and the cap of 1,000, and no verdict is given. A number up to and
  including 1,000 is allowed. The number needed is the largest number recorded or written in the model,
  plus the deepest nesting of successors, including those in the body of a definition where it is
  applied.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.model.Nat`, `Numeral`, `Successor`, `Ordered` (marker that `State` and `Nat`
extend), `Dsl` (`NAT`, `num`, `succ`; `lt` over `Ordered`), `Term`, `Model`, `Text`;
`io.proofware.check.Worlds` (the name check), `Evaluation` (the segment and the cap), `Checker`, `Report`,
`MachineReport`.

**Existing test coverage:** the Box Office fixture has no number, so there is no acceptance test of the
numeric criteria. Each such criterion is Partial for that reason and is proved by unit tests only, named
below. The verdicts speak of the recorded runs over the segment. Tests are in `io.proofware.core`
(`DslTest`, `ModelTest`, `CheckerTest`, `MainTest`).
- Order on numbers gets verdicts. Partial: no acceptance test. `ModelTest#orderIsLegalOnStatesAndOnNumbers`,
  `DslTest#orderOnNumbersBuildsTheSameComparisonAsOrderOnStates`,
  `DslTest#numericSortIsBuiltInAndDistinctFromState`, `CheckerTest#verdictFollowsTheNumbersRecorded`,
  `CheckerTest#numericFunctionValueIsComparedWithNumeral`.
- Literal and successor. Partial: no acceptance test. `CheckerTest#numeralNeedsNoRecordedFact`,
  `CheckerTest#successorOfNumberIsTheNextNumber`, `CheckerTest#successorIsNeverZeroEvenAtTheTopOfTheSegment`,
  `CheckerTest#successorIsInjective`, `DslTest#numeralAndSuccessorAreTermsOfTheNumericSort`,
  `DslTest#textRendersNumeralsAndSuccessorsInsideEveryOperator`.
- Verdict follows the numbers recorded. Partial: no acceptance test. `CheckerTest#verdictFollowsTheNumbersRecorded`,
  `CheckerTest#numberWithNoFactsMakesEveryPredicateFalse`, `CheckerTest#missingOperandMakesLtEqAndNeFalse`,
  `CheckerTest#comparisonAboveTheSegmentIsDecidedNumerically`.
- Unguarded quantifier and the segment named in the report. Partial: no acceptance test.
  `CheckerTest#unrecordedSuccessorOfTheLargestNumberIsInTheSegment`,
  `CheckerTest#segmentIsDownwardClosedSoNumbersWithNoFactsAreInIt`,
  `CheckerTest#elementOfTheNumericSortIsInTheSegment`,
  `CheckerTest#successorInDefinitionBodyAppliedToSuccessorIsInTheSegment` (a violation one number above
  the former bound is found, and the cap sees the larger bound),
  `ModelTest#definitionBodiesCountTowardNestingWhenApplied`, `CheckerTest#reportNamesTheSegmentOfEachWorld`,
  `MainTest#reportNamesTheSegmentOfEachWorldAndTheMachineReportHoldsIt` (the line "world 1: numbers 0..8
  in this world" and the machine report row).
- Violation names the test, places, numbers and code location. Partial: no acceptance test, and the new
  tests prove only the segment part (the two report tests above). The rest is the report's earlier
  behaviour, which no new test of a number checks.
- Comparison on another sort, or of two sorts, is rejected. Partial: no acceptance test.
  `ModelTest#orderOnAnyOtherSortIsRejected`, `ModelTest#numberAndStateAreNeverCompared`,
  `ModelTest#numeralOrSuccessorInPlaceOfAnotherSortIsRejected`, `ModelTest#successorOfAnotherSortIsRejected`,
  `ModelTest#modelMayNotDeclareTheNumericSort`. No earlier test of `lt` on a sort other than a state
  existed, so none changed.
- Order on states unchanged, and models with no number sort unchanged: the existing acceptance tests
  `VerificationRunAcceptanceTest`, `UnusableInputAcceptanceTest` and `WideOfficeAcceptanceTest` (in
  `io.proofware.acceptance`), with `CheckerTest#modelWithNoNumericSortHasNoSegmentAndNoSegmentLine`,
  `MainTest#modelWithNoNumericSortPrintsNoSegmentLineAndWritesNoSegmentRow`,
  `ModelTest#modelWithoutNumbersHasNoNumeralAndNoSuccessor`,
  `ModelTest#placeOfTheNumericSortNeverMakesPredicateFluent`.
- A name that is not a natural in a numeric place is input that cannot be used. Partial: no acceptance
  test. `CheckerTest#nameThatIsNotCanonicalNaturalIsRejected`,
  `CheckerTest#nameInPlaceOfAnotherSortIsNotReadAsNumber`, `CheckerTest#zeroAndTheLargestLongAreCanonical`,
  `CheckerTest#numericArgumentOfFunctionIsFoundByItsDecimalName`,
  `MainTest#nameThatIsNotNaturalGivesExitStatusTwoAndNoVerdict`.
- The cap of 1,000 on the largest number: 1,000 allowed, 1,001 not. Partial: no acceptance test.
  `CheckerTest#largestNumberTheSegmentNeedsIsCappedAtOneThousand`,
  `CheckerTest#numeralOfTheModelCountsTowardTheCap`, `CheckerTest#capIsParameterOfTheCheck`,
  `MainTest#numberAboveTheCapGivesExitStatusTwoAndNoVerdict`. The cap is a code parameter of the check,
  not an option.

### Ship production code that carries no part of the product

**Value:** so that the product serves verification only, as a test library such as Mockito does: it is
never part of production, and adopting it adds no cost, no dependency and no risk to the running service.

**System use cases:** [Record a Verification Run](architecture.md#use-case-record-a-verification-run).

**Acceptance criteria:**
- Given a project that uses the product, when its code under check is read, then it holds no statement
  that exists for the product.
- Given a production run of the code under check, when it ends, then it has loaded no class of Proofware.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.Probes` names a class and a method by their names, so the code under check
refers to nothing of the product. `io.proofware.acceptance/pom.xml` declares the product in test scope
only.

**Existing test coverage:**
- No statement for the product: `ProductionCodeAcceptanceTest#codeUnderCheckHoldsNoStatementForTheProduct`.
- A production run loads no class of Proofware: `ProductionCodeAcceptanceTest#productionRunLoadsNoClassOfProofware`.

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
- Given a recorder fault occurred during the run, when the report is written, then the fault is listed
  as a recorder fault and not as a violation, and the checker signals that the result is unreliable.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.check.Checker`, `io.proofware.check.Report`, `io.proofware.check.Main`. The
acceptance fixture is `io.proofware.acceptance.office.BoxOffice`, whose `bookTogether` holds a defect
that no assertion covers.

**Existing test coverage:** acceptance tests first; unit tests are labelled.
- Violation found by a fixture without an assertion: `BoxOfficeHuntTest#blockedSeatBookedTogether`
  drives the run; `VerificationRunAcceptanceTest#plantedDefectIsFoundByTheHuntFixture` asserts the
  verdict.
- Wording of a clean result: `CleanAndFaultyRunAcceptanceTest#cleanResultSaysOnlyThatNoViolationWasFoundInThisTrace`,
  `CheckerProcessAcceptanceTest#exitStatusSignalsTheOutcomeToTheBuild`. Unit test:
  `MainTest#cleanTraceGivesExitStatusZeroAndClaimsNoProof`.
- Recorder fault: `CleanAndFaultyRunAcceptanceTest#recorderFaultIsListedApartFromViolationsAndMakesTheResultUnreliable`,
  `CheckerProcessAcceptanceTest#exitStatusSignalsTheOutcomeToTheBuild`. Unit tests:
  `MainTest#recorderFaultGivesExitStatusThree`, `CheckerTest#traceThatWasNotClosedIsUnreliable`.

### Know what a run did not check

**Value:** so that a clean result is not read as wider than it is.

**System use cases:** [Check a Trace](architecture.md#use-case-check-a-trace).

**Acceptance criteria:**
- Given no world made the premise of an axiom true, when the report is written, then the axiom is NOT
  EXERCISED and the report names the first part of the premise that was never met.
- Given an axiom without a premise, when the report is written, then the axiom is HELD only if some
  world gave a value to every variable of its leading universal quantifiers. When no world did, it is
  NOT EXERCISED.
- Given an axiom uses a symbol the binding does not declare, when the report is written, then the axiom
  is NOT BOUND and the report lists the symbols it lacks.
- Given a bound symbol was never true in any world, when the report is written, then the report names
  that symbol.

**Sequence diagram:** Not yet drawn.

**Code:** `io.proofware.check.Checker`, `io.proofware.check.Report`.

**Existing test coverage:** acceptance tests first; unit tests are labelled.
- NOT EXERCISED with the unmet part: `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`.
  Unit test: `CheckerTest#unmetPremiseIsNotExercisedAndNamesTheUnmetPart`.
- HELD or NOT EXERCISED without a premise:
  `VerificationRunAcceptanceTest#axiomWithoutPremiseIsHeldOnlyWhenSomeWorldGaveItsVariablesValues`.
- NOT BOUND with the missing symbols: `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`.
  Unit test: `CheckerTest#unboundSymbolIsNotBoundAndListed`.
- Bound symbol never true: `VerificationRunAcceptanceTest#reportSaysWhatTheRunDidNotCheck`. Unit test:
  `CheckerTest#boundSymbolThatWasNeverTrueIsNamed`.
