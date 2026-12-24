# Proofware Domain Specification

## 1. Domain Purpose and Scope

### Business problem being modeled

Proofware checks whether Java code violates a formal model of what the code must do.
The model is a set of axioms over symbols, written in Proofware's Java DSL.

Developers - with or without AI's assistance - create and maintain the model as they develop the code, stating what the code must do. They also bind the model's symbols to events of the code.
Then they run the tests under the Proofware agent.
Using the binding, the agent records, as facts, the events of the code that make symbols of the model true.
The checker then evaluates every axiom over the recorded facts and gives each a verdict.
A violated axiom means the code broke the model in a recorded run.
No violation is evidence about the recorded runs, never proof for every run.
The code under check is not changed.

A developer does five things:
- writes the model in Proofware's DSL, as a model class;
- writes a binding, in test scope, that says which event of the code makes which symbol true;
- writes test fixtures that try to break the model;
- runs the tests with the agent attached, which writes a trace;
- runs the checker on the trace and reads each axiom's verdict and the exit status.

Proofware is not specific to any project. It knows no class, symbol or axiom of the code it checks.

### Explicit non-goals

Proofware is a checker of recorded runs against a model; it is not any of the following:

- Not a prover: a verdict is about the recorded runs, never about every possible run.
- Not a judge of the model: it does not check that the axioms are consistent or that they say what was meant.
- Not a test framework: it runs no test and makes no assertion; a test runner drives the code.
- Not a mocking library: it replaces no object and changes no behaviour of the code under check.
- Not part of a production run: Proofware is verification only and is never added to production. Like Mockito, it is a test-scope dependency; production code neither refers to it nor loads it.
- Not a checker of code written in a language other than Java.

---

## 2. Ubiquitous Language

### Core Terms

