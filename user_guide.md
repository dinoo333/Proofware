# Proofware user guide

This guide is for two roles. Part I is for the **Developer** who adopts Proofware: write the model in
Proofware's DSL and a binding, record a verification run, run the checker and read the report. Part II is for the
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

## 1. Write the model

The model is a Java class in test scope. It declares the signature and the axioms with the DSL of the
package `io.proofware.model`, and it returns them from a method with this signature:

```java
public static Model model()
```

The Java compiler checks the sorts and the number of arguments of every symbol, for the widths in the table
below. `Model.of` checks the
rest when the checker calls `model()`.

### Signature

The static methods of `io.proofware.model.Dsl` declare the signature. Each declaration takes an
identifier first and a name second. The identifier names the declaration in a review. The name is what
a binding and a trace use.

| Method | Declares |
|---|---|
| `sort(id, name)` | a sort |
| `pred(id, name)`, `pred(id, name, S1)`, `pred(id, name, S1, S2)`, `pred(id, name, S1, S2, S3)`, `pred(id, name, S1, S2, S3, S4)` | a predicate with zero to four arguments, of the given sorts |
| `func(id, name, S1, R)`, `func(id, name, S1, S2, R)`, `func(id, name, S1, S2, S3, R)` | a function with one to three arguments and a value of sort `R` |
| `constant(id, name, S)` | a constant of sort `S` |
| `def(id, name, body)`, `def(id, name, x, body)`, `def(id, name, x, y, body)`, `def(id, name, x, y, z, body)` | a predicate with zero to three parameters, defined as equivalent to the formula `body` |

- Each sort has a marker type, such as `interface Seat {}`. A `Sort<Seat>` keeps the seats apart from
  the other sorts at compile time.
- `S.var("x")` returns a variable `x` of sort `S`.
- The checker expands a definition where an axiom uses it. A binding never reports it.

### State and fluents

`Dsl.STATE` is the built-in sort of the moments of a world. Its marker type is `State`. A predicate
whose first sort is `STATE` is a fluent, for example `pred("office.V6", "Issued", STATE, TICKET)`. A
fluent holds from the state its fact was recorded in onward. It never becomes false again within a
world. A binding reports a fluent without its state.

In the current checker, a variable of sort `State` takes these values in a world: 0, the order of each
fluent fact, and the order of the world's last fact of any symbol.

A predicate that is not a fluent has no state. Within a world, its fact counts at every state, also at
states before it was recorded.

### Numbers

`Dsl.NAT` is the built-in sort of the natural numbers 0, 1, 2, and so on. Its marker type is `Nat`. No
model may declare a sort named `Nat`. It is a sort of its own: no number is a state, and comparing a
number with a state is rejected. A place of sort `NAT` never makes a predicate a fluent.

- `num(3)` is the number 3. It needs no fact, and means the same in every world.
- `succ(n)` is the number after `n`. It needs no fact. It is never 0, and two different numbers never have
  the same successor.
- `lt(m, n)` says `m` is before `n`, on two numbers as on two states. There is no `≤`: write
  `lt(m, n).or(m.eq(n))`.

```java
Var<Nat> k = NAT.var("k");
// 1 <= k <= size + 1
lt(num(1), k).or(k.eq(num(1))).and(lt(k, succ(size)).or(k.eq(succ(size))))
```

A binding reports a number as its decimal name: digits only, no sign, no leading zero, for example
`"0"` or `"12"`. This holds for a place of sort `NAT`, for the value of a function whose result sort is
`NAT`, and for an element of that sort. A name that is not a natural number in that form stops the check
with exit status 2. It is not a recorder fault.

In each world, a variable of sort `Nat` ranges over the numbers 0 up to B, called the segment. B is the
largest number the world records or the model writes as a numeral, plus the deepest nesting of `succ` that evaluation can
build: `succ(succ(n))` nests twice, and a definition applied to a term counts its body with the term in
place of each parameter, so `Step(succ(m), k)` for `Step(n, k)` defined as `k = succ(n)` nests twice. The segment holds every number from 0 to B, also those no fact
mentions, and a symbol with no fact for a number is false for it. A term may go above B, for example
`succ(n)` for `n` equal to B. Its value is the number, so `lt(n, succ(n))` is true there as well.

