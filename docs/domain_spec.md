# Proofware Domain Specification

## 1. Domain Purpose and Scope

### Business problem being modeled

Proofware checks whether Java code violates a formal model of what the code must do.
The model is the theory: a set of axioms over symbols, written in Proofware's DSL.

Developers - with or without AI's assistance - create and maintain the model as they develop the code, stating what the code must do. They also bind the model's symbols to events of the code.
Then they run the tests under the Proofware agent.
Using the binding, the agent records, as facts, the events of the code that make symbols of the theory true.
The checker then evaluates every axiom over the recorded facts and gives each a verdict.
A violated axiom means the code broke the model in a recorded run.
No violation is evidence about the recorded runs, never proof for every run.
The code under check is not changed.

A developer does five things:
- writes the theory in Proofware's DSL;
- writes a binding, in test scope, that says which event of the code makes which symbol true;
- writes test fixtures that try to break the model;
- runs the tests with the agent attached, which writes a trace;
- runs the checker on the trace and reads each axiom's verdict and the exit status.

Proofware is not specific to any project. It knows no class, symbol or statement of the code it checks.

### Explicit non-goals

Proofware is a checker of recorded runs against a theory; it is not any of the following:

- Not a prover: a verdict is about the recorded runs, never about every possible run.
- Not a judge of the theory: it does not check that the axioms are consistent or that they say what was meant.
- Not a test framework: it runs no test and makes no assertion; a test runner drives the code.
- Not a mocking library: it replaces no object and changes no behaviour of the code under check.
- Not part of a production run: Proofware is a test-scope dependency; production code neither refers to it nor loads it.
- Not a checker of code written in a language other than Java.

---

## 2. Ubiquitous Language

### Core Terms

