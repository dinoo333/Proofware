# Proofware user guide

This guide is for two roles. Part I is for the **Developer** who adopts Proofware: write a theory file and
a binding, record a verification run, run the checker and read the report. Part II is for the
**Verifier**, an AI or a person, who hunts for violations and judges what a run did not check.

Terms are used as [domain_spec.md §2](docs/domain_spec.md#2-ubiquitous-language) defines them. The
roles and their acceptance criteria are in [business_use_cases.md](docs/business_use_cases.md).

## 0. Before you start

- Use JDK 25 for the build, for the JVM of the verification run (the verification JVM) and for the
  checker JVM.
- Proofware is not published. Run `mvn install` from the root of the Proofware repository. This installs
  the parent pom and the core JAR in your local Maven repository; the core pom needs its parent.
- The installed JAR is
  `~/.m2/repository/io/proofware/io.proofware.core/1.0.0-SNAPSHOT/io.proofware.core-1.0.0-SNAPSHOT.jar`.
  This guide calls it `<core jar>`. Use this same file for the test dependency, for `-javaagent` and for
  the checker.

Declare the core JAR in test scope only. The acceptance module does it like this:

```xml
        <dependency>
            <groupId>io.proofware</groupId>
            <artifactId>io.proofware.core</artifactId>
            <scope>test</scope>
        </dependency>
```

The acceptance module takes the version from its parent. Your project adds
`<version>1.0.0-SNAPSHOT</version>`. Your production code never refers to Proofware: the binding names
classes and methods by their names.

---

# Part I — Developer

## 1. Write a theory file

A theory file is a text file, for example Markdown. The checker reads two kinds of statement line from
it and ignores every other line.

### Statement lines

A statement line has this shape:

```text
<name>.<KIND><number>  <body>
```

- The identifier starts in column 0. `<name>` is an ASCII letter followed by ASCII letters, digits or
  `_`. `<KIND>` is upper-case letters, and `<number>` is digits.
- Write two spaces between the identifier and the body. More spaces are also accepted. One space or a
  tab makes the line ignored.
- Kind `V` is a signature statement and kind `A` is an axiom. Statements of any other kind are ignored.
- Every other line is ignored: prose, headings, code fences and sub-lines such as
  `office.V5.gloss  the seat is never sold`. Statement lines may stand inside a code fence or outside
  one.
- The same identifier on two `V` or `A` lines stops the check with exit status 2.

An ignored line gives no message. An ignored `A` line has no entry in the report.

### Signature statements

A `V` statement has one of these forms:

| Body | Declares |
|---|---|
| `sort S` | the sort `S` |
| `pred P` | the predicate `P`, without arguments |
| `pred P ⊆ S1 × S2` | the predicate `P`, with the sort of each argument |
| `func f : S1 × S2 → S` | the function `f`, with the sorts of its arguments and the sort `S` of its value |
| `const a, b : S` | the constants `a` and `b`, of sort `S` |
| `def ∀x. P(x) ↔ φ` | the definition of `P` by the formula `φ` |

- Write the spaces and the symbols `⊆`, `×`, `→` and `:` as shown.
- A `pred`, `func` or `const` line declares the sorts it uses, so a `sort` line is optional.
- The same name declared twice by `pred`, `func`, `const` or `def` stops the check with exit status 2.
  A repeated `sort` line has no effect.
- A definition's head is a predicate applied to variables. The checker expands the definition where an
  axiom uses it. A binding never reports it. Tags in square brackets may follow `def `.
- A tag at the end of a `V` line, after a space, makes the line ignored, except on a `pred` line with
  `⊆`.
- A `V` line that matches none of these forms is ignored without a message. See
  [Pitfalls](#pitfalls).

### State and fluents

`State` is a reserved sort. A predicate whose first sort is `State` is a fluent, for example
`pred Issued ⊆ State × Ticket`. A fluent holds from the state its fact was recorded in onward. It never
becomes false again within a world. A binding reports a fluent without its state.

In the current checker, a variable of sort `State` takes these values in a world: 0, the order of each
fluent fact, and the order of the world's last fact of any symbol.

A predicate that is not a fluent has no state. Within a world, its fact counts at every state, also at
states before it was recorded.

### Axioms

An `A` statement is optional tags, then a formula:

```text
office.A2  [FOL]  ∀s,k,t. Blocked(t) ∧ Issued(s,k) → seatOf(k) ≠ t
```

The tags are leading text in square brackets, such as `[FOL]`. The checker removes them and ignores
their content. Write several tags without space between them: `[FOL][X]`.

### Formula notation

The notation is Unicode only.

| Write | Meaning |
|---|---|
| `∀x,y. φ` | for every `x` and `y` |
| `∃x. φ` | for some `x` |
| `¬φ` | not |
| `φ ∧ ψ` | and |
| `φ ∨ ψ` | or |
| `φ → ψ` | implies; groups to the right |
| `φ ↔ ψ` | if and only if |
| `⊥` | false |
| `t = u`, `t ≠ u` | equal, not equal |
| `t < u`, `t ≤ u` | less than, less than or equal |
| `t + u` | sum |
| `( … )` | grouping |

- From weakest to strongest binding: `↔`, `→`, `∨`, `∧`, then `¬` and the quantifiers. The body of a
  quantifier reaches as far to the right as it can.
- A name is an ASCII letter followed by ASCII letters, digits or `_`, and optionally one or more `'`.
- An atom is `P(t1, t2)`, or `P` alone for a predicate without arguments.
- A term is a variable, a constant, a function application `f(t)`, a whole number, or a sum `t + u`.
- Numerals, `+`, `<` and `≤` work on states only. A comparison of names with `<` or `≤` is false.

### How the checker reads an axiom

The checker reads an axiom as `∀x. premise → conclusion`:

1. The leading `∀` quantifiers give the variables.
2. If the rest is an implication, its left side is the premise and its right side the conclusion. When
   the premise is a conjunction, its parts are the conjuncts.
3. If the rest is not an implication, the axiom has no premise.

`∃` may appear anywhere. In a premise, put it in parentheses: `(∃s. Shipped(s,o)) → Paid(o)`. Without
them, the `∃` takes the whole implication and the axiom has no premise.

### Sorts of variables

The checker infers the sort of each variable from the places it stands in: an argument of a predicate
or a function, or one side of a comparison whose other side has a known sort. A variable has one sort in
the whole axiom, also when two quantifiers use the same name.

A quantified variable ranges over every individual of its sort in the world. These are the names that
the world's facts carry in places of that sort, and the elements reported for that sort. `State` is the
exception described above.

The absence of a fact means the symbol is false. `¬P(x)` is true when no fact `P(x)` was recorded.

### What the checker does with a mistake

| Mistake | Result |
|---|---|
| A line that is not a statement line, such as a tab after the identifier | ignored, no message |
| A `V` line that matches no form | ignored, no message |
| An identifier on two statements, or a `pred`, `func`, `const` or `def` name declared twice | the check stops, exit status 2 |
| A name the binding declares that the theory does not | the check stops, exit status 2 |
| A formula that cannot be read | the axiom is NOT EVALUABLE |
| A variable with no sort or two sorts, or a symbol with the wrong number of arguments | the axiom is NOT EVALUABLE |

### Example

The sample theory is
[office.theory.md](io.proofware.acceptance/src/test/resources/office.theory.md). Its signature:

```text
office.V1  sort State
office.V1.gloss  a moment of one box office

office.V2  sort Seat
office.V3  sort Guest
office.V4  sort Ticket

office.V5  pred Blocked ⊆ Seat
office.V5.gloss  the seat is never sold

office.V6  pred Issued ⊆ State × Ticket
office.V6.gloss  the ticket has been issued

office.V7  func seatOf : Ticket → Seat
office.V8  func guestOf : Ticket → Guest

office.V9  pred Cancelled ⊆ State
office.V9.gloss  the show has been cancelled

office.V10  pred Refunded ⊆ State × Ticket
office.V10.gloss  the ticket has been refunded
```

Its axioms:

```text
office.A1  [FOL]  ∀s,k1,k2. Issued(s,k1) ∧ Issued(s,k2) ∧ seatOf(k1) = seatOf(k2) → k1 = k2
office.A1.gloss  A seat has at most one ticket.

office.A2  [FOL]  ∀s,k,t. Blocked(t) ∧ Issued(s,k) → seatOf(k) ≠ t
office.A2.gloss  No ticket is issued for a blocked seat.

office.A3  [FOL]  ∀s1,s2,k. Cancelled(s1) ∧ s1 < s2 ∧ Issued(s2,k) → Issued(s1,k)
office.A3.gloss  After the show is cancelled, no new ticket is issued.

office.A4  [FOL]  ∀s,k. Refunded(s,k) → Issued(s,k)
office.A4.gloss  Only an issued ticket is refunded.
```

`Blocked` is not a fluent, so a blocked seat is blocked at every state of a world. `Issued` and
`Cancelled` are fluents.

## 2. Write a binding

A binding says which events of the code make which symbols true. It holds no formula. It holds
judgement: what counts as the event that makes a symbol true changes verdicts. Review a binding as you
review a theory statement.

### The API

You write against five types of the package `io.proofware`:

| Type | Role |
|---|---|
| `Binding` | Your class. Its method `bind(Probes)` declares the bound symbols and registers the probes. |
| `Probes` | `symbols(String...)` declares the bound symbols. `onEnter` and `onReturn` register a probe for a class and a method. |
| `Probe` | `on(Call, Facts)` reports the facts of one call. |
| `Call` | `self()`, `args()`, `result()` and `arg(int)`: what the probe sees. |
| `Facts` | `world`, `fact`, `element` and `nameOf`: where the probe reports to. |

### The binding class

- Make it a `public` class with a `public` constructor without arguments. The agent creates it once,
  when the verification run starts. A package-private binding class makes the JVM abort before the run
  starts.
- Put it in test scope.
- Declare every symbol you report with `symbols(...)`. The theory must declare each of them, and none may
  be a definition. Otherwise the check stops with exit status 2.

### Probes

- Name a class by its binary name and a method by its simple name. Name a constructor `<init>`.
- A probe runs for every overload of the method name.
- `onEnter` runs a probe when the method is entered. `onReturn` runs it when the method returns normally.
  No return probe runs when the method ends by throwing.
- `self()` is null for a static method and at the entry of a constructor.
- `args()` holds the arguments, primitives boxed. An argument is read when the probe runs, so at return a
  parameter the method assigned shows its last value.
- `result()` is the returned value, boxed; null at an entry and for a `void` method.
- A bound method that a probe calls runs no probe. Probes do not run inside probes.

### Worlds

`facts.world(key)` makes the world of `key` current for the reporting thread. The first call with a key
object creates its world. Keys are compared by identity.

The world stays current on that thread until the thread opens another world. A fact reported on a thread
with no current world is dropped and counted. A dropped fact makes the result unreliable.

### Facts and elements

`facts.fact(symbol, names...)` records that a bound symbol holds for the named individuals in the current
world. The number of names depends on the symbol:

- a predicate: one name per sort; a fluent leaves out its state;
- a function: the names of its arguments, then the name of its value;
- a constant: one name, its value.

A fact of an undeclared symbol makes `facts.fact` throw, so the probe fails there and its later facts are
lost. The failed probe is a recorder fault. A fact with the wrong number
of names stops the check with exit status 2.

`facts.element(sort, name)` adds an individual to a sort of the current world when no fact mentions it.
The sort must be one the theory declares. Do not report elements of sort `State`.

`facts.nameOf(object)` returns a name such as `Ticket#1`. The same object always gets the same name, and
no other object gets it in this run. The object stays reachable until the run ends. Such names vary
between runs.

A probe that throws does not disturb the code under check. Its failure is a recorder fault.

### Example

The sample binding,
[OfficeBinding](io.proofware.acceptance/src/test/java/io/proofware/acceptance/office/OfficeBinding.java):

```java
public final class OfficeBinding implements Binding {
  // The class literal loads BoxOffice before the agent instruments it.
  private static final String OFFICE = BoxOffice.class.getName();

  /** Creates the binding. The agent calls this once. */
  public OfficeBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols("Blocked", "Issued", "seatOf", "guestOf", "Cancelled");

    probes.onReturn(OFFICE, "<init>", (call, facts) -> {
      facts.world(call.self());
      Set<String> blockedSeats = call.arg(0);
      for (String seat : blockedSeats) {
        facts.fact("Blocked", seat);
      }
    });
    probes.onEnter(OFFICE, "book", (call, facts) -> facts.world(call.self()));
    probes.onEnter(OFFICE, "bookTogether", (call, facts) -> facts.world(call.self()));
    probes.onEnter(OFFICE, "cancel", (call, facts) -> facts.world(call.self()));

    probes.onReturn(OFFICE, "issue", (call, facts) -> {
      Ticket ticket = (Ticket) call.result();
      String name = facts.nameOf(ticket);
      facts.fact("Issued", name);
      facts.fact("seatOf", name, ticket.seat());
      facts.fact("guestOf", name, ticket.guest());
    });
    probes.onReturn(OFFICE, "cancel", (call, facts) -> facts.fact("Cancelled"));
  }
}
```

A world is one box office. The return of the constructor and the entry of `book`, `bookTogether` and
`cancel` open the world of the box office. `Refunded` is left unbound on purpose.

## 3. Attach the agent

Start the verification JVM with this option:

```text
-javaagent:<core jar>=<binding class>,<trace file>
```

- The binding class must be on the class path of the JVM. Otherwise the JVM does not start.
- The trace file is created, or replaced when it exists. Its directory is created when needed.
- The trace is closed when the JVM ends.
- Use one verification JVM per trace file.

The acceptance pom shows the pattern. Its first failsafe execution runs the tests and the hunt fixture
with the agent. Its second runs later, without the agent:

```xml
                    <!-- 1. The sample's tests and hunt fixtures, with the agent attached. -->
                    <execution>
                        <id>verification-run</id>
                        <goals>
                            <goal>integration-test</goal>
                        </goals>
                        <configuration>
                            <includes>
                                <include>**/BoxOfficeTest.java</include>
                                <include>**/BoxOfficeHuntTest.java</include>
                            </includes>
                            <argLine>-javaagent:${proofware.agent}=io.proofware.acceptance.office.OfficeBinding,${proofware.trace}</argLine>
                            <summaryFile>${failsafe.run.summary}</summaryFile>
                        </configuration>
                    </execution>
                    <!-- 2. The checker on the finished trace, without the agent. -->
                    <execution>
                        <id>check</id>
                        <goals>
                            <goal>integration-test</goal>
                        </goals>
                        <configuration>
                            <includes>
                                <include>**/VerificationRunAcceptanceTest.java</include>
                            </includes>
                            <systemPropertyVariables>
                                <proofware.trace>${proofware.trace}</proofware.trace>
                                <proofware.theory>${proofware.theory}</proofware.theory>
                            </systemPropertyVariables>
                            <summaryFile>${failsafe.check.summary}</summaryFile>
                        </configuration>
                    </execution>
```

In this pom, `proofware.agent` is a path inside the Proofware build. Your project uses the absolute path
of `<core jar>` instead.

## 4. Run the checker

Run the checker in its own JVM, after the verification JVM has ended:

```sh
java -jar <core jar> <theory file> <trace file> [axiom id ...]
```

The checker loads no class of the code under check and no binding. See
[architecture.md §2](docs/architecture.md#border-checker-process).

**Axiom ids.** When you name axiom ids, only those axioms get an entry. The verdict counts and the exit
status cover only those axioms, and the report gives no sign of the selection. An id that is not an
axiom of the theory stops the check with exit status 2.

**Act on the exit status.** No Maven goal of Proofware fails a build on a violation. Your build runs the
checker and acts on its exit status.

The two executions of the acceptance pom show only the order: the verification run first, then a later
step without the agent. This project's own `check` execution calls the checker from an acceptance test.
That is how Proofware tests itself, not how to use it.

## 5. Read the report

The report starts with these lines, in this order:

1. `trace: …`: the number of worlds, the facts dropped outside a world and the probe failures. For a
   trace that was not closed: `trace: N worlds; the trace was not closed, so the run did not end
   normally`.
2. `recorder fault: …`, once for each failed probe and each class that could not be instrumented. A fact
   that gives a function a different value for the same arguments in one world adds one line for each
   different value recorded before it. A fact dropped outside a world and a trace that was not closed
   show only in the `trace:` line and the `result: unreliable` line.
3. `bound symbols: …`.
4. `bound symbols never true in any world: …`, or `none`.
5. `verdicts: …`, the count of each verdict.
6. `result: N violated`, or `result: no violation found in this trace`.
7. `result: unreliable, because the run had a recorder fault`, when the run had one.

Then comes one entry per axiom, in the order of the theory file. NOT BOUND entries come last, after a
blank line.

### Verdicts

See the verdict terms in [domain_spec.md §2](docs/domain_spec.md#2-ubiquitous-language).

| Verdict | Meaning | What to do |
|---|---|---|
| VIOLATED | Some world has values under which the axiom is false. The entry names the test of the first such world, the values and the code location of each fact involved. | Fix the code, the theory or the binding. |
| HELD | The premise was true in some world, and no violation was found in this trace. An axiom without a premise is HELD when it was evaluated in some world: `evaluated in N of M worlds`. | Nothing. HELD says nothing about runs that were not recorded. |
| NOT EXERCISED | No world made the premise true. The entry names the first part of the premise that was never met. | Add a test that meets that part. |
| NOT BOUND | The axiom uses a symbol the binding does not declare. The entry lists those symbols. | Bind the symbol, or check its spelling in the theory. |
| NOT EVALUABLE | The formula cannot be read, or a variable has no determined sort. The entry gives the reason. | Fix the formula or the signature. |

### Exit status

| Status | Meaning |
|---|---|
| 0 | No axiom is VIOLATED and the run had no recorder fault. |
| 1 | At least one axiom is VIOLATED. |
| 2 | The check stopped before any verdict. The cause is printed to stderr. |
| 3 | No axiom is VIOLATED, and the run had a recorder fault. |

- Status 1 takes precedence over status 3. A report with a violation still prints the `unreliable` line
  when the run had a recorder fault.
- Status 0 does not mean every axiom was checked. Read the NOT EXERCISED, NOT BOUND and NOT EVALUABLE
  entries.
- On a JDK older than 25, `java -jar` also ends with status 1. That status is not a verdict, and no
  report is printed.

Status 2 has these causes:

- fewer than two arguments;
- the theory file or the trace cannot be read, or a line of the trace is not a record, for example a
  trace cut mid-line;
- the trace does not start with the bound symbols;
- an identifier on two statements, or a `pred`, `func`, `const` or `def` name declared twice;
- a name the binding declares that the theory does not, or that the theory defines by `def`;
- a fact with the wrong number of names;
- an element of a sort the theory does not declare (message: `which the theory does not use`);
- an axiom id on the command line that is not an axiom of the theory.

Status 3 has these causes: a probe that failed, a fact reported outside a world, a class that could not
be instrumented, a function with two values in one world, or a trace that was not closed.

---

# Part II — Verifier (an AI or a person)

## 6. Hunt for a violation

A hunt fixture is a test that drives the code toward breaking an axiom. It needs no assertion: the
checker judges the run. See
[Hunt for a counterexample](docs/business_use_cases.md#hunt-for-a-counterexample).

The sample's hunt fixture,
[BoxOfficeHuntTest](io.proofware.acceptance/src/test/java/io/proofware/acceptance/office/BoxOfficeHuntTest.java):

```java
class BoxOfficeHuntTest {

  @Test
  void blockedSeatBookedTogether() {
    BoxOffice office = new BoxOffice(Set.of("A1"));
    try {
      office.bookTogether(List.of("A1"), "ann");
    } catch (SeatUnavailableException refusedOrNot) {
      // The checker judges the run, not this fixture.
    }
  }
}
```

- Run the hunt fixture in the verification JVM, with the other tests.
- End the test class name with `Test`, `Tests`, `TestCase`, `IT` or `ITCase`. The report then names the
  test of a world as `Class#method`. With any other name the test shows as `?`.

Read a VIOLATED entry line by line. This is `office.A2` from the sample report; the line numbers depend
on the source, and `Ticket#1` on the order the tests run:

```text
office.A2  VIOLATED       in 1 of 6 worlds; first: BoxOfficeHuntTest#blockedSeatBookedTogether
                          t=A1  s=2  k=Ticket#1
                          Blocked at io.proofware.acceptance.office.BoxOffice.<init>:23
                          Issued at io.proofware.acceptance.office.BoxOffice.issue:66
```

1. The number of worlds that violate the axiom, and the test of the first one.
2. The values of the variables under which the axiom is false.
3. Each fact involved, with the code location where its probe ran: the bound method, plus the line of
   the return for an `onReturn` probe. An `onEnter` probe gives no line number.

A violation is not a recorder fault, and it is not a test failure. Read the report's header lines for
recorder faults too: see [§7](#7-know-what-a-run-did-not-check).

## 7. Know what a run did not check

A clean result is no wider than the run. See
[Know what a run did not check](docs/business_use_cases.md#know-what-a-run-did-not-check).

- **NOT EXERCISED.** No test met the named part of the premise. Write a fixture that meets it.
- **NOT BOUND.** The binding does not declare a symbol the axiom uses. Either the binding lacks the
  symbol, or the theory spells it differently. A NOT BOUND entry is not proof of a typo: the sample
  leaves `Refunded` unbound on purpose.
- **Bound symbols never true.** The binding declares a symbol that no world made true. Suspect the
  binding, such as a wrong method or moment, or a missing fixture. An axiom whose premise needs that
  symbol is NOT EXERCISED, as `office.A3` is for `Cancelled`.
- **NOT EVALUABLE.** Fix the formula or the sorts.
- **Exit status 3, or the `unreliable` line.** Facts may be missing, and a missing fact reads as false.
  Fix the recorder faults first, then judge the verdicts.
- **Missing entries.** Count the entries against the `A` statements of the theory. An ignored `A` line
  has no entry.

---

## Limits of a check

A check tells you what a recorded run did, not what the code always does.

- **A run can refute an axiom, never prove one.** HELD means no violation was found in this trace. It
  says nothing about runs that were not recorded. Confidence grows with the distinct situations the
  tests reach, not with the lines they cover. See
  [Explicit non-goals](docs/domain_spec.md#explicit-non-goals).
- **The gaps are reported, not hidden.** NOT EXERCISED, NOT BOUND and the bound symbols never true show
  what a run did not check: see [§7](#7-know-what-a-run-did-not-check). They do not change the exit
  status: it is 0 when no axiom is VIOLATED and the run had no recorder fault
  ([Exit status](#exit-status)). Your build may read the report and fail on them too.
- **A theory is precise, not necessarily right.** An axiom that misstates the intended behaviour is
  checked exactly as written.
- **A binding holds judgement.** It decides which event of the code makes a symbol true. A wrong binding
  can hide a violation, or report one that the code does not have. Review it as you review a theory
  statement.
- **The checker can be wrong too.** A check cannot certify the checker. Keep an independent conventional
  test that runs code with a known defect and expects VIOLATED. In the sample,
  [VerificationRunAcceptanceTest](io.proofware.acceptance/src/test/java/io/proofware/acceptance/office/VerificationRunAcceptanceTest.java)
  expects `office.A2` to be VIOLATED by the known defect in `BoxOffice.bookTogether`.
- **Some lines are skipped without a message.** The checker ignores a line that is not a statement line
  and a `V` line that matches no form. See
  [What the checker does with a mistake](#what-the-checker-does-with-a-mistake) and the
  [Pitfalls](#pitfalls) on malformed `V` lines, tags and spacing.

Have the theory and the binding reviewed independently against the specification, by people or by
agents. Agreement among independent reviewers narrows how they can be read; it makes an error less
probable, not impossible. Hunt fixtures that try to break an axiom ([§6](#6-hunt-for-a-violation)) raise
confidence further.

## Pitfalls

- **`¬P` is absence.** A fact the binding failed to report makes `¬P` true.
- **A missing function value.** When a function has no fact for its arguments, both `=` and `≠` on it
  are false.
- **Function values are names.** A recorded value is text and a numeral is a number, so `price(k) = 5`
  is always false.
- **Numerals, `+`, `<` and `≤` work on states only.** A comparison of names with `<` or `≤` is false. A
  variable compared only with numerals has no sort: give it a place in a fluent.
- **Non-fluents are timeless within a world.** A fact recorded late still counts at earlier states.
- **The states of a world.** A variable of sort `State` takes 0, the order of each fluent fact and the
  order of the world's last fact, not every order.
- **A malformed `const` line.** This is the worst silent risk. A line such as `const vip: Seat`,
  without the space before `:`, matches no form, so `vip` is not a constant. A tag at the end, as in
  `const vip : Seat [X]`, has the same effect. In an axiom `vip` then becomes a quantified variable.
  When the binding does not declare `vip`, the axiom gets a VIOLATED or a HELD for a different axiom
  than the one written, where it should be NOT BOUND. Check `const` lines character by character.
- **Other malformed `V` lines.** A `pred`, `func` or `def` line that does not match is ignored. An axiom
  that uses the name is NOT BOUND, or the check stops with exit status 2 when the binding declares the
  name. The same exit status 2 follows for a malformed `const` line whose name the binding declares. A
  malformed `sort` line usually has no visible effect.
- **A wrong separator can match a form.** `pred Issued ⊆ State x Ticket` with an ASCII `x` declares one
  sort named `State x Ticket`. The axioms that use `Issued` become NOT EVALUABLE, and a violation can
  disappear with exit status 0. `const vip; other : Seat` declares one constant named `vip; other`,
  with the effect of a malformed `const` line.
- **Tags.** Only leading tags are removed. `[FOL] [X]` with a space makes the axiom NOT EVALUABLE. A tag
  at the start of a `V` body makes the line ignored; only `def ` may be followed by tags. A tag at the end
  of a `V` line, after a space, makes the line ignored too. On a `pred` line with `⊆`, it becomes part of
  the last sort name instead. Without a space, `pred P[X]` declares a predicate named `P[X]`.
- **Spacing.** A tab or one space after the identifier makes the line ignored.
- **Unsupported notation.** `P()`, `>`, `≥`, `∀x:S.` and ASCII operators such as `->` or `&` make the
  axiom NOT EVALUABLE.
- **An `∃` in a premise without parentheses** takes the whole implication. The axiom then has no premise
  and can be HELD without being exercised.
- **A name the binding declares that the theory does not** stops the check with exit status 2.
- **A failing probe** is a recorder fault, not a test failure. The code under check goes on as in a
  normal run.
- **Arguments are read when the probe runs.** At return, a parameter the method assigned shows its last
  value.
- **The world stays current on a thread.** A later fact on that thread lands in that world, even from
  another object, until the thread opens another world.
- **One verification JVM per trace file.** A JVM replaces the trace file when it starts.
