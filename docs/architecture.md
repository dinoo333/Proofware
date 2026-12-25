# Proofware

## 1. High Level Architectural Purpose

Proofware is a Java library that developers can use to build a formal model of the software they build. 
This model can be used for verification. While tests run under the Proofware Java agent, the agent    
records the events the binding names into a trace. The checker then evaluates the model's axioms against
that trace and reports which ones are violated.

Proofware has 2 modules:  
- `io.proofware.core` - this has multiple purposes:
  - defines a DSL for formal modelling and a formal-model-to-code binding. 
  - provides a way to run a checker
  - provides a way to run the verification agent
- `io.proofware.acceptance` - proofware's acceptance test suite. 

---

## 2. Architectural Borders

```mermaid
graph TD
    subgraph Run["Verification JVM"]
        Record["Record a Verification Run"]
    end
    subgraph Check["Checker process"]
        CheckTrace["Check a Trace"]
    end

    TestRunner["Test runner"] -->|drives the code under check| Run
    Binding["Binding (developer's test code)"] -->|probes| Run
    Run -->|writes| Trace[("Trace file")]
    Trace -->|read by| Check
    ModelClass["Model class (developer's test code)"] -->|loaded by name| Check
    Check -->|report, machine report, exit status| Build["Developer / build"]
```

### Border: Verification JVM

Description: A JVM started with the agent, a binding class and a trace file. The test runner and the code
under check run in it unchanged. Proofware enters it only through the calls the agent adds to the bound
methods, and leaves it only through the trace file.

### Border: Checker process

Description: A JVM started on the checker's command line with a model class, a trace file and optional
axiom ids. It loads exactly one class of the project, the named model class, and no class of the code under
check and no binding. It answers with a report on the output stream, a machine report file under
`target/proofware-reports` in its working directory, the path of that file on the error stream, and an
exit status.

---

## 3. Layers

```mermaid
graph TD
    Acceptance["io.proofware.acceptance"]
    Api["io.proofware (binding API)"]
    Agent["io.proofware.agent"]
    Trace["io.proofware.trace"]
    Model["io.proofware.model"]
    Check["io.proofware.check"]
    SelfCheck["io.proofware.selfcheck (core test scope)"]

    Agent --> Api
    Agent --> Trace
    Check --> Trace
    Check --> Model
    Acceptance -.->|test scope| Api
    Acceptance -.->|test scope| Model
    Acceptance -.->|test scope| Check
    SelfCheck -.->|test scope| Api
    SelfCheck -.->|test scope| Model
    SelfCheck -.->|test scope| Check
```

The first five layers are packages of the module `io.proofware.core`.

### Layer: Binding API — io.proofware

Description: The public surface a developer writes a binding against: interfaces and one record, with no
behaviour. It depends on nothing.

### Layer: Recording — io.proofware.agent

Description: Internal. The agent entry point, the instrumentation of bound methods, and the recorder that
runs the probes and writes the trace. Only the recorder's three entry methods (entry, normal return and
throw) are called from outside, by the instrumented code.

### Layer: Trace — io.proofware.trace

Description: The trace format, written by the recording layer and read by the checking layer. It is the
contract between the two halves and depends on nothing.

### Layer: Model — io.proofware.model

Description: SPI. The DSL a model class is written in: it builds a signature and axioms as the product's
only formula tree and rejects a model the checker cannot evaluate when the model is built. It reads no file
and depends on nothing.

A symbol has as many places as its signature declares, and the DSL checks the number and sorts of
the arguments at compile time.

The ladder of typed widths is its present end: a predicate has up to four places, a definition and a
function up to three. This is not a rule.

The numeric sort is built in, distinct from State, and no model declares it. Numerals and the
successor are terms of their own, total over the numeric domain. Both sorts with an order share one marker
type, so that `lt` on any other sort fails to compile. The model-build check is the single place
that rejects a sort error.

### Layer: Checking — io.proofware.check

Description: The checker, its report and its command line. A closed leaf: nothing depends on it.

The numeric domain of a world is the segment 0..B. Evaluation computes B once per world, from the world and the
model, and the report and the machine report carry one segment per world. A world whose B is above the cap
is input that cannot be used; a B equal to the cap is allowed. The cap is a parameter of the check that
defaults to 1,000; the command line sets no other.

### Layer: Acceptance — io.proofware.acceptance

Description: A sample system with a known defect, its model class, its binding and its fixtures. It uses
the product as a project would: in test scope, through the model DSL, the agent and the checker.
The layer may also hold a second sample system besides this one.
Each acceptance recording (run-defect, run-clean, run-faulty) runs with the packaged core JAR as the
agent and writes its own trace, named with a timestamp; no two scenarios with conflicting verdicts share a
trace.
The checker runs in the test JVM through its command-line entry point. A child JVM, started on the
test classpath with the agent path the pom gives, is used only to:
- observe one of:
  - an exit status;
  - a working directory;
  - several JVMs;
  - the start of the agent;
  - the classes a JVM without the agent loads;
