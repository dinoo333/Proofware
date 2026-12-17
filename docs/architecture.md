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
    TheoryFile[("Theory file")] -->|read by| Check
    Check -->|report, exit status| Build["Developer / build"]
```

### Border: Verification JVM

Description: A JVM started with the agent, a binding class and a trace file. The test runner and the code
under check run in it unchanged. Proofware enters it only through the calls the agent adds to the bound
methods, and leaves it only through the trace file.

### Border: Checker process

Description: A JVM started on the checker's command line with a theory file and a trace file. It loads no
class of the code under check and no binding. It answers with a report and an exit status.

"TODO: Description reads: A JVM started on the checker's command line with a model class, a trace file and
optional axiom ids. It loads exactly one class of the project, the named model class, and no class of the
code under check and no binding. It answers with a report and an exit status. The model class replaces the
theory file in the border diagram."

---

## 3. Layers

```mermaid
graph TD
    Acceptance["io.proofware.acceptance"]
    Api["io.proofware (binding API)"]
    Agent["io.proofware.agent"]
    Trace["io.proofware.trace"]
    Theory["io.proofware.theory"]
    Check["io.proofware.check"]

    Agent --> Api
    Agent --> Trace
    Check --> Trace
    Check --> Theory
    Acceptance -.->|test scope| Api
    Acceptance -.->|test scope| Check