| Term (synonyms) | Definition | Context | Canonical Definition |
|---|---|---|---|
| Model (Theory) | The signature and axioms a project's code is checked against | Model, checking | A signature and a list of identified axioms, provided by one model class and written in the DSL. A model the checker cannot evaluate is rejected when it is built, as input that cannot be used: a variable that no quantifier binds, one letter with two sorts in one axiom or definition, two declarations or axioms with one identifier, two symbols or two sorts with one name, a sort named `State` or `Nat`, a symbol applied to the wrong number or sorts of arguments, a comparison of two different sorts (including a `Nat` term and a `State` term), `lt` on a sort other than `State` or `Nat`, a quantifier with no variables, or a symbol an axiom or definition uses that the model does not declare. A model writes `lt` or `eq`; there is no `<=`. A comparison with a missing operand is false. Known limits, not rules: a definition head that repeats a letter, an atom over a function that has no value, and `State` in a place other than the first are not covered |
| Model class | The Java class that provides a model | Model | A class the checker loads to build the model; a class that cannot be loaded or does not provide a model is input that cannot be used |
| DSL | Proofware's typed Java vocabulary for writing a model | Model | The types and methods with which a model class declares sorts, symbols, definitions and axioms; a formula that does not fit the signature does not compile |
| Identifier (axiom identifier) | The name of one declaration or one axiom of a model | Model, checking | A name the model class gives a declaration or an axiom, unique across all declarations and axioms of the model; a check may name axioms by it |
| Signature | The symbols and sorts a model may use | Model | The sorts, predicates, functions, constants and definitions that the model class declares in the DSL, and the built-in sorts `State` and `Nat`. A predicate has from zero to four places, a function from one to three arguments, and a definition from zero to three parameters. The compile-time check of the number and sorts of arguments applies to each place |
| Sort | A kind of individual a variable ranges over | Model | A name the model class declares as a sort, or a built-in sort, `State` or `Nat` |
| Symbol | A predicate, a function or a constant of the signature | Model, binding | A declared name that a binding can report facts for. A predicate has from zero to four places, a function from one to three arguments, and a definition from zero to three parameters. The compile-time check of the number and sorts of arguments applies to each place |
| Fluent | A predicate that becomes true during a run | Model, checking | A predicate whose first sort is `State`; it holds from the state its fact was recorded in onward. A predicate is a fluent only when its first place is `State`. A predicate whose `State` sort is only in another place is not a fluent |
| State | A moment of a world | Model, checking | The built-in sort `State`, which no model may declare; the states of a world are numbered by the order of its facts; this does not apply to numbers, since a number is its own value |
| Definition | A predicate defined by a formula over other symbols | Model | A predicate, with or without parameters, that the model class defines in the DSL as equivalent to a formula; it is expanded when evaluated and is never bound |
| Axiom | A formula of a model that the checker evaluates | Model, checking | An identified first-order formula of a model, written in the DSL |
| Binding | The developer's account of which events of the code make which symbols true | Binding | A Java class in test scope that declares the bound symbols and registers the probes |
| Bound symbol | A symbol a binding declares | Binding, checking | A symbol whose facts the recorder accepts; an axiom can be evaluated only when every symbol it uses is bound |
| Probe | One entry of a binding | Binding | A class name, a method name, a moment (entry, normal return or throw) and the code that reports facts for that call |
| Call | What a probe sees | Binding | The receiver, the arguments and, by moment, the result of one normal return or the exception of one throw. The result is only the returned value, never the exception; the exception has its own accessor and is the object itself, which a probe must not change |
| Moment | The point of a call at which a probe runs | Binding, Recording | One of three: entry, normal return, throw. Return always means normal return. A probe registered for one moment never runs at another |
| Throw (a method ends by throwing) | The moment at which an exception leaves the frame of a probed method and reaches its caller | Binding, Recording | The method ended by an exception that it did not handle. An exception caught inside the method is not a throw. A call that the method makes and whose exception the method catches is a throw of the callee only. A finally that throws instead reports the replacement. The receiver of a constructor that throws is null. Avoid the words failure, error and abort for this moment |
| End of a call | The normal return or the throw of a call that a binding saw enter | Binding | Derived: it is the normal return or the throw of that call. It is not a fourth moment and no probe registers for it; a binding knows it from its return probe and its throw probe. For a covered call there is exactly one end |
| Covered call | A call whose entry was seen and whose method is not left before it can end | Binding, Recording | A call of a bound method whose entry the recorder saw. A constructor is covered only once its `super()` or `this()` call has completed; a throw before or inside that call is not a throw of a covered call. A call entered before its class was instrumented, or while the recorder was stopped, is not covered |
| Fact | A recorded truth | Recording, checking | A bound symbol with the names of its arguments, in one world, with its order in that world and the code location of the call. A fact has one name per place of its symbol, except the `State` of a fluent, which is the fact's order in its world. The name in a `Nat` place follows the Nat entry. The fact of a function has the names of its arguments, then the name of its value |
| Element | An individual declared to belong to a sort | Recording, checking | A name a probe adds to a sort of the current world, for an individual that no fact mentions |
| Name | The text that stands for an individual in a fact | Recording | A string the probe chooses; two facts speak of the same individual when they use the same name |
| World | One independent universe of facts within a run | Recording, checking | The facts and elements reported under one key object; every axiom is evaluated in each world separately |
| Verification run | A run in which events are recorded | Recording | A JVM started with the agent and a binding |
| Normal run | Any other run | Recording | A JVM started without the agent; it loads nothing of Proofware. |
| Production run | A run of the code under check as it is deployed | Recording | A normal run of the deployed code under check; Proofware is never added to it, so it loads no class of Proofware. Distinct from a normal run, which is any run without the agent, including a test run |
| Agent | The part that watches the bound classes | Recording | The Java agent that adds a call to the recorder at the entry and at each normal return of every bound method, and at the throw of every bound method that has a probe for that moment. The thrown exception reaches the caller unchanged |
| Recorder | The part that turns events into facts | Recording | It runs the probes of each entry, normal return and throw and writes the trace. Calls that end by one exception report in unwinding order, the innermost first, one fact per probed frame; a rethrown or replaced exception is reported as the final object |
| Code location of a throw fact | Where a fact of a throw was reported | Recording | The probed method, at its first line. It is not the line that threw |
| Trace | The record of one verification run | Recording, checking | A file with one record per line: the bound symbols, worlds, elements, facts, recorder faults and the end of the run |
| Recorder fault | A failure of Proofware or of the binding during a run, which the trace shows. A failure of the recorder outside a probe and a failed write of the trace are known limits: failures of Proofware that are not recorder faults | Recording, checking | A probe that failed, a fact or an element reported outside a world, a class that could not be instrumented, a function with two values, or a trace that was not closed; never a violation. These are the only causes. A probe that reports a symbol the binding did not declare is a probe that failed |
| Checker | The part that judges a trace | Checking | It evaluates every axiom in every world of a trace and gives each axiom one verdict. When a check names identifiers of axioms, it evaluates only the named axioms and gives a verdict to them only |
| Verdict | The result for one axiom | Checking | One of VIOLATED, HELD, NOT EXERCISED, NOT BOUND |
| Violation | A recorded disagreement between the model and the code | Checking | A world and an assignment of the variables under which an axiom is false |
| Premise | The condition of an axiom | Checking | The left side of the implication under the leading universal quantifiers of an axiom; an axiom without one has no premise |
| Report | What the checker tells the user | Checking | Whether the trace was closed; the count of worlds, and when the trace was closed, of facts dropped outside a world and of probe failures; the recorder faults; the bound symbols; the bound symbols never true; the count of each verdict; whether a violation was found and whether the result is unreliable; one segment line per world of a model that uses `Nat`, for example `world 1: numbers 0..8 in this world`; one entry per axiom that gets a verdict, with its detail |
| Machine report | A second form of the Report, written for a build, CI or a Verifier's tool to read | Checking | The checker writes one for every check, unless it cannot be written. It holds everything the Report holds, gives each axiom the same verdict and states the exit status of the check. When the input of the check cannot be used, it states the cause and gives no verdict. When it cannot be written, the checker reports the cause and ends with the exit status that the Exit status entry gives. A reader never takes a machine report of another run, or one partly written, for the result of this run |
| Exit status | The number the checker ends with, which tells the build the outcome of a check | Checking | 1 when an axiom is VIOLATED, with or without a recorder fault, and whether or not the machine report could be written; 2 when the input of the check cannot be used, and then no verdict is given; 4 when the input can be used, no axiom is VIOLATED and the machine report could not be written; 3 when the input can be used, no axiom is VIOLATED, the machine report was written and the trace holds a recorder fault; 0 when the input can be used, no axiom is VIOLATED, the machine report was written and the trace holds no recorder fault |
| Hunt fixture | A test written to break an axiom | Verification | A test that drives the code and asserts nothing; the checker judges the run |
| Nat (numeric sort, natural) | The built-in sort of the natural numbers 0, 1, 2, ... | Model, checking | The built-in sort `Nat`, which no model may declare. It is distinct from `State`: no number is a state, and a comparison across the two is rejected when the model is built. `lt` is legal on `State` and on `Nat`. A place of sort `Nat` never makes a predicate a fluent. A fact names a number by its canonical decimal: digits only, no sign, no leading zero except 0, and at most 9223372036854775807. Any other name in such a place is input of the check that cannot be used: the check stops with exit status 2 and gives no verdict, and the cause names the name. It is not a recorder fault |
| Numeral | A written number in a formula | Model, checking | A term for one natural number, with the same meaning in every world. A numeral is neither recorded nor a constant of a world |
| Successor (succ) | The next natural number | Model, checking | A term for the number after its argument, with the same meaning in every world. It is never 0, and two different numbers never have the same successor. It is neither recorded nor a function of a world |
| Segment (numbers 0..B) | The numbers a quantifier over `Nat` ranges over in one world | Checking | The numbers 0..B, computed per world. B is the largest number recorded in the world or written as a numeral in the model, plus the deepest nesting of successor in the model. Nesting follows a path through function arguments: `succ(f(succ(x)))` nests 2. A definition body counts where the definition is applied, with each parameter at the nesting of its argument: `Step(succ(n), k)` with body `k = succ(n)` nests 2. For example, with 5 the largest number and `succ(succ(x))` in the model, B is 7. The segment is downward closed. A number with no facts makes every predicate false. A quantifier stops at B; a comparison above B is decided by the numbers. A model that uses no `Nat` has no segment, no cap and no segment line. The cap is a parameter of the check in the code, with default 1,000, and has no user-facing option. B up to the cap is allowed. When B is above the cap, the input of the check cannot be used: the check gives no verdict and the cause names that number and the cap. A verdict over the numbers holds over the segment of the recorded run. The report names the segment, never all natural numbers |

