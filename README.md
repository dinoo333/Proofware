# Proofware

Proofware checks recorded runs of Java code against a formal model. You write the model as a Java class,
with a typed DSL for sorts, symbols and axioms. A binding says which events of your code make which
symbols of the model true. While your tests run, an agent records those events as facts. A checker
then gives every axiom of the model a verdict over the recorded facts. A verdict is evidence about the
recorded runs, never a proof. Your code is not changed. See [architecture.md §1](docs/architecture.md#1-high-level-architectural-purpose).

## Why: the spec that wandered off

You write down what a program should do in a spec. Then a dev writes the code against that spec. Next
week you change the spec a little and regenerate the code. Or a dev changes the code and then updates the
spec. Then another change to one or the other, and another.

A spec says in broad lines what the program should do, and leaves the details out. So there is always a
gap between the spec and the code. Whoever writes the code, human or machine, crosses that gap by making
many small decisions at coding time. This is expected, because the spec is only a broad-brush description
of the code.

These small decisions are harmless while each one stays inside what the spec allows. As long as most do,
the gap stays narrow. But if enough of them fall outside the spec, especially if they form a cohesive
group, they widen the gap. The code drifts away from the spec. It does something the spec never
permitted, and the spec no longer describes this program correctly.

You might think the cure is to redraw the spec from the code. It isn't. Say one decision sat outside the
spec and was a bug. The redrawn spec now states the bug as a requirement. The next reader trusts it, the
next machine builds from it, and the error looks intended. A spec derived from the code can't disagree
with it. It can only tell you that you have the right code, even when you don't.

The spec has to stay independent of the code to be useful and to govern what goes into the code. Its
claims have to be such that they can demonstrably tell us when the code is wrong.

That is what Proofware does. You map the prose of your spec into claims in a formal model, written in a
typed Java DSL. Each claim cites the sentence of the spec it came from. To check whether the code is in
or out of spec, you run your ordinary tests under a Proofware agent. The agent records what happens and
never changes the code. After the run, a checker judges each claim: violated, held, not exercised or not
bound. "Held" means nothing broke it in the runs recorded. That is evidence, not proof.

Writing the model has to be independent from writing the code. After all, the model is a formal view of
the spec. Proofware enforces this with separate spec, model and coding agents, each holding a different
view over the code base. A person settles every disagreement among them.

Does Proofware prevent drift? That is still under research. But it has found gaps in the specs, the code
or both. We wrote theory files for EventBob, an event-routing framework, and re-implemented them as
Proofware models. That work is still moving toward parity, and it already found a few gaps. In one, the
spec identifies a capability by its name and version, but the code rejected duplicates by name alone.
And since Proofware was introduced, code generation feels a bit more accurate. That is an impression,
not a measurement.

## What it is not

- Not a prover. A verdict is about the recorded runs, never about every possible run.
- Not a test framework. It runs no test and makes no assertion; your test runner drives the code.
- Not part of a normal run. A JVM started without the agent loads nothing of Proofware.

The full list is in [domain_spec.md §1](docs/domain_spec.md#explicit-non-goals).

## How it works

1. **Verification run.** You start the test JVM with the agent and your binding. The test runner drives
   the code. The agent records the events the binding names and writes them as facts to a trace file.
2. **Check.** After that JVM has ended, the checker runs in a separate process. It loads the model class,
   reads the trace, prints a report, writes it as a machine report under
   `target/proofware-reports`, prints that file's path on stderr and ends with an exit status.

The two halves never run together. They meet only in the trace file. The border diagram is in
[architecture.md §2](docs/architecture.md#2-architectural-borders).

## Modules

- `io.proofware.core` is the product: one JAR that is the model DSL, the binding API, the agent
  (`-javaagent`) and the checker (`io.proofware.check.Main`). It depends on the JDK only.
- `io.proofware.acceptance` is a box office sample with a planted defect, checked end to end through the
  agent and the checker.

See [architecture.md §3](docs/architecture.md#3-layers).

## Requirements

- JDK 25, for the build, the verification run and the checker. `JAVA_HOME` must point to it.
- Maven. The build was run with Maven 3.9.9; the version is not enforced.

## Build

From the repository root:

```sh
mvn -P ci verify
```

The acceptance module needs the packaged core JAR, so build from the root. BUILD SUCCESS here means the
acceptance test confirmed that the planted defect is VIOLATED. It does not mean that no axiom is
violated.

To use Proofware in your own project, run `mvn install` from the repository root instead. This installs
the parent pom and the core JAR in your local Maven repository. The [user guide](user_guide.md) starts
there.

## Try it

After the build, run the checker on the trace the sample left behind:

```sh
"$JAVA_HOME"/bin/java \
    -cp io.proofware.core/target/io.proofware.core-1.0.0-SNAPSHOT.jar:io.proofware.acceptance/target/test-classes \
    io.proofware.check.Main \
    io.proofware.acceptance.office.OfficeModel \
    "$(ls -t io.proofware.acceptance/target/proofware/run-defect-*.jsonl | head -1)"
```

It prints this report, writes the machine report and prints its path on stderr, and ends with exit
status 1. The line numbers `:23` and `:66` depend on the
source, and the name `Ticket#1` on the order the tests run.

```text
trace: 6 worlds, 0 facts dropped outside a world, 0 probe failures
bound symbols: Blocked, Issued, seatOf, guestOf, Cancelled, requestedSeat, IssuedFor, Refused
bound symbols never true in any world: Cancelled, requestedSeat
verdicts: 1 VIOLATED, 3 HELD, 2 NOT EXERCISED, 1 NOT BOUND
result: 1 violated

office.A1  HELD           premise true in 5 of 6 worlds
office.A2  VIOLATED       in 1 of 6 worlds; first: BoxOfficeHuntTest#blockedSeatBookedTogether
                          t=A1  s=2  k=Ticket#1
                          Blocked at io.proofware.acceptance.office.BoxOffice.<init>:23
                          Issued at io.proofware.acceptance.office.BoxOffice.issue:66
office.A3  NOT EXERCISED  premise never true; first part never met: Cancelled(s1)
office.A5  HELD           evaluated in 6 of 6 worlds
office.A6  NOT EXERCISED  no world gives the variables a value
office.A7  HELD           premise true in 2 of 6 worlds

office.A4  NOT BOUND      Refunded
```

- `office.A1` is HELD: its premise was true in 5 worlds, and no violation was found in this trace.
- `office.A2` is VIOLATED: the hunt fixture booked blocked seat `A1`. The entry names the test, the values
  and the code location of each fact involved.
- `office.A3` is NOT EXERCISED: no world cancelled the show, so the premise was never true.
- `office.A4` is NOT BOUND: the binding does not declare `Refunded`, so the axiom was not checked.
- `office.A5` has no premise. It is HELD: it was evaluated in all 6 worlds, and the show is not cancelled
  in any of them.
- `office.A6` has no premise. It is NOT EXERCISED: no world has a waiting-list request, so its variable
  `r` never got a value.
- `office.A7` is HELD: a probe on the throw of `book` reported `Refused` in 2 worlds, and no ticket was issued
  during those refused attempts. Before `onThrow` this axiom could not be bound.

## Status and documentation

Proofware is version 1.0.0-SNAPSHOT and is not published to any Maven repository.

- [User guide](user_guide.md): how to write a model and a binding, run the checker and read the report.
- [docs/domain_spec.md](docs/domain_spec.md): the terms, the invariants and the non-goals.
- [docs/architecture.md](docs/architecture.md): the structure and the use cases.
- [docs/business_use_cases.md](docs/business_use_cases.md): the roles and their acceptance criteria.