```

The first five layers are packages of the module `io.proofware.core`.

### Layer: Binding API — io.proofware

Description: The public surface a developer writes a binding against: interfaces and one record, with no
behaviour. It depends on nothing.

### Layer: Recording — io.proofware.agent

Description: Internal. The agent entry point, the instrumentation of bound methods, and the recorder that
runs the probes and writes the trace. Only the recorder's two entry methods are called from outside, by
the instrumented code.

### Layer: Trace — io.proofware.trace

Description: The trace format, written by the recording layer and read by the checking layer. It is the
contract between the two halves and depends on nothing.

### Layer: Theory — io.proofware.theory

Description: Internal. Reads a theory file into a signature and axioms, parses formulas and infers the
sort of each variable. It depends on nothing.

"TODO: This layer is removed with the theory file, and Layer: Model — io.proofware.model takes its place
in the layer diagram, with the edge Check --> Model. Description reads: SPI. The DSL a model class is
written in: it builds a signature and axioms as the product's only formula tree and rejects a model the
checker cannot evaluate when the model is built. It reads no file and depends on nothing."

### Layer: Checking — io.proofware.check

Description: The checker, its report and its command line. A closed leaf: nothing depends on it.

### Layer: Acceptance — io.proofware.acceptance

Description: A sample system with a known defect, its theory file, its binding and its fixtures. It uses
the product as a project would: in test scope, through the agent and the checker.

"TODO: Description reads: A sample system with a known defect, its model class, its binding and its
fixtures. Its model class uses `io.proofware.model` in test scope, an edge the layer diagram adds."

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
- Scenario 2: a bound method is entered or returns normally, then each probe registered for that moment
  is given the receiver, the arguments and the result, and the code under check continues unchanged.
  - Alternate scenario 2a: a probe throws, or reports a symbol the binding did not declare, then nothing
    is thrown into the code under check and a recorder fault is written.
  - Alternate scenario 2b: a bound method ends by throwing, then no return probe runs.
- Scenario 3: a probe opens a world with a key object, then that world becomes current for the reporting
  thread, and the trace names the first test seen running while the world was current.
- Scenario 4: a probe reports a fact or an element, then it is written to the trace with the current
  world; a fact also carries its order in the world and the code location of the call.
  - Alternate scenario 4a: no world is current for the reporting thread, then the fact is dropped and
    counted.
    - "TODO: Alternate scenario 4a reads: no world is current for the reporting thread, then the fact or
      element is dropped and counted."
- Scenario 5: the JVM ends, then the trace is closed with the count of dropped facts and of probe
  failures.
  - "TODO: Scenario 5 reads: the JVM ends, then the trace is closed with the count of dropped facts and
    elements and of probe failures."

### Use Case: Check a Trace

Description: The checker reads the theory file and the trace, rebuilds the worlds, and evaluates every
axiom in every world. It writes one report and ends with a status the build can act on.

"TODO: Description reads: The checker loads the model class and builds its model, reads the trace,
rebuilds the worlds, and evaluates every axiom in every world. It writes one report and ends with a status
the build can act on."

Scenarios:
- Scenario 1: a theory file and a trace are given, then every axiom gets exactly one verdict, and the
  report lists the recorder faults, the bound symbols, the bound symbols never true, the count of each
  verdict and one entry per axiom.
  - "TODO: Scenario 1 reads: a model class and a trace are given, then every axiom gets exactly one
    verdict: VIOLATED, HELD, NOT EXERCISED or NOT BOUND, and the report lists the recorder faults, the
    bound symbols, the bound symbols never true, the count of each verdict and one entry per axiom."
  - Alternate scenario 1a: an axiom is false under some assignment in some world, then it is VIOLATED,
    and its entry names the test of the first such world, the values of the assignment and the code
    location of each fact involved.
  - Alternate scenario 1b: no world violates an axiom and its premise was true in some world, then it is
    HELD.
    - "TODO: Alternate scenario 1b also reads: no world violates an axiom that has no premise and at least
      one world gave a value to every variable of its leading universal quantifiers and to every other free
      variable of its formula, then it is HELD; when no world did, it is NOT EXERCISED."
  - Alternate scenario 1c: no world made the premise of an axiom true, then it is NOT EXERCISED, and its
    entry names the first part of the premise that was never met.
  - Alternate scenario 1d: an axiom uses a symbol the binding did not declare, then it is NOT BOUND, and
    its entry lists those symbols.
  - Alternate scenario 1e: the formula of an axiom cannot be read, or a variable has no determined sort,
    then it is NOT EVALUABLE, and its entry gives the reason.
    - "TODO: Alternate scenario 1e is removed. A model the checker cannot evaluate is input that cannot
      be used (Scenario 3)."
  - "TODO: Alternate scenario 1f: axiom ids are given with the model class and the trace, then each named
    axiom gets exactly one verdict and no other axiom gets one."
- Scenario 2: the check ends, then the exit status is 0 when no violation was found, 1 when an axiom is
  VIOLATED, and 3 when no axiom is VIOLATED and the trace holds a recorder fault.
  - "TODO: Scenario 2 reads: the check ends, then the exit status is 1 when an axiom is VIOLATED, 3 when
    no axiom is VIOLATED and the trace holds a recorder fault, and 0 only when no axiom is VIOLATED and
    the trace holds no recorder fault."
- Scenario 3: the theory file or the trace cannot be read, or the trace reports a symbol the theory does
  not declare, then the cause is reported, no verdict is given, and the exit status is 2.
  - "TODO: Scenario 3 reads: the input cannot be used, for example the model class cannot be loaded or
    does not provide a model, the model cannot be evaluated (such as a variable no quantifier binds, one
    letter bound with two sorts in one axiom, or two symbols or two axioms with one identifier), the
    trace cannot be read, a given axiom id is not in the model, or the trace reports a symbol the model
    does not declare, then the cause is reported, no verdict is given, and the exit status is 2."

---

## 5. AI Invariants: structure, boundaries, dependency direction

- The recording half (`io.proofware.agent`) and the checking half (`io.proofware.theory`,
  `io.proofware.check`) never depend on each other. They meet only in `io.proofware.trace`.
- `io.proofware`, `io.proofware.trace` and `io.proofware.theory` depend on no other package of the product.
- Nothing depends on `io.proofware.check`.
- `io.proofware.core` depends on the JDK only. It has no third-party dependency outside test scope.
- The code under check never depends on Proofware. A binding names classes and methods by name.
- The recorder never throws into the code under check.
- The agent changes only the bodies of bound methods. It adds no field and no method to a class.
- The checker loads no class of the code under check and no binding.
  - "TODO: reads: The checker loads exactly one class of the project, the named model class. It loads no
    class of the code under check and no binding."
- "TODO: In the first two rules, `io.proofware.model` replaces `io.proofware.theory`, which is removed."
- "TODO: A model class depends only on `io.proofware.model` and the JDK."
- "TODO: The checker depends on a model class only by name, at run time, never at compile time."
- The trace format is the only contract between a verification run and a check. A change to it changes
  both halves in the same commit.
- `io.proofware.acceptance` uses the product only as a project would: the binding API in test scope, the
  agent on the command line of the test JVM, and the checker on a finished trace.
- "TODO: The self-check's binding names only classes of `io.proofware.model` and `io.proofware.check`.
  It binds no method that the recorder or a probe calls."
- "TODO: The self-check's failure policy reads the report in Proofware's build. It adds no exit status
  and no option to the checker."
