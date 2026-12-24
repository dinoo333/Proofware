package io.proofware.check;

import static io.proofware.model.Dsl.NAT;
import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.lt;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static io.proofware.model.Dsl.succ;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.proofware.model.Model;
import io.proofware.model.Nat;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import io.proofware.trace.TraceReader;
import io.proofware.trace.TraceRecord;
import io.proofware.trace.TraceWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
  private static final String SITE = "shop.Till.act:1";
  private static final String SHOP = ShopModel.class.getName();
  private static final long PID = 42;
  static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-18T12:34:56.789Z"), ZoneOffset.UTC);
  private static final List<List<String>> ROWS = List.of(List.of("exit status", "0"));

  @TempDir
  Path directory;

  private final ByteArrayOutputStream out = new ByteArrayOutputStream();
  private final ByteArrayOutputStream err = new ByteArrayOutputStream();
  private Path trace;

  /** The model class of these tests. */
  public static final class ShopModel {
    private ShopModel() {}

    /** Returns the model. */
    public static Model model() {
      Sort<Order> order = sort("shop.V2", "Order");
      Pred2<State, Order> paid = pred("shop.V3", "Paid", STATE, order);
      Pred2<State, Order> shipped = pred("shop.V4", "Shipped", STATE, order);
      Var<State> s = STATE.var("s");
      Var<Order> o = order.var("o");
      return Model.of(List.of(order, paid, shipped), List.of(axiom("shop.A1").forAll(s, o)
          .holds(shipped.of(s, o).implies(paid.of(s, o))).gloss("Only a paid order is shipped.")));
    }
  }

  /** A model class with a number: every size is before its successor. */
  public static final class NumberModel {
    private NumberModel() {}

    /** Returns the model. */
    public static Model model() {
      Sort<Order> order = sort("num.V1", "Order");
      Pred2<Order, Nat> size = pred("num.V2", "Size", order, NAT);
      Var<Order> o = order.var("o");
      Var<Nat> n = NAT.var("n");
      return Model.of(List.of(order, size), List.of(axiom("num.A1").forAll(o, n)
          .holds(size.of(o, n).implies(lt(n, succ(n)))).gloss("A size is before its successor.")));
    }
  }

  /** A class without {@code model()}. */
  public static final class NoModel {
    private NoModel() {}
  }

  /** A model class whose {@code model()} throws. */
  public static final class FailingModel {
    private FailingModel() {}

    /** Throws. */
    public static Model model() {
      throw new IllegalStateException("boom");
    }
  }

  /** A model class whose {@code model()} returns null. */
  public static final class NullModel {
    private NullModel() {}

    /** Returns null. */
    public static Model model() {
      return null;
    }
  }

  /** A class whose {@code model()} returns something else than a model. */
  public static final class TextModel {
    private TextModel() {}

    /** Returns text. */
    public static String model() {
      return "∀s,o. Shipped(s,o) → Paid(s,o)";
    }
  }

  /** A model class whose axiom uses a symbol the model does not declare. */
  public static final class UndeclaredSymbolModel {
    private UndeclaredSymbolModel() {}

    /** Returns a model that is rejected when it is built. */
    public static Model model() {
      Sort<Order> order = sort("shop.V2", "Order");
      Pred2<State, Order> paid = pred("shop.V3", "Paid", STATE, order);
      Var<State> s = STATE.var("s");
      Var<Order> o = order.var("o");
      return Model.of(List.of(order), List.of(axiom("shop.A1").forAll(s, o)
          .holds(paid.of(s, o)).gloss("Every order is paid.")));
    }
  }

  /** A model class whose model has a variable that no quantifier binds. */
  public static final class UnboundVariableModel {
    private UnboundVariableModel() {}

    /** Returns a model that is rejected when it is built. */
    public static Model model() {
      Sort<Order> order = sort("shop.V2", "Order");
      Pred2<State, Order> paid = pred("shop.V3", "Paid", STATE, order);
      Var<State> s = STATE.var("s");
      return Model.of(List.of(order, paid), List.of(axiom("shop.A1").forAll(s)
          .holds(paid.of(s, order.var("o"))).gloss("Every order is paid.")));
    }
  }

  private interface Order {}

  @BeforeEach
  void nameTheTrace() {
    trace = directory.resolve("trace.jsonl");
  }

  private void writeTheTrace(TraceRecord... records) throws IOException {
    try (TraceWriter writer = new TraceWriter(trace)) {
      writer.write(new TraceRecord.Bound(List.of("Paid", "Shipped")));
      writer.write(new TraceRecord.WorldOpened(1, "ShopTest#ships"));
      for (TraceRecord record : records) {
        writer.write(record);
      }
    }
  }

  private void writeTheNumberTrace(TraceRecord... records) throws IOException {
    try (TraceWriter writer = new TraceWriter(trace)) {
      writer.write(new TraceRecord.Bound(List.of("Size")));
      writer.write(new TraceRecord.WorldOpened(1, "NumberTest#sizes"));
      for (TraceRecord record : records) {
        writer.write(record);
      }
      writer.write(new TraceRecord.End(0, 0));
    }
  }

  private int run(String... arguments) {
    return runIn(directory.resolve("base"), arguments);
  }

  private int runIn(Path base, String... arguments) {
    return Main.run(arguments, new PrintStream(out, true, StandardCharsets.UTF_8),
        new PrintStream(err, true, StandardCharsets.UTF_8), base, CLOCK, PID);
  }

  private Path reports() {
    return directory.resolve("base/target/proofware-reports").toAbsolutePath();
  }

  /** The machine report the {@code n}th run of a test writes: one millisecond after the last. */
  private Path report(int n) {
    return reports().resolve(MachineReport.name(CLOCK.millis() + n - 1, PID));
  }

  private String pathLine(int n) {
    return "machine report: " + report(n);
  }

  /** Asserts the last error line names the one report the run added, and returns its rows. */
  private List<List<String>> lastReport(int n) throws IOException {
    List<String> lines = printed(err).lines().toList();
    assertThat(lines.getLast()).isEqualTo(pathLine(n));
    assertThat(files(reports())).hasSize(n).contains(report(n).getFileName()
        .toString()).allMatch(name -> name.endsWith(MachineReport.SUFFIX));
    return read(report(n));
  }

  /** The rows a machine report must hold for {@code report}, read from the Report itself. */
  private static List<List<String>> expected(Report report, int status) {
    List<List<String>> rows = new ArrayList<>();
    rows.add(List.of("exit status", Integer.toString(status)));
    rows.add(List.of("trace", report.closed() ? "closed" : "not closed"));
    rows.add(List.of("worlds", Integer.toString(report.worlds())));
    if (report.closed()) {
      rows.add(List.of("facts dropped outside a world", Integer.toString(report.dropped())));
      rows.add(List.of("probe failures", Integer.toString(report.probeFailures())));
    }
    report.faults().forEach(fault -> rows.add(List.of("recorder fault", fault)));
    report.bound().forEach(symbol -> rows.add(List.of("bound symbol", symbol)));
    report.neverTrue().forEach(symbol -> rows.add(List.of("bound symbol never true", symbol)));
    new TreeMap<>(report.segments()).forEach((world, top) -> rows.add(
        List.of("segment", Integer.toString(world), "numbers 0.." + top + " in this world")));
    for (Verdict verdict : Verdict.values()) {
      long count = report.entries().stream().filter(entry -> entry.verdict() == verdict).count();
      rows.add(List.of("verdict count", verdict.label(), Long.toString(count)));
    }
    rows.add(List.of("violation found", Boolean.toString(report.violated())));
    rows.add(List.of("result unreliable", Boolean.toString(report.unreliable())));
    for (Report.Entry entry : report.entries()) {
      List<String> row = new ArrayList<>(List.of("axiom", entry.id(), entry.verdict().label()));
      row.addAll(entry.lines());
      rows.add(row);
    }
    return rows;
  }

  /** Runs a check and asserts its machine report holds the same Report and the exit status. */
  private void assertMachineReportOfTheRun(int expectedStatus, String... named) throws IOException {
    String[] arguments = new String[named.length + 2];
    arguments[0] = SHOP;
    arguments[1] = trace.toString();
    System.arraycopy(named, 0, arguments, 2, named.length);
    Report same = Checker.check(ShopModel.model(), TraceReader.read(trace), Set.of(named));

    int status = run(arguments);

    assertThat(status).isEqualTo(expectedStatus);
    assertThat(printed(out)).isEqualTo(same.text());
    assertThat(printed(err)).isEqualTo(pathLine(1) + System.lineSeparator());
    assertThat(lastReport(1)).isEqualTo(expected(same, status));
  }

  /** Puts a non-empty directory where the next report of this test would go, so the move fails. */
  private void occupyTheNextName(int n) throws IOException {
    Files.createDirectories(report(n).resolve("content"));
  }

  private void assertNotWritten(int status, int expectedStatus) throws IOException {
    assertThat(status).isEqualTo(expectedStatus);
    assertThat(printed(err).lines()).noneMatch(line -> line.startsWith("machine report: "))
        .anyMatch(line -> line.startsWith("proofware: cannot write the machine report: "));
    assertThat(files(reports()))
        .containsExactly(report(1).getFileName().toString(), report(2).getFileName().toString());
    assertThat(read(report(1))).isNotEmpty();
  }

  private String printed(ByteArrayOutputStream stream) {
    return stream.toString(StandardCharsets.UTF_8);
  }

  @Test
  void violationGivesExitStatusOne() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Shipped", List.of("o1"), SITE),
        new TraceRecord.End(0, 0));

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.VIOLATED).isEqualTo(1);
    assertThat(printed(out)).contains("result: 1 violated\n")
        .contains("shop.A1  VIOLATED       in 1 of 1 worlds; first: ShopTest#ships\n");
    assertThat(printed(err)).isEqualTo(pathLine(1) + System.lineSeparator());
  }

  @Test
  void cleanTraceGivesExitStatusZeroAndClaimsNoProof() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Paid", List.of("o1"), SITE),
        new TraceRecord.Fact(1, 2, "Shipped", List.of("o1"), SITE),
        new TraceRecord.End(0, 0));

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.NO_VIOLATION).isZero();
    assertThat(printed(out)).contains("result: no violation found in this trace\n")
        .contains("shop.A1  HELD           premise true in 1 of 1 worlds\n");
    assertThat(printed(out).toLowerCase()).doesNotContain("proven").doesNotContain("proved")
        .doesNotContain("conform");
  }

  @Test
  void recorderFaultGivesExitStatusThree() throws IOException {
    writeTheTrace(new TraceRecord.Fault("probe failed at return shop.Till ship: boom"),
        new TraceRecord.Fact(1, 1, "Paid", List.of("o1"), SITE),
        new TraceRecord.End(0, 1));

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.UNRELIABLE).isEqualTo(3);
    assertThat(printed(out))
        .contains("recorder fault: probe failed at return shop.Till ship: boom\n")
        .contains("1 probe failures")
        .contains("result: no violation found in this trace\n")
        .contains("result: unreliable, because the run had a recorder fault\n")
        .contains("0 VIOLATED");
  }

  @Test
  void violationIsSignalledBeforeRecorderFault() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Shipped", List.of("o1"), SITE));

    assertThat(run(SHOP, trace.toString())).isEqualTo(Main.VIOLATED);
  }

  @Test
  void namedAxiomsOnlyAreChecked() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    assertThat(run(SHOP, trace.toString(), "shop.A1")).isZero();
    assertThat(run(SHOP, trace.toString(), "shop.A7")).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).contains("proofware: the model has no axiom shop.A7");
    assertThat(printed(out)).doesNotContain("shop.A7");
  }

  @Test
  void modelClassThatCannotBeLoadedGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    int status = run("io.proofware.check.NoSuchModel", trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE).isEqualTo(2);
    assertThat(printed(err))
        .startsWith("proofware: cannot load the model class io.proofware.check.NoSuchModel: ");
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void classThatProvidesNoModelGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    assertThat(run(NoModel.class.getName(), trace.toString())).isEqualTo(Main.UNREADABLE);
    assertThat(run(FailingModel.class.getName(), trace.toString())).isEqualTo(Main.UNREADABLE);
    assertThat(run(NullModel.class.getName(), trace.toString())).isEqualTo(Main.UNREADABLE);
    assertThat(run(TextModel.class.getName(), trace.toString())).isEqualTo(Main.UNREADABLE);

    assertThat(printed(err).lines()).containsExactly(
        "proofware: " + NoModel.class.getName() + " has no public static model() method",
        pathLine(1),
        "proofware: " + FailingModel.class.getName()
            + ".model() failed: java.lang.IllegalStateException: boom",
        pathLine(2),
        "proofware: " + NullModel.class.getName() + ".model() returned null",
        pathLine(3),
        "proofware: " + TextModel.class.getName()
            + ".model() returned a java.lang.String, not a model",
        pathLine(4));
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void rejectedModelGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    int status = run(UnboundVariableModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).isEqualTo("proofware: the model is rejected: variable o is not "
        + "bound by a quantifier in axiom shop.A1" + System.lineSeparator()
        + pathLine(1) + System.lineSeparator());
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void modelUsingUndeclaredSymbolGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    int status = run(UndeclaredSymbolModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).isEqualTo("proofware: the model is rejected: axiom shop.A1 uses "
        + "Paid, which the model does not declare" + System.lineSeparator()
        + pathLine(1) + System.lineSeparator());
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void malformedTraceGivesExitStatusTwo() throws IOException {
    Files.writeString(trace, "this is not a trace\n");

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).startsWith("proofware: line 1: ");
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void traceLineNestedTooDeepGivesExitStatusTwoAndNoStackTrace() throws IOException {
    Files.writeString(trace, "{\"t\":\"fact\",\"w\":1,\"seq\":1,\"p\":\"x\",\"a\":"
        + "[".repeat(100000) + "],\"at\":\"x\"}\n");

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).startsWith("proofware: line 1: nesting is deeper than 8 levels");
    assertThat(printed(out)).isEmpty();
    assertThat(lastReport(1)).containsExactly(List.of("exit status", "2"),
        List.of("cause", printed(err).lines().findFirst().orElseThrow()));
  }

  @Test
  void traceNumberBeyondAnIntGivesExitStatusTwoNamingTheLineAndTheKey() throws IOException {
    Files.writeString(trace, "{\"t\":\"bound\",\"symbols\":[]}\n"
        + "{\"t\":\"world\",\"w\":99999999999,\"test\":\"T#t\"}\n");

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).startsWith("proofware: line 2: \"w\" is a number that cannot be read");
    assertThat(printed(out)).isEmpty();
    assertThat(lastReport(1)).containsExactly(List.of("exit status", "2"),
        List.of("cause", printed(err).lines().findFirst().orElseThrow()));
  }

  @Test
  void missingArgumentsGiveExitStatusTwo() {
    assertThat(run(SHOP)).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).startsWith("usage: ");
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void machineReportOfCleanRunHoldsTheReportAndExitStatusZero() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Paid", List.of("o1"), SITE),
        new TraceRecord.Fact(1, 2, "Shipped", List.of("o1"), SITE),
        new TraceRecord.End(0, 0));

    assertMachineReportOfTheRun(Main.NO_VIOLATION);
  }

  @Test
  void machineReportOfViolationHoldsTheReportAndExitStatusOne() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Shipped", List.of("o, \\1\nx"), SITE),
        new TraceRecord.End(0, 0));

    assertMachineReportOfTheRun(Main.VIOLATED);
  }

  @Test
  void machineReportOfRecorderFaultHoldsTheReportAndExitStatusThree() throws IOException {
    writeTheTrace(new TraceRecord.Fault("probe failed at return shop.Till ship: boom, again"),
        new TraceRecord.Fact(1, 1, "Paid", List.of("o1"), SITE),
        new TraceRecord.End(2, 1));

    assertMachineReportOfTheRun(Main.UNRELIABLE);
  }

  @Test
  void machineReportOfAnUnclosedTraceHoldsTheReportAndExitStatusOne() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Shipped", List.of("o1"), SITE));

    assertMachineReportOfTheRun(Main.VIOLATED);
  }

  @Test
  void machineReportOfNamedAxiomsHoldsOnlyTheirVerdicts() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    assertMachineReportOfTheRun(Main.NO_VIOLATION, "shop.A1");
  }

  @Test
  void machineReportKeepsRecorderFaultsApartFromViolations() throws IOException {
    writeTheTrace(new TraceRecord.Fault("probe failed at return shop.Till ship: boom"),
        new TraceRecord.End(0, 0));

    assertThat(run(SHOP, trace.toString())).isEqualTo(Main.UNRELIABLE);

    List<List<String>> rows = lastReport(1);
    assertThat(rows).contains(List.of("exit status", "3"),
        List.of("recorder fault", "probe failed at return shop.Till ship: boom"),
        List.of("violation found", "false"), List.of("result unreliable", "true"),
        List.of("verdict count", "VIOLATED", "0"));
    assertThat(rows).noneMatch(row -> row.contains("proven") || row.contains("proved"));
  }

  @Test
  void machineReportOfUnusableInputStatesTheCauseAndNoVerdict() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));
    Files.writeString(directory.resolve("malformed.jsonl"), "this is not a trace\n");

    assertThat(run(SHOP)).isEqualTo(Main.UNREADABLE);
    assertThat(run(SHOP, directory.resolve("absent.jsonl").toString()))
        .isEqualTo(Main.UNREADABLE);
    assertThat(run(SHOP, directory.resolve("malformed.jsonl").toString()))
        .isEqualTo(Main.UNREADABLE);
    assertThat(run(NoModel.class.getName(), trace.toString())).isEqualTo(Main.UNREADABLE);

    List<String> lines = printed(err).lines().toList();
    assertThat(lines).hasSize(8);
    for (int n = 1; n <= 4; n++) {
      String cause = lines.get(2 * n - 2);
      assertThat(lines.get(2 * n - 1)).isEqualTo(pathLine(n));
      assertThat(read(report(n)))
          .containsExactly(List.of("exit status", "2"), List.of("cause", cause));
    }
    assertThat(lines.get(0)).startsWith("usage: ");
    assertThat(lines.get(2)).startsWith("proofware: cannot read ");
    assertThat(lines.get(4)).startsWith("proofware: line 1: ");
    assertThat(lines.get(6)).endsWith("has no public static model() method");
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void unwritableMachineReportOfUnusableInputGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));
    run(SHOP, trace.toString());
    occupyTheNextName(2);
    err.reset();

    assertNotWritten(run(SHOP), Main.UNREADABLE);
  }

  @Test
  void unwritableMachineReportOfViolationGivesExitStatusOne() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Shipped", List.of("o1"), SITE),
        new TraceRecord.End(0, 0));
    run(SHOP, trace.toString());
    occupyTheNextName(2);
    err.reset();

    assertNotWritten(run(SHOP, trace.toString()), Main.VIOLATED);
  }

  @Test
  void unwritableMachineReportOfRecorderFaultGivesExitStatusFour() throws IOException {
    writeTheTrace(new TraceRecord.Fault("probe failed at return shop.Till ship: boom"),
        new TraceRecord.End(0, 1));
    run(SHOP, trace.toString());
    occupyTheNextName(2);
    err.reset();

    assertNotWritten(run(SHOP, trace.toString()), Main.MACHINE_REPORT_NOT_WRITTEN);
  }

  @Test
  void unwritableMachineReportOfCleanRunGivesExitStatusFour() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));
    run(SHOP, trace.toString());
    final byte[] earlier = Files.readAllBytes(report(1));
    occupyTheNextName(2);
    out.reset();
    err.reset();

    int status = run(SHOP, trace.toString());

    assertNotWritten(status, Main.MACHINE_REPORT_NOT_WRITTEN);
    assertThat(status).isEqualTo(4);
    assertThat(printed(err).lines()).hasSize(1);
    assertThat(printed(out)).contains("result: no violation found in this trace\n");
    assertThat(Files.readAllBytes(report(1))).isEqualTo(earlier);
    assertThat(report(2)).isDirectory();
  }

  @Test
  void workingDirectoryHoldingLineBreakGivesExitStatusFour() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    int status = runIn(directory.resolve("line\nbreak"), SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.MACHINE_REPORT_NOT_WRITTEN);
    assertThat(printed(err).lines()).containsExactly("proofware: cannot write the machine "
        + "report: java.io.IOException: its path holds a line break: "
        + MachineReport.escape(directory.resolve("line\nbreak/target/proofware-reports")
            .toAbsolutePath().toString()));
    assertThat(directory.resolve("line\nbreak")).doesNotExist();
  }

  /** Reads a machine report: rows split on line feeds, fields on unescaped commas. */
  static List<List<String>> read(Path file) throws IOException {
    String text = Files.readString(file, StandardCharsets.UTF_8);
    assertThat(text).endsWith("\n");
    List<List<String>> rows = new ArrayList<>();
    for (String line : text.substring(0, text.length() - 1).split("\n", -1)) {
      List<String> row = new ArrayList<>();
      StringBuilder field = new StringBuilder();
      for (int i = 0; i < line.length(); i++) {
        char c = line.charAt(i);
        if (c == '\\') {
          char next = line.charAt(++i);
          field.append(next == 'n' ? '\n' : next == 'r' ? '\r' : next);
        } else if (c == ',') {
          row.add(field.toString());
          field.setLength(0);
        } else {
          field.append(c);
        }
      }
      row.add(field.toString());
      rows.add(row);
    }
    return rows;
  }

  /** Returns the names of the files in {@code directory}. */
  static List<String> files(Path directory) throws IOException {
    try (Stream<Path> listed = Files.list(directory)) {
      return listed.map(path -> path.getFileName().toString()).sorted().toList();
    }
  }

  @Test
  void fieldsHoldingCommaBackslashAndLineBreaksReadBackUnchanged() throws IOException {
    List<List<String>> rows = List.of(List.of("a,b", "back\\slash", "line\nfeed", "car\rriage"),
        List.of("\\,", "", "ä ∀ ,\\n", "end\\"));

    Path file = MachineReport.write(directory, CLOCK, 7, rows);

    assertThat(read(file)).isEqualTo(rows);
    assertThat(Files.readString(file)).isEqualTo(
        "a\\,b,back\\\\slash,line\\nfeed,car\\rriage\n\\\\\\,,,ä ∀ \\,\\\\n,end\\\\\n");
  }

  @Test
  void nameIsUtcTimeWithMillisAndPid() throws IOException {
    Path file = MachineReport.write(directory.resolve("reports"), CLOCK, 4242, ROWS);

    assertThat(file).isEqualTo(
        directory.resolve("reports/20261218-123456789-4242-report.csv").toAbsolutePath());
    assertThat(file).isAbsolute().exists();
  }

  @Test
  void twoPidsInOneMillisecondGiveTwoFiles() throws IOException {
    // Two JVMs keep separate counters: each writes in the same millisecond, with its own pid.
    Path first = MachineReport.write(directory.resolve("one"), CLOCK, 1, List.of(List.of("1")));
    Path second = MachineReport.write(directory.resolve("two"), CLOCK, 2, List.of(List.of("2")));
    Path shared = Files.createDirectory(directory.resolve("shared"));
    Files.move(first, shared.resolve(first.getFileName()));
    Files.move(second, shared.resolve(second.getFileName()));

    assertThat(files(shared)).containsExactly("20261218-123456789-1-report.csv",
        "20261218-123456789-2-report.csv");
    assertThat(read(shared.resolve(first.getFileName()))).containsExactly(List.of("1"));
    assertThat(read(shared.resolve(second.getFileName()))).containsExactly(List.of("2"));
  }

  @Test
  void twoReportsInOneMillisecondAndOneDirectoryGetTwoNames() throws IOException {
    Path first = MachineReport.write(directory, CLOCK, 9, List.of(List.of("first")));
    Path second = MachineReport.write(directory, CLOCK, 9, List.of(List.of("second")));

    assertThat(first.getFileName()).hasToString("20261218-123456789-9-report.csv");
    assertThat(second.getFileName()).hasToString("20261218-123456790-9-report.csv");
    assertThat(read(first)).containsExactly(List.of("first"));
    assertThat(read(second)).containsExactly(List.of("second"));
  }

  @Test
  void partlyWrittenReportNeverHasReportName() throws IOException {
    String name = MachineReport.name(CLOCK.millis(), 5);
    assertThat(MachineReport.temporaryPrefix(name) + "123.tmp")
        .doesNotEndWith(MachineReport.SUFFIX);
    Path occupied = Files.createDirectories(directory.resolve(name).resolve("content"));

    assertThatThrownBy(() -> MachineReport.write(directory, CLOCK, 5, ROWS))
        .isInstanceOf(IOException.class);

    assertThat(files(directory)).containsExactly(name);
    assertThat(occupied).isEmptyDirectory();
  }

  @Test
  void pathHoldingLineBreakIsRefused() {
    assertThatThrownBy(() -> MachineReport.write(directory.resolve("a\nb"), CLOCK, 5, ROWS))
        .isInstanceOf(IOException.class).hasMessageContaining("its path holds a line break");
    assertThat(directory.resolve("a\nb")).doesNotExist();
  }

  @Test
  void reportNamesTheSegmentOfEachWorldAndTheMachineReportHoldsIt() throws IOException {
    writeTheNumberTrace(new TraceRecord.Fact(1, 1, "Size", List.of("o1", "7"), SITE));

    int status = run(NumberModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.NO_VIOLATION);
    assertThat(printed(out).lines()).contains("world 1: numbers 0..8 in this world");
    assertThat(printed(out)).contains("num.A1  HELD           premise true in 1 of 1 worlds\n");
    assertThat(lastReport(1)).contains(
        List.of("segment", "1", "numbers 0..8 in this world"));
  }

  @Test
  void modelWithNoNumericSortPrintsNoSegmentLineAndWritesNoSegmentRow() throws IOException {
    writeTheTrace(new TraceRecord.Fact(1, 1, "Paid", List.of("o1"), SITE),
        new TraceRecord.End(0, 0));

    int status = run(SHOP, trace.toString());

    assertThat(status).isEqualTo(Main.NO_VIOLATION);
    assertThat(printed(out)).doesNotContain("numbers 0..");
    assertThat(lastReport(1)).noneMatch(row -> row.get(0).equals("segment"));
  }

  @Test
  void numberAboveTheCapGivesExitStatusTwoAndNoVerdict() throws IOException {
    writeTheNumberTrace(new TraceRecord.Fact(1, 1, "Size", List.of("o1", "1000"), SITE));

    int status = run(NumberModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE).isEqualTo(2);
    String cause = "proofware: world 1 needs the number 1001, which is above the cap of 1000";
    assertThat(printed(err)).startsWith(cause + System.lineSeparator());
    assertThat(printed(out)).isEmpty();
    assertThat(lastReport(1)).containsExactly(List.of("exit status", "2"),
        List.of("cause", cause));
  }

  @Test
  void nameThatIsNotNaturalGivesExitStatusTwoAndNoVerdict() throws IOException {
    writeTheNumberTrace(new TraceRecord.Fact(1, 1, "Size", List.of("o1", "-3"), SITE));

    int status = run(NumberModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    String cause = "proofware: the trace holds \"-3\" in place 2 of the fact of Size, "
        + "which is not a natural number in decimal form";
    assertThat(printed(err)).startsWith(cause + System.lineSeparator());
    assertThat(printed(out)).isEmpty();
    assertThat(lastReport(1)).containsExactly(List.of("exit status", "2"),
        List.of("cause", cause));
  }
}