### Commands

- **Bind:** declare the bound symbols and register the probes of a binding.
- **Open a world:** make the world of a key object current for the reporting thread.
- **Report a fact:** state that a bound symbol holds for the named individuals in the current world.
- **Report an element:** add a named individual to a sort of the current world.
- **Check a trace:** give every axiom of a model its verdict over a trace, and write the Report as text
  and as a machine report. When identifiers of axioms are named, only the named axioms get a verdict.

### Domain Events

- **World opened:** a key object was seen for the first time.
- **Fact recorded:** a fact was written to the trace.
- **Element recorded:** an element was written to the trace.
- **Recorder fault recorded:** a failed probe or a class that could not be instrumented was written to the
  trace as it happened. The other recorder faults are not this event: the recorder counts a fact or an
  element reported outside a world when the run ends, and the checker finds a function with two values and
  a trace that was not closed.
- **Run ended:** the trace was closed with its counts.

### Queries

- **Verdict of an axiom:** VIOLATED, HELD, NOT EXERCISED or NOT BOUND, with its detail.
- **Bound symbols never true:** the bound symbols with no fact in any world.
- **Reliability of a result:** whether the trace holds a recorder fault.

---

## 3. Bounded Contexts

```mermaid
graph LR
    Binding["Binding<br/>(developer's code)"]
    Recording["Recording<br/>(verification run)"]
    Model["Model<br/>(model class)"]
    Checking["Checking<br/>(after the run)"]

    Binding -->|probes report facts| Recording
    Recording -->|trace| Checking
    Model -->|signature and axioms| Checking
```