The report names the segment of each world, for example `numbers 0..7 in this world`. A verdict over
`Nat` holds for those numbers in the runs recorded, not for all natural numbers. An axiom that quantifies
over numbers with no guard is legal, and has the same limits.

The cap is 1000 on B. When a world needs a number above 1000, the check stops with exit status 2 and the
cause names that number and the cap, for example `world 1 needs the number 1001, which is above the cap of
1000`. A B of 1000 is allowed. A recorded 1000 in a model that writes `succ` needs 1001 and is rejected.
The cap is a parameter of the checker's code, not an option of the command line and not a declaration of
the model.

### Axioms

An axiom is built in this order:

```java
axiom("office.A2").forAll(s, k, t)
    .holds(BLOCKED.of(t).and(ISSUED.of(s, k)).implies(SEAT_OF.of(k).ne(t)))
    .gloss("No ticket is issued for a blocked seat.");
```

`forAll` gives the variables of the leading universal quantifier. `holds` gives the formula. `gloss`
says in words what the axiom says.

### Formulas

| Write | Meaning |
|---|---|
| `P.of(x)`, `P.of(x, y)`, `P.of(x, y, z)`, `P.of(w, x, y, z)`; a predicate without arguments is itself a formula | an atom |
| `f.of(x)`, `f.of(x, y)`, `f.of(x, y, z)` | a function application, a term |
| `a.and(b)`, `and(a, b, …)` | and |
| `a.or(b)`, `or(a, b, …)` | or |
| `a.implies(b)` | implies |
| `a.iff(b)` | if and only if |
| `not(a)` | not |
| `exists(x, a)` | for some `x` |
| `forAll(x, a)` | for every `x` |
| `t.eq(u)`, `t.ne(u)` | equal, not equal |
| `lt(a, b)` | `a` comes before `b`; only on two terms of sort `State` or two terms of sort `Nat` |
| `num(3)`, `succ(n)` | a number, the number after `n`; terms of sort `Nat` |

The method calls group the formula, so no notation needs parentheses or precedence.

### How the checker reads an axiom

The checker reads an axiom as `∀x. premise → conclusion`:

1. The variables of `forAll`, and of any `forAll(...)` formula that follows directly, are the variables.
2. If the rest is an implication, its left side is the premise and its right side the conclusion. When
   the premise is a conjunction, its parts are the conjuncts.
3. If the rest is not an implication, the axiom has no premise.

### Variables

A quantified variable ranges over every individual of its sort in the world. These are the names that
the world's facts carry in places of that sort, and the elements reported for that sort. `State` and
`Nat` are the exceptions described above.

The absence of a fact means the symbol is false. `not(P.of(x))` is true when no fact `P(x)` was
recorded.

### What `Model.of` rejects

`Model.of(declarations, axioms)` throws when the model has one of these mistakes:

- a null part;
- a variable that no quantifier binds;
- one letter with two sorts in one axiom or one definition;
- two declarations or axioms with one identifier;
- two symbols or two sorts with one name, or a sort named `State` or `Nat`;
- a symbol applied to the wrong number or sorts of arguments;
- a comparison of two different sorts, a number against a state included, or `lt` on a sort other than
  `State` or `Nat`;
- the successor of a term that is not a number;
- a quantifier without variables;
- a symbol that the declarations do not list.

The checker then stops with exit status 2 and prints the cause. No verdict is given.

### Example

The sample model is
[OfficeModel](io.proofware.acceptance/src/test/java/io/proofware/acceptance/office/OfficeModel.java).
Its signature:

```java
public static final Sort<Seat> SEAT = sort("office.V2", "Seat");
public static final Sort<Guest> GUEST = sort("office.V3", "Guest");
public static final Sort<Ticket> TICKET = sort("office.V4", "Ticket");
public static final Sort<Request> REQUEST = sort("office.V11", "Request");

/** The seat is never sold. */
public static final Pred1<Seat> BLOCKED = pred("office.V5", "Blocked", SEAT);
/** The ticket has been issued. */
public static final Pred2<State, Ticket> ISSUED = pred("office.V6", "Issued", STATE, TICKET);
/** The seat of a ticket. */
public static final Func1<Ticket, Seat> SEAT_OF = func("office.V7", "seatOf", TICKET, SEAT);
/** The guest of a ticket. */
public static final Func1<Ticket, Guest> GUEST_OF = func("office.V8", "guestOf", TICKET, GUEST);
/** The show has been cancelled. */
public static final Pred1<State> CANCELLED = pred("office.V9", "Cancelled", STATE);
/** The ticket has been refunded. */
public static final Pred2<State, Ticket> REFUNDED =
    pred("office.V10", "Refunded", STATE, TICKET);
/** The seat a guest on the waiting list asks for. */
public static final Func1<Request, Seat> REQUESTED_SEAT =
    func("office.V12", "requestedSeat", REQUEST, SEAT);
```

Its axioms and its `model()` method:

```java
public static final Axiom ONE_TICKET_PER_SEAT = axiom("office.A1").forAll(s, k1, k2)
    .holds(ISSUED.of(s, k1).and(ISSUED.of(s, k2)).and(SEAT_OF.of(k1).eq(SEAT_OF.of(k2)))
        .implies(k1.eq(k2)))
    .gloss("A seat has at most one ticket.");

public static final Axiom NO_TICKET_FOR_BLOCKED_SEAT = axiom("office.A2").forAll(s, k, t)
    .holds(BLOCKED.of(t).and(ISSUED.of(s, k)).implies(SEAT_OF.of(k).ne(t)))
    .gloss("No ticket is issued for a blocked seat.");

public static final Axiom NO_TICKET_AFTER_CANCELLING = axiom("office.A3").forAll(s1, s2, k)
    .holds(CANCELLED.of(s1).and(lt(s1, s2)).and(ISSUED.of(s2, k)).implies(ISSUED.of(s1, k)))
    .gloss("After the show is cancelled, no new ticket is issued.");

public static final Axiom ONLY_ISSUED_TICKET_REFUNDED = axiom("office.A4").forAll(s, k)
    .holds(REFUNDED.of(s, k).implies(ISSUED.of(s, k)))
    .gloss("Only an issued ticket is refunded.");

public static final Axiom NEVER_CANCELLED = axiom("office.A5").forAll(s)
    .holds(not(CANCELLED.of(s)))
    .gloss("The show is never cancelled.");

public static final Axiom NO_REQUEST_FOR_BLOCKED_SEAT = axiom("office.A6").forAll(r)
    .holds(not(BLOCKED.of(REQUESTED_SEAT.of(r))))
    .gloss("No waiting-list request is for a blocked seat.");

public static Model model() {
  return Model.of(
      List.of(SEAT, GUEST, TICKET, REQUEST, BLOCKED, ISSUED, SEAT_OF, GUEST_OF, CANCELLED,
          REFUNDED, REQUESTED_SEAT),
      List.of(ONE_TICKET_PER_SEAT, NO_TICKET_FOR_BLOCKED_SEAT, NO_TICKET_AFTER_CANCELLING,
          ONLY_ISSUED_TICKET_REFUNDED, NEVER_CANCELLED, NO_REQUEST_FOR_BLOCKED_SEAT));
}
```

The variables are fields such as `Var<State> s = STATE.var("s")` and `Var<Ticket> k = TICKET.var("k")`.
`Blocked` is not a fluent, so a blocked seat is blocked at every state of a world. `Issued` and
`Cancelled` are fluents.

## 2. Write a binding

A binding says which events of the code make which symbols true. It holds no formula. It holds
judgement: what counts as the event that makes a symbol true changes verdicts. Review a binding as you
review an axiom.

### The API

You write against five types of the package `io.proofware`:

| Type | Role |
|---|---|
| `Binding` | Your class. Its method `bind(Probes)` declares the bound symbols and registers the probes. |
| `Probes` | `symbols(String...)` declares the bound symbols. `onEnter`, `onReturn` and `onThrow` register a probe for a class and a method. |
| `Probe` | `on(Call, Facts)` reports the facts of one call. |
| `Call` | `self()`, `args()`, `result()`, `thrown()` and `arg(int)`: what the probe sees. |
| `Facts` | `world`, `fact`, `element` and `nameOf`: where the probe reports to. |