| Term (synonyms) | Definition | Context | Canonical Definition |
|---|---|---|---|
| Theory | The statements a project's code is checked against | Theory, checking | A signature and a list of axioms, read from one theory file. "TODO: Superseded by Model: a model is provided by a model class, not read from a file." |
| TODO: Model (Theory) | The statements a project's code is checked against | Model, checking | A signature and a list of identified axioms, provided by one model class and written in the DSL. A model the checker cannot evaluate, such as one with a variable that no quantifier binds, one letter bound with two sorts in one axiom, or two symbols or two axioms with one identifier, is rejected when it is built, as input that cannot be used |
| TODO: Model class | The Java class that provides a model | Model | A class the checker loads to build the model; a class that cannot be loaded or does not provide a model is input that cannot be used |
| TODO: DSL | Proofware's typed Java vocabulary for writing a model | Model | The types and methods with which a model class declares sorts, symbols, definitions and axioms; a formula that does not fit the signature does not compile |
| TODO: Axiom identifier | The name of one axiom of a model | Model, checking | A name the model class gives an axiom, unique in the model; a check may name axioms by it |
| Theory file | The text file that holds a theory | Theory | A file of statement lines; Proofware reads its signature statements and its axioms and ignores every other line. "TODO: Removed: a model has no text file." |
| Statement | One identified line of a theory file | Theory | A line that starts with an identifier `<name>.<KIND><number>`, two spaces, and a body; kind `V` is a signature statement and kind `A` is an axiom. "TODO: Removed: a model has no statement lines; an axiom is named by its axiom identifier." |
| Signature | The symbols and sorts a theory may use | Theory | The sorts, predicates, functions, constants and definitions that the `V` statements declare. "TODO: That the model class declares in the DSL." |
| Sort | A kind of individual a variable ranges over | Theory | A name declared by a signature statement, or used in the declaration of a symbol |
| Symbol | A predicate, a function or a constant of the signature | Theory, binding | A declared name that a binding can report facts for |
| Fluent | A predicate that becomes true during a run | Theory, checking | A predicate whose first sort is `State`; it holds from the state its fact was recorded in onward |
| State | A moment of a world | Checking | The reserved sort `State`; the states of a world are numbered by the order of its facts |
| Definition | A predicate defined by a formula over other symbols | Theory | A signature statement `∀x. P(x) ↔ formula`. "TODO: A predicate the model class defines in the DSL as equivalent to a formula."; it is expanded when evaluated and is never bound |
| Axiom | A statement the checker evaluates | Theory, checking | An `A` statement whose body is a first-order formula. "TODO: An identified first-order formula of a model, written in the DSL." |
| Binding | The developer's account of which events of the code make which symbols true | Binding | A Java class in test scope that declares the bound symbols and registers the probes |
| Bound symbol | A symbol a binding declares | Binding, checking | A symbol whose facts the recorder accepts; an axiom can be evaluated only when every symbol it uses is bound |
| Probe | One entry of a binding | Binding | A class name, a method name, a moment (entry or normal return) and the code that reports facts for that call |
| Call | What a probe sees | Binding | The receiver, the arguments and the result of one entry or one normal return |
| Fact | A recorded truth | Recording, checking | A bound symbol with the names of its arguments, in one world, with its order in that world and the code location of the call |
| Element | An individual declared to belong to a sort | Recording, checking | A name a probe adds to a sort of the current world, for an individual that no fact mentions |
| Name | The text that stands for an individual in a fact | Recording | A string the probe chooses; two facts speak of the same individual when they use the same name |
| World | One independent universe of facts within a run | Recording, checking | The facts and elements reported under one key object; every axiom is evaluated in each world separately |
| Verification run | A run in which events are recorded | Recording | A JVM started with the agent and a binding |
| Normal run | Any other run | Recording | A JVM started without the agent; it loads nothing of Proofware. |
| Agent | The part that watches the bound classes | Recording | The Java agent that adds a call to the recorder at the entry and at each normal return of every bound method |
| Recorder | The part that turns events into facts | Recording | It runs the probes of each event and writes the trace |
| Trace | The record of one verification run | Recording, checking | A file with one record per line: the bound symbols, worlds, elements, facts, recorder faults and the end of the run |
| Recorder fault | A failure of Proofware or of the binding during a run. "TODO: Only a failure the trace shows, by one of the causes listed here. A failure of the recorder outside a probe and a failed write of the trace are known limits: failures of Proofware that are not recorder faults." | Recording, checking | A probe that failed, a fact reported outside a world, a class that could not be instrumented, a function with two values, or a trace that was not closed; never a violation. "TODO: These are the only causes, and an element reported outside a world is one, as a fact is. A probe that reports a symbol the binding did not declare is a probe that failed." |
| Checker | The part that judges a trace | Checking | It evaluates every axiom in every world of a trace and gives each axiom one verdict. "TODO: When a check names axiom identifiers, the checker evaluates only the named axioms and gives a verdict to them only." |
| Verdict | The result for one axiom | Checking | One of VIOLATED, HELD, NOT EXERCISED, NOT BOUND, NOT EVALUABLE. "TODO: NOT EVALUABLE is removed; a model the checker cannot evaluate is rejected when it is built." |
| Violation | A recorded disagreement between the theory and the code | Checking | A world and an assignment of the variables under which an axiom is false |
| Premise | The condition of an axiom | Checking | The left side of the implication under the leading universal quantifiers of an axiom; an axiom without one has no premise |
| Report | What the checker tells the user | Checking | The recorder faults, the bound symbols never true, the count of each verdict and one entry per axiom. "TODO: One entry per axiom that gets a verdict." |
| TODO: Exit status | The number the checker ends with, which tells the build the outcome of a check | Checking | 0 when no axiom is VIOLATED and the trace holds no recorder fault; 1 when an axiom is VIOLATED, with or without a recorder fault; 2 when the input of the check cannot be used, and then no verdict is given; 3 when no axiom is VIOLATED and the trace holds a recorder fault |
| Hunt fixture | A test written to break a statement | Verification | A test that drives the code and asserts nothing; the checker judges the run |

### Commands

- **Bind:** declare the bound symbols and register the probes of a binding.
- **Open a world:** make the world of a key object current for the reporting thread.
- **Report a fact:** state that a bound symbol holds for the named individuals in the current world.
- **Report an element:** add a named individual to a sort of the current world.
- **Check a trace:** give every axiom of a theory its verdict over a trace. "TODO: When axiom identifiers
  are named, only the named axioms get a verdict."

### Domain Events

- **World opened:** a key object was seen for the first time.
- **Fact recorded:** a fact was written to the trace.
- **Element recorded:** an element was written to the trace.
- **Recorder fault recorded:** a failure of a probe or of the agent was written to the trace. "TODO: The
  recorder writes a failed probe and a class that could not be instrumented as they happen. It counts a fact
  or an element reported outside a world when the run ends. The checker finds a function with two values and
  a trace that was not closed. All of them are recorder faults; only the first two are this event."
- **Run ended:** the trace was closed with its counts.

### Queries

- **Verdict of an axiom:** VIOLATED, HELD, NOT EXERCISED, NOT BOUND or NOT EVALUABLE, with its detail. "TODO: Without NOT EVALUABLE."
- **Bound symbols never true:** the bound symbols with no fact in any world.
- **Reliability of a result:** whether the trace holds a recorder fault.