- record a small run of its own with the agent and a fixture binding.

### Layer: Self-check — io.proofware.selfcheck

Description: Core test scope only. A test of Proofware's own build, not a product use case: Proofware
records its own checker and checks that recording against a model of that checker. It is the proof that
Proofware is consistent with itself, so its failure fails the build. The main code and the JAR hold
nothing for it.

Components:
- Checker model: the model of what one check must do. One world is one check.
- Checker binding: binds that model's symbols to events of the checking layer.
- Record stage: after packaging, every `*Test` class of `io.proofware.check` runs with the packaged JAR as
  the agent and the checker binding, and writes one trace named with the build timestamp.
- Judge stage: afterwards, without the agent, the checker of this build checks that trace against the
  checker model by calling the checker's command-line entry point in the test JVM. It first confirms the
  trace is this build's recording: not older than the packaged JAR, every world named by a test, every
  `*Test` class of `io.proofware.check` recorded, and facts recorded by the probes of the checker binding
  at code locations in each of three checker methods: the judging of one axiom, the command-line entry
  point and the evaluation of a formula.
- Failure policy: reads the machine report of the judge stage. The build fails when the input cannot be
  used, no machine report is named, the machine report cannot be read, an axiom is not HELD, the trace
  holds a recorder fault, a bound symbol is never true without a written reason, or a written reason
  names a symbol that is true in some world or no longer bound. Its tests are listed in the core
  implementation notes.
- Main-code guard: a test that the main sources and classes name nothing of the self-check.

The build passes only when both stages pass. A planted defect found by the acceptance suite shows the
checker still reports VIOLATED without relying on the self-check.

---

## 4. Use Cases

```mermaid
graph LR
    Record["Record a Verification Run"]
    Check["Check a Trace"]
    Record -->|trace| Check
```

### Use Case: Record a Verification Run

Description: The agent loads the binding, starts the recorder and instruments every class the binding
names. While the test runner drives the code, each entry and each normal return of a bound method runs
the probes registered for it. The recorder writes what the probes report to the trace.

Scenarios:
- Scenario 1: a verification JVM starts with a binding class and a trace file, then the binding is
  created, the trace is opened with the bound symbols, and the bound classes are instrumented, including
  those already loaded.
  - Alternate scenario 1a: the binding class cannot be loaded or is not a binding, then the JVM does not
    start.
  - Alternate scenario 1b: a bound class cannot be instrumented, or its class loader does not see the
    recorder, then the class is left unchanged and a recorder fault is written.
- Scenario 2: a bound method is entered, returns normally or ends by throwing, then each probe registered
  for that moment is given the receiver, the arguments and, by moment, the result or the thrown
  exception, and the code under check continues unchanged.
  - Alternate scenario 2a: a probe throws at any moment, including a throw, or reports a symbol the
    binding did not declare, then nothing is thrown into the code under check, the original exception
    goes on unchanged and a recorder fault is written.
  - Alternate scenario 2b: a bound method ends by throwing, then each throw probe runs and the original
    exception reaches the caller unchanged. A throw before or inside the superclass or own constructor
    call is not covered. A method that catches the exception inside does not end by throwing.
  - Alternate scenario 2c: probed calls nest and one exception unwinds through them, then one fact per
    probed frame is recorded, innermost first.
- Scenario 3: a probe opens a world with a key object, then that world becomes current for the reporting
  thread, and the trace names the first test seen running while the world was current.
- Scenario 4: a probe reports a fact or an element, then it is written to the trace with the current
  world; a fact also carries its order in the world and the code location of the call.
  - Alternate scenario 4a: no world is current for the reporting thread, then the fact or element is
    dropped and counted.
- Scenario 5: the JVM ends, then the trace is closed with the count of dropped facts and elements and of
  probe failures.

### Use Case: Check a Trace

Description: The checker loads the model class and builds its model, reads the trace, rebuilds the worlds,
and evaluates every axiom in every world. It writes one report, as text and as a machine report, and ends with a status the build can act on.

Scenarios:
- Scenario 1: a model class and a trace are given, then every axiom gets exactly one verdict: VIOLATED,
  HELD, NOT EXERCISED or NOT BOUND, and the report lists the recorder faults, the bound symbols, the bound
  symbols never true, the count of each verdict and one entry per axiom.
  - The report names the segment of each world, for example "numbers 0..7 in this world".
  - Alternate scenario 1a: an axiom is false under some assignment in some world, then it is VIOLATED,
    and its entry names the test of the first such world, the values of the assignment and the code
    location of each fact involved.
  - Alternate scenario 1b: no world violates an axiom and its premise was true in some world, then it is
    HELD. An axiom with no premise is HELD when no world violates it and at least one world gave a value
    to every variable of its leading universal quantifiers and to every other free variable of its
    formula; when no world did, it is NOT EXERCISED.
  - Alternate scenario 1c: no world made the premise of an axiom true, then it is NOT EXERCISED, and its
    entry names the first part of the premise that was never met.
  - Alternate scenario 1d: an axiom uses a symbol the binding did not declare, then it is NOT BOUND, and
    its entry lists those symbols.
  - Alternate scenario 1e: axiom ids are given with the model class and the trace, then each named axiom
    gets exactly one verdict and no other axiom gets one.