### Context: Binding

Description: The vocabulary a developer uses to say which events make which symbols true: binding, probe,
call, fact, element, world, name.

The vocabulary also has moment, throw and end of a call.

Business capability: Connect a model to code without changing either.

### Context: Recording

Description: What happens inside a verification run: the agent watches the bound classes, the recorder
runs the probes and writes the trace. It knows bound symbols by name only and reads no model.

The agent watches the entry, the normal return and the throw of the bound methods. A probe that fails at a throw is a recorder fault and the original exception goes on unchanged.

Business capability: Turn the events of a run into a trace, without disturbing the code under check.

### Context: Model

Description: The building of a model from a model class: signature, sorts, symbols, definitions, identified
axioms and their formulas, and the rejection of a model the checker cannot evaluate. It knows nothing of runs.

Business capability: Give the checker the signature and the axioms in a form it can evaluate.

### Context: Checking

Description: The judgement of a trace against a model: worlds, states, verdicts, violations, the report.

Business capability: Tell the user which axioms the recorded runs violated, which they exercised, and
which they did not check.

---

## 4. Domain Model

```mermaid
classDiagram
    class Model
    class ModelClass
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

    ModelClass ..> Model : provides
    Model "1" *-- "1" Signature
    Model "1" *-- "*" Axiom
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

---

## 5. AI Invariants: intention, purpose

- A verdict speaks about the recorded runs only. HELD means no violation was found in this trace. No verdict
  and no report says that an axiom is proven or that the code conforms.
- A recorder fault is never a violation, and a violation is never a recorder fault.
- A trace with a recorder fault gives an unreliable result. The report says so, whatever the verdicts are.
- Every axiom of the model gets exactly one verdict. An axiom that cannot be checked is NOT BOUND, never left
  out. A model the checker cannot evaluate gets no verdict at all. When a check names identifiers of axioms,
  every named axiom gets exactly one verdict and no other axiom gets one.
- An axiom is HELD only when its premise was true in at least one world. A premise that was never true
  gives NOT EXERCISED. An axiom that can be checked and has no premise is HELD only when at least one
  world gave a value to every variable of its leading universal quantifiers and to every other free
  variable of its formula. When no world did, it is NOT EXERCISED.
- The model class is the only copy of a formula. A binding holds no formula, and no text file of the model exists.
- A binding holds judgement: what counts as the event that makes a symbol true changes verdicts. A binding
  is reviewed as an axiom is.
- A bound symbol that was never true in any world is reported. A wrong binding otherwise lets every check
  pass.
- The absence of a fact means the symbol is false. A fact the binding failed to report is not noticed.
- A fluent never becomes false again within a world.
- Worlds do not share facts. An axiom is never evaluated across two worlds.
- The code under check holds nothing that exists for Proofware, and a normal run loads nothing of
  Proofware.
- Proofware names no class, symbol or axiom of any project it checks.
- The exception that a bound method throws is observed, never replaced: the same object reaches the caller, with the same stack trace and suppressed exceptions. A probe cannot change it.
- A probe that fails at a throw is a recorder fault. Nothing is thrown into the code under check, and the original exception goes on unchanged.
- A method that returns normally records no throw fact, and a method that throws records no return fact. A covered call has exactly one end.
- The moments are entry, normal return and throw. Return means normal return only, and the result is only the returned value.
- A symbol that a probe reports at a throw is defined independently of the conclusion of any axiom that uses it. Otherwise the axiom cannot be violated.
- A bound method that a probe calls runs no probe, and probes do not run inside probes, at a throw too.