### The binding class

- Make it a `public` class with a `public` constructor without arguments. The agent creates it once,
  when the verification run starts. A package-private binding class makes the JVM abort before the run
  starts.
- Put it in test scope.
- Declare every symbol you report with `symbols(...)`. The model must declare each of them, and none may
  be a definition. Otherwise the check stops with exit status 2.

### Probes

- Name a class by its binary name and a method by its simple name. Name a constructor `<init>`.
- A probe runs for every overload of the method name.
- `onEnter` runs a probe when the method is entered. `onReturn` runs it when the method returns normally.
  `onThrow` runs it when the method ends by throwing: an exception leaves the method and reaches its caller.
  A call has one end, a normal return or a throw. A binding that saw a call enter knows it has ended
  when its return probe or its throw probe runs for that call.
- An exception that the method catches is not a throw. An exception that the method replaces by another
  is reported as the other one. A `finally` block that lets the exception through reports it once.
- When a call ends by throwing and the exception passes through several probed methods, each reports in
  the order of the unwinding: the innermost method first. The same exception object is seen at each level.
- `thrown()` is the exception at a throw; null at an entry and at a normal return. The same object, with
  its stack trace and suppressed exceptions, reaches the caller: a probe observes it and never replaces
  it. A probe must not change it.
- `self()` is null for a static method, at the entry of a constructor and at the throw of a constructor.
- A throw of a constructor is reported only after its `super(...)` or `this(...)` call. A throw before
  that call or inside it is not reported, and neither is the end of that call.
- `args()` holds the arguments, primitives boxed. An argument is read when the probe runs, so at return or
  at a throw a parameter the method assigned shows its last value.
- `result()` is the returned value, boxed; null at an entry, at a throw and for a `void` method. It is
  never the thrown exception.
- A call that was entered before the agent instrumented its class, or while the recorder was stopped,
  can end with no entry seen.
- A throw probe runs before the lock of a `synchronized` method is released, as a return probe does.
- A bound method that a probe calls runs no probe. Probes do not run inside probes.

### Worlds

`facts.world(key)` makes the world of `key` current for the reporting thread. The first call with a key
object creates its world. Keys are compared by identity.

The world stays current on that thread until the thread opens another world. A fact reported on a thread
with no current world is dropped and counted. A dropped fact makes the result unreliable.

### Facts and elements

`facts.fact(symbol, names...)` records that a bound symbol holds for the named individuals in the current
world. The number of names depends on the symbol:

- a predicate: one name per sort, in order; a fluent leaves out its state;
- a function: the names of its arguments, then the name of its value;
- a constant: one name, its value.

