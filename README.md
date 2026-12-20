# Proofware

Proofware checks recorded runs of Java code against a formal model. You write the model as a Java class,
with a typed DSL for sorts, symbols and axioms. A binding says which events of your code make which
symbols of the model true. While your tests run, an agent records those events as facts. A checker
then gives every axiom of the model a verdict over the recorded facts. A verdict is evidence about the
recorded runs, never a proof. Your code is not changed. See [architecture.md §1](docs/architecture.md#1-high-level-architectural-purpose).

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
bound symbols: Blocked, Issued, seatOf, guestOf, Cancelled, requestedSeat
bound symbols never true in any world: Cancelled, requestedSeat
verdicts: 1 VIOLATED, 2 HELD, 2 NOT EXERCISED, 1 NOT BOUND
result: 1 violated

office.A1  HELD           premise true in 5 of 6 worlds
office.A2  VIOLATED       in 1 of 6 worlds; first: BoxOfficeHuntTest#blockedSeatBookedTogether
                          t=A1  s=2  k=Ticket#1
                          Blocked at io.proofware.acceptance.office.BoxOffice.<init>:23
                          Issued at io.proofware.acceptance.office.BoxOffice.issue:66
office.A3  NOT EXERCISED  premise never true; first part never met: Cancelled(s1)
office.A5  HELD           evaluated in 6 of 6 worlds
office.A6  NOT EXERCISED  no world gives the variables a value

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

## Status and documentation

Proofware is version 1.0.0-SNAPSHOT and is not published to any Maven repository.

- [User guide](user_guide.md): how to write a model and a binding, run the checker and read the report.
- [docs/domain_spec.md](docs/domain_spec.md): the terms, the invariants and the non-goals.
- [docs/architecture.md](docs/architecture.md): the structure and the use cases.
- [docs/business_use_cases.md](docs/business_use_cases.md): the roles and their acceptance criteria.