---

## 3. Bounded Contexts

```mermaid
graph LR
    Binding["Binding<br/>(developer's code)"]
    Recording["Recording<br/>(verification run)"]
    Theory["Theory<br/>(theory file)"]
    Checking["Checking<br/>(after the run)"]

    Binding -->|probes report facts| Recording
    Recording -->|trace| Checking
    Theory -->|signature and axioms| Checking
```

"TODO: The Theory context becomes the Model context, fed by the model class instead of the theory file."

### Context: Binding

Description: The vocabulary a developer uses to say which events make which symbols true: binding, probe,
call, fact, element, world, name.

Business capability: Connect a theory to code without changing either.

### Context: Recording

Description: What happens inside a verification run: the agent watches the bound classes, the recorder
runs the probes and writes the trace. It knows bound symbols by name only and reads no theory.

Business capability: Turn the events of a run into a trace, without disturbing the code under check.

### Context: Theory

Description: The reading of a theory file: statements, signature, sorts, symbols, definitions, axioms and
their formulas. It knows nothing of runs. "TODO: Context: Model. The building of a model from a model class: signature, sorts, symbols, definitions,
identified axioms and their formulas, and the rejection of a model the checker cannot evaluate."

Business capability: Give the checker the signature and the axioms in a form it can evaluate.

### Context: Checking

Description: The judgement of a trace against a theory: worlds, states, verdicts, violations, the report.

Business capability: Tell the user which axioms the recorded runs violated, which they exercised, and
which they did not check.

---

## 4. Domain Model

```mermaid
classDiagram
    class Theory
    class Signature
    class Symbol
    class Definition
    class Axiom
    class Binding
    class Probe
    class Trace
    class World
    class Fact
    class Element
    class RecorderFault
    class Report
    class Verdict

    Theory "1" *-- "1" Signature
    Theory "1" *-- "*" Axiom
    Signature "1" *-- "*" Symbol
    Signature "1" *-- "*" Definition
    Axiom ..> Symbol : uses
    Definition ..> Symbol : uses
    Binding "1" *-- "*" Probe
    Binding ..> Symbol : declares as bound
    Probe ..> Fact : reports
    Probe ..> Element : reports
    Trace "1" *-- "*" World
    Trace "1" *-- "*" RecorderFault
    World "1" *-- "*" Fact
    World "1" *-- "*" Element
    Fact ..> Symbol : of
    Report "1" *-- "*" Verdict
    Verdict ..> Axiom : for
    Verdict ..> World : found in
```

"TODO: Theory becomes Model, provided by a ModelClass; Axiom carries an axiom identifier."

---

## 5. AI Invariants: intention, purpose

- A verdict speaks about the recorded runs only. HELD means no violation was found in this trace. No verdict
  and no report says that a statement is proven or that the code conforms.
- A recorder fault is never a violation, and a violation is never a recorder fault.
- A trace with a recorder fault gives an unreliable result. The report says so, whatever the verdicts are.
- Every axiom of the theory gets exactly one verdict. An axiom that cannot be checked is reported as NOT
  BOUND or NOT EVALUABLE, never left out. "TODO: Every axiom of the model gets exactly one verdict; an axiom that cannot be checked is NOT BOUND, never left out. A model the checker cannot evaluate gets no verdict at all." "TODO: When a check names axiom identifiers, every named
  axiom gets exactly one verdict and no other axiom gets one."
- An axiom is HELD only when its premise was true in at least one world. A premise that was never true
  gives NOT EXERCISED. "TODO: An axiom that can be checked and has no premise is HELD only when at least one
  world gave a value to every variable of its leading universal quantifiers and to every other free
  variable of its formula. When no world did, it is NOT EXERCISED."
- The theory file is the only copy of a formula. A binding holds no formula. "TODO: The model class is the only copy of a formula. No theory or model text file exists."
- A binding holds judgement: what counts as the event that makes a symbol true changes verdicts. A binding
  is reviewed as a theory statement is.
- A bound symbol that was never true in any world is reported. A wrong binding otherwise lets every check
  pass.
- The absence of a fact means the symbol is false. A fact the binding failed to report is not noticed.
- A fluent never becomes false again within a world.
- Worlds do not share facts. An axiom is never evaluated across two worlds.
- The code under check holds no statement that exists for Proofware, and a normal run loads nothing of
  Proofware.
- Proofware names no class, symbol or statement of any project it checks.