A name in a place of sort `Nat` is a decimal number: see [Numbers](#numbers).

A fact of an undeclared symbol makes `facts.fact` throw, so the probe fails there and its later facts are
lost. The failed probe is a recorder fault. A fact with the wrong number
of names stops the check with exit status 2.

`facts.element(sort, name)` adds an individual to a sort of the current world when no fact mentions it.
The sort must be one the model declares or uses. Do not report elements of sort `State`. An element of
sort `Nat` is a decimal number.

`facts.nameOf(object)` returns a name such as `Ticket#1`. The same object always gets the same name, and
no other object gets it in this run. The object stays reachable until the run ends. Such names vary
between runs.

A probe that throws does not disturb the code under check, at an entry, a normal return and a throw alike.
Its failure is a recorder fault, and at a throw the original exception still reaches the caller.

### Example

The sample binding,
[OfficeBinding](io.proofware.acceptance/src/test/java/io/proofware/acceptance/office/OfficeBinding.java):

```java
public final class OfficeBinding implements Binding {
  // The class literal loads BoxOffice before the agent instruments it.
  private static final String OFFICE = BoxOffice.class.getName();

  private final Attempts attempts = new Attempts();

  /** Creates the binding. The agent calls this once. */
  public OfficeBinding() {}

  @Override
  public void bind(Probes probes) {
    probes.symbols("Blocked", "Issued", "seatOf", "guestOf", "Cancelled", "requestedSeat",
        "IssuedFor", "Refused");

    probes.onReturn(OFFICE, "<init>", (call, facts) -> {
      facts.world(call.self());
      Set<String> blockedSeats = call.arg(0);
      for (String seat : blockedSeats) {
        facts.fact("Blocked", seat);
      }
    });
    probes.onEnter(OFFICE, "book", (call, facts) -> {
      facts.world(call.self());
      attempts.enter();
    });
    probes.onReturn(OFFICE, "book", (call, facts) -> attempts.end());
    probes.onThrow(OFFICE, "book", (call, facts) -> attempts.refused(facts));
    probes.onEnter(OFFICE, "bookTogether", (call, facts) -> facts.world(call.self()));
    probes.onEnter(OFFICE, "cancel", (call, facts) -> facts.world(call.self()));

    probes.onReturn(OFFICE, "issue", (call, facts) -> {
      Ticket ticket = (Ticket) call.result();
      String name = facts.nameOf(ticket);
      facts.fact("Issued", name);
      facts.fact("seatOf", name, ticket.seat());
      facts.fact("guestOf", name, ticket.guest());
      attempts.issued(facts, name);
    });
    probes.onReturn(OFFICE, "cancel", (call, facts) -> facts.fact("Cancelled"));
  }
}
```

A world is one box office. The return of the constructor and the entry of `book`, `bookTogether` and
`cancel` open the world of the box office. `Refunded` is left unbound on purpose. `requestedSeat` is
declared, but no probe reports it: the box office has no waiting list.

An attempt is one call of `book`. `Attempts` keeps a stack of the open attempts of each thread: the
entry of `book` names an attempt, and the return or the throw of `book` ends it. `Refused(attempt)` is
reported at the throw of `book`, and `IssuedFor(ticket, attempt)` when `issue` returns the ticket during
an open attempt. The axiom `office.A7` reads both.

## 3. Attach the agent

Start the verification JVM with this option:

```text
-javaagent:<core jar>=<binding class>,<trace file>
```

- The binding class must be on the class path of the JVM. Otherwise the JVM does not start.
- The trace file is created, or replaced when it exists. Its directory is created when needed.
- The trace is closed when the JVM ends.
- Use one verification JVM per trace file.

The acceptance pom shows the pattern. Its execution `run-defect` runs the tests and the hunt fixture
with the agent. Its execution `check` runs later, without the agent. Each trace name carries
`maven.build.timestamp`, so a check never reads a trace an earlier build left. The excerpt leaves out
the executions `run-clean` and `run-faulty` (2 and 3), which record the same tests with other
bindings:

```xml
                    <!-- 1. The sample's tests and hunt fixture, with the agent and OfficeBinding: a run with a violation. -->
                    <execution>
                        <id>run-defect</id>
                        <goals>
                            <goal>integration-test</goal>
                        </goals>
                        <configuration>
                            <includes>
                                <include>**/BoxOfficeTest.java</include>
                                <include>**/BoxOfficeHuntTest.java</include>
                            </includes>
                            <argLine>-javaagent:${proofware.agent}=io.proofware.acceptance.office.OfficeBinding,${proofware.trace.defect}</argLine>
                            <summaryFile>${failsafe.defect.summary}</summaryFile>
                        </configuration>
                    </execution>
                    <!-- 4. The acceptance tests on the finished traces, without the agent. -->
                    <execution>
                        <id>check</id>
                        <goals>
                            <goal>integration-test</goal>
                        </goals>
                        <configuration>
                            <includes>
                                <include>**/*AcceptanceTest.java</include>
                            </includes>
                            <systemPropertyVariables>
                                <proofware.trace.defect>${proofware.trace.defect}</proofware.trace.defect>
                                <proofware.trace.clean>${proofware.trace.clean}</proofware.trace.clean>
                                <proofware.trace.faulty>${proofware.trace.faulty}</proofware.trace.faulty>
                                <proofware.agent>${proofware.agent}</proofware.agent>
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
java -cp <core jar>:<model classes> io.proofware.check.Main <model class> <trace file> [axiom id ...]
```

- `<model classes>` is the directory or JAR that holds the compiled model class, such as
  `target/test-classes`.
- `<model class>` is the binary name of the model class. The checker loads it and calls its `model()`
  method.
- `java -jar` ignores the class path, so it cannot load a model class. Use `-cp` and the class name
  `io.proofware.check.Main`.

The checker loads the model class only. It loads no class of the code under check and no binding,
unless the model class refers to them. See
[architecture.md §2](docs/architecture.md#border-checker-process).

**Axiom ids.** When you name axiom ids, only those axioms get an entry. The verdict counts and the exit
status cover only those axioms, and the report gives no sign of the selection. An id that is not an
axiom of the model stops the check with exit status 2.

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
5. `world N: numbers 0..B in this world`, once for each world, when the model uses sort `Nat`; a model
   without it has no such line.
6. `verdicts: …`, the count of each verdict.
7. `result: N violated`, or `result: no violation found in this trace`.
8. `result: unreliable, because the run had a recorder fault`, when the run had one.

Then comes one entry per axiom, in the order of the model. NOT BOUND entries come last, after a
blank line.

### Verdicts

See the verdict terms in [domain_spec.md §2](docs/domain_spec.md#2-ubiquitous-language).

| Verdict | Meaning | What to do |
|---|---|---|
| VIOLATED | Some world has values under which the axiom is false. The entry names the test of the first such world, the values and the code location of each fact involved. | Fix the code, the model or the binding. |
| HELD | The premise was true in some world, and no violation was found in this trace. An axiom without a premise is HELD when it was evaluated in some world: `evaluated in N of M worlds`. | Nothing. HELD says nothing about runs that were not recorded. |
| NOT EXERCISED | No world made the premise true. The entry names the first part of the premise that was never met. An axiom without a premise is NOT EXERCISED when no world gave a value to every variable of its leading universal quantifiers: `no world gives the variables a value`. | Add a test that meets that part, or that gives those variables values. |
| NOT BOUND | The axiom uses a symbol the binding does not declare. The entry lists those symbols. | Bind the symbol, or check its spelling in the model. |

### Exit status

| Status | Meaning |
|---|---|
| 0 | No axiom is VIOLATED and the run had no recorder fault. |
| 1 | At least one axiom is VIOLATED. |
| 2 | The check stopped before any verdict. The cause is printed to stderr. |
| 3 | No axiom is VIOLATED, and the run had a recorder fault. |
| 4 | The input can be used, no axiom is VIOLATED, and the machine report could not be written. The cause is printed to stderr. |

The precedence is 2, then 1, then 4, then 3, then 0.

- Status 1 takes precedence over status 3. A report with a violation still prints the `unreliable` line
  when the run had a recorder fault.
- Status 0 does not mean every axiom was checked. Read the NOT EXERCISED and NOT BOUND entries.
- On a JDK older than 25, `java` also ends with status 1. That status is not a verdict, and no report is
  printed.

Status 2 has these causes:

- fewer than two arguments;
- the model class cannot be loaded, has no `public static` method `model()`, or its `model()` throws,
  returns null or returns no `Model`;
- `Model.of` rejects the model (message: `the model is rejected: …`); see
  [What `Model.of` rejects](#what-modelof-rejects);
- the trace cannot be read, or a line of the trace is not a record, for example a trace cut mid-line;
- the trace does not start with the bound symbols;
- a name the binding declares that the model does not, or that the model defines by `def`;
- a fact with the wrong number of names;
- a name that is not a natural number in decimal form in a place of sort `Nat`, as a fact, a function value
  or an element;
- a world that needs a number above the cap of 1000 (message: `which is above the cap of 1000`);
- an element of a sort the model does not use (message: `which the model does not use`);
- an axiom id on the command line that is not an axiom of the model.

Status 3 has these causes: a probe that failed, a fact reported outside a world, a class that could not
be instrumented, a function with two values in one world, or a trace that was not closed.

### Machine report

Every run of the checker writes the report a second time, as a machine report for a build, CI or a tool.

- **Place.** `target/proofware-reports/<yyyyMMdd-HHmmssSSS>-<pid>-report.csv`. `target` is in the working
  directory of the checker. The time is UTC, and the pid is the checker's process id. No option changes the
  place. Earlier reports are kept; `mvn clean` removes them.
- **Path.** After the file is in place, the last line on stderr is `machine report: <absolute path>`. Read
  the report of this run from that path. When no such line is printed, the run wrote no machine report.
  Cause lines begin with `usage: ` or `proofware: `.
- **Partial files.** The checker writes a temporary file whose name does not end in `-report.csv`, then
  renames it atomically. A file named `*-report.csv` is therefore complete.
- **Write failure.** When the file cannot be written, stderr gets
  `proofware: cannot write the machine report: <cause>`, no path is printed and the exit status follows the
  table above. A working directory whose path holds a line break is such a failure.

Each line is one row, and the first field names the row:

| Row | Fields after the name |
|---|---|
| `exit status` | the exit status: 0, 1, 2 or 3 |
| `cause` | the cause printed on stderr; only on status 2, which has no other row |
| `trace` | `closed` or `not closed` |
| `worlds` | the count of worlds |
| `facts dropped outside a world` | the count; only when the trace was closed |
| `probe failures` | the count; only when the trace was closed |
| `recorder fault` | one fault; one row each |
| `bound symbol` | one bound symbol; one row each |
| `bound symbol never true` | one symbol; one row each |
| `segment` | a world number and its segment, as `numbers 0..B in this world`; one row per world, only when the model uses sort `Nat` |
| `verdict count` | a verdict, as `VIOLATED`, `HELD`, `NOT EXERCISED` or `NOT BOUND`, and its count |
| `violation found` | `true` or `false` |
| `result unreliable` | `true` or `false` |
| `axiom` | the axiom id, its verdict and its detail lines, one field each; one row per axiom, in model order |

The file is UTF-8. It is not RFC 4180 CSV: no field is quoted. Fields are separated by `,` and rows end with
a line feed. Within a field, a comma is written `\,`, a backslash `\\`, a line feed `\n` and a carriage
return `\r`. To read a field, take each `\` together with the next character.

### Example

This is a check of the box office sample, the model of §1 and the binding of §2. The code under check
is [BoxOffice.java](io.proofware.acceptance/src/main/java/io/proofware/acceptance/office/BoxOffice.java). Its
`bookTogether` method holds a defect on purpose: it does not refuse a blocked seat.

The verification run of §3 runs `BoxOfficeTest` and `BoxOfficeHuntTest` with the agent. The first lines of
its trace:

```text
{"t":"bound","symbols":["Blocked","Issued","seatOf","guestOf","Cancelled"]}
{"t":"world","w":1,"test":"BoxOfficeHuntTest#blockedSeatBookedTogether"}
{"t":"fact","w":1,"seq":1,"p":"Blocked","a":["A1"],"at":"io.proofware.acceptance.office.BoxOffice.<init>:23"}
{"t":"fact","w":1,"seq":2,"p":"Issued","a":["Ticket#1"],"at":"io.proofware.acceptance.office.BoxOffice.issue:66"}
{"t":"fact","w":1,"seq":3,"p":"seatOf","a":["Ticket#1","A1"],"at":"io.proofware.acceptance.office.BoxOffice.issue:66"}
```

Run the checker on that trace:

```sh
java -cp <core jar>:io.proofware.acceptance/target/test-classes \
     io.proofware.check.Main \
     io.proofware.acceptance.office.OfficeModel \
     "$(ls -t io.proofware.acceptance/target/proofware/run-defect-*.jsonl | head -1)"
```

The report:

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

The exit status is 1. Read it like this:

- `office.A2` is VIOLATED. Seat `A1` is blocked, and `Ticket#1` was issued for it. The entry names the
  test and the code location of each fact. This is the defect in `bookTogether`.
- `office.A1` is HELD. Its premise was true in 5 worlds, and no violation was found in this trace.
- `office.A3` is NOT EXERCISED. No test cancels the show, so `Cancelled(s1)` is never true.
  `Cancelled` is also listed as a bound symbol never true in any world.
- `office.A4` is NOT BOUND. The binding does not declare `Refunded`.
- `office.A5` has no premise. It is HELD. It was evaluated in all 6 worlds, and the show is not cancelled
  in any of them.
- `office.A6` has no premise. It is NOT EXERCISED. The box office has no waiting list, so no world gives
  a value to its variable `r` of sort `Request`. `requestedSeat` is also listed as a bound symbol never
  true in any world.
- `office.A7` is HELD. A probe on the throw of `book` reported `Refused` in 2 worlds, and no ticket was
  issued during those attempts. Without `onThrow` the premise could not be reported.

To check one axiom only, add its id after the trace file: `… io.proofware.acceptance.office.OfficeModel
<trace file> office.A2`.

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
   the return for an `onReturn` probe and the first line of the method for an `onThrow` probe, not the
   line that threw. An `onEnter` probe gives no line number.

A violation is not a recorder fault, and it is not a test failure. Read the report's header lines for
recorder faults too: see [§7](#7-know-what-a-run-did-not-check).

## 7. Know what a run did not check

A clean result is no wider than the run. See
[Know what a run did not check](docs/business_use_cases.md#know-what-a-run-did-not-check).

- **NOT EXERCISED.** No test met the named part of the premise. Write a fixture that meets it. For an
  axiom without a premise, write a fixture that gives a value to every variable of its leading
  universal quantifiers.
- **NOT BOUND.** The binding does not declare a symbol the axiom uses. Either the binding lacks the
  symbol, or the model spells it differently. A NOT BOUND entry is not proof of a typo: the sample
  leaves `Refunded` unbound on purpose.
- **Bound symbols never true.** The binding declares a symbol that no world made true. Suspect the
  binding, such as a wrong method or moment, or a missing fixture. An axiom whose premise needs that
  symbol is NOT EXERCISED, as `office.A3` is for `Cancelled`.
- **Exit status 3, or the `unreliable` line.** Facts may be missing, and a missing fact reads as false.
  Fix the recorder faults first, then judge the verdicts.
- **Missing entries.** Only the axioms passed to `Model.of` get an entry. An axiom constant left out of
  that list is not checked.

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
- **A model is precise, not necessarily right.** An axiom that misstates the intended behaviour is
  checked exactly as written.
- **A binding holds judgement.** It decides which event of the code makes a symbol true. A wrong binding
  can hide a violation, or report one that the code does not have. Review it as you review an axiom.
- **The checker can be wrong too.** A check cannot certify the checker. Keep an independent conventional
  test that runs code with a known defect and expects VIOLATED. In the sample,
  [VerificationRunAcceptanceTest](io.proofware.acceptance/src/test/java/io/proofware/acceptance/office/VerificationRunAcceptanceTest.java)
  expects `office.A2` to be VIOLATED by the known defect in `BoxOffice.bookTogether`.

Have the model and the binding reviewed independently against the specification, by people or by
agents. Agreement among independent reviewers narrows how they can be read; it makes an error less
probable, not impossible. Hunt fixtures that try to break an axiom ([§6](#6-hunt-for-a-violation)) raise
confidence further.

## Pitfalls

- **`not(P)` is absence.** A fact the binding failed to report makes `not(P)` true.
- **A missing function value.** When a function has no fact for its arguments, `eq`, `ne` and `lt` on it
  are false.
- **Numbers stop at B.** A quantifier over `Nat` ranges over 0..B of the world only. A verdict says
  nothing about larger numbers. Read the `numbers 0..B in this world` line of the report.
- **Non-fluents are timeless within a world.** A fact recorded late still counts at earlier states.
- **The states of a world.** A variable of sort `State` takes 0, the order of each fluent fact and the
  order of the world's last fact, not every order.
- **An axiom without a premise.** When the formula under `forAll` is not an implication, the axiom has
  no premise. It is HELD when it was evaluated in some world, whatever the facts of that world.
  An `exists(x, a.implies(b))` has no premise; `exists(x, a).implies(b)` has one.
- **A name the binding declares that the model does not** stops the check with exit status 2. The names
  are compared with the second argument of each declaration, not with the Java field name.
- **A failing probe** is a recorder fault, not a test failure. The code under check goes on as in a
  normal run.
- **Arguments are read when the probe runs.** At return, a parameter the method assigned shows its last
  value.
- **The world stays current on a thread.** A later fact on that thread lands in that world, even from
  another object, until the thread opens another world.
- **One verification JVM per trace file.** A JVM replaces the trace file when it starts.