- Scenario 2: the check ends, then the exit status is 1 when an axiom is VIOLATED, 3 when no axiom is
  VIOLATED, the machine report was written and the trace holds a recorder fault, and 0 only when no axiom is
  VIOLATED, the machine report was written and the trace holds no recorder fault. Alternate scenario 4b
  gives the status when the machine report cannot be written.
- Scenario 3: the input cannot be used, for example the model class cannot be loaded or does not provide a
  model, the model cannot be evaluated (such as a variable no quantifier binds, one letter bound with two
  sorts in one axiom, or two symbols or two axioms with one identifier), the trace cannot be read, a given
  axiom id is not in the model, or the trace reports a symbol the model does not declare, then the cause is
  reported, no verdict is given, and the exit status is 2.
  - Also unusable: a fact whose name in a numeric place is not a natural number in canonical decimal
    form, rejected by Worlds as a fact with the wrong number of names is; and a number above the cap
    (1,000 by default) that the segment would need, the cause naming the number and the cap.
- Scenario 4: the check ends, then the checker also writes the Report as a machine report, to a new file for this run under its working directory, which holds what the Report holds and the exit status. Earlier machine reports are kept. The checker prints the path of the file it wrote on the error stream; when it prints none, the run wrote no machine report. A reader never takes a machine report from another run, or one partly written, for the result of this run.
  - Alternate scenario 4a: the input cannot be used, arguments missing included, then the machine report states the cause and gives no verdict.
  - Alternate scenario 4b: the machine report cannot be written, then the cause is reported on the error stream and the exit status is 4, unless an axiom is VIOLATED, when it is 1, or the input cannot be used, when it is 2. The order of precedence is 1 or 2, then 4, 3, 0.

---

## 5. AI Invariants: structure, boundaries, dependency direction

- The recording half (`io.proofware.agent`) and the checking half (`io.proofware.model`,
  `io.proofware.check`) never depend on each other. They meet only in `io.proofware.trace`.
- `io.proofware`, `io.proofware.trace` and `io.proofware.model` depend on no other package of the product.
- Nothing in main code depends on `io.proofware.check`.
- `io.proofware.core` depends on the JDK only. It has no third-party dependency outside test scope.
- The code under check never depends on Proofware. A binding names classes and methods by name.
- The recorder never throws into the code under check.
- The agent changes only the bodies of bound methods. It adds no field and no method to a class.
- A throw probe rethrows the original exception object, with its stack trace and suppressed exceptions
  unchanged.
- Only instrumented code calls the recorder's throw entry. A method with no throw probe keeps its
  bytecode.
- The checker loads exactly one class of the project, the named model class. It loads no class of the code
  under check and no binding.
- A model class depends only on `io.proofware.model` and the JDK.
- The checker depends on a model class only by name, at run time, never at compile time.
- The trace format is the only contract between a verification run and a check. A change to it changes
  both halves in the same commit.
- `io.proofware.acceptance` uses the product only as a project would: the binding API and the model DSL in
  test scope, the agent on the command line of the test JVM, and the checker on a finished trace.
- `io.proofware.acceptance` depends on no test class of `io.proofware.core`, and uses no
  package-private member, reflection, shim or shared test code. No main-code option, hook or exit status
  exists for it, the check execution never carries the agent, and no test mocks the command-line entry
  point, the checker, the recorder or the agent.
- `io.proofware.selfcheck` lives in core test scope only. The main code and the JAR hold nothing for it.
- The self-check's binding probes only classes of `io.proofware.check`. It binds no method of
  `io.proofware.agent` and no method that the recorder or a probe calls.
- The self-check's failure policy reads the report in Proofware's build. It adds no exit status and no
  option to the checker.
- The self-check's judge stage runs without the agent, on the trace of the record stage of the same build.
- The checker, the trace, Text and Facts treat the places of a symbol as a list and do not depend on
  their number.
- A switch over symbols matches Predicate, Definition and Function, never the arity of a symbol.
- A switch over terms matches every kind of term and none matches an arity; a new kind of term
  changes every such switch in the same commit.
- The segment of the numeric domain is computed in one place, Evaluation. No other component derives
  it or reads a number's range from anywhere else. The model supplies only its largest numeral and the
  deepest successor nesting evaluation can build, with definitions expanded.
