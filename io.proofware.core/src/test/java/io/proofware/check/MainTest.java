package io.proofware.check;

import static io.proofware.model.Dsl.STATE;
import static io.proofware.model.Dsl.axiom;
import static io.proofware.model.Dsl.pred;
import static io.proofware.model.Dsl.sort;
import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.model.Model;
import io.proofware.model.Pred2;
import io.proofware.model.Sort;
import io.proofware.model.State;
import io.proofware.model.Var;
import io.proofware.trace.TraceRecord;
import io.proofware.trace.TraceWriter;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class MainTest {
  private static final String SITE = "shop.Till.act:1";
  private static final String SHOP = ShopModel.class.getName();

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

  private int run(String... arguments) {
    return Main.run(arguments, new PrintStream(out, true, StandardCharsets.UTF_8),
        new PrintStream(err, true, StandardCharsets.UTF_8));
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
    assertThat(printed(err)).isEmpty();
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
        "proofware: " + FailingModel.class.getName()
            + ".model() failed: java.lang.IllegalStateException: boom",
        "proofware: " + NullModel.class.getName() + ".model() returned null",
        "proofware: " + TextModel.class.getName()
            + ".model() returned a java.lang.String, not a model");
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void rejectedModelGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    int status = run(UnboundVariableModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).isEqualTo("proofware: the model is rejected: variable o is not "
        + "bound by a quantifier in axiom shop.A1" + System.lineSeparator());
    assertThat(printed(out)).isEmpty();
  }

  @Test
  void modelUsingUndeclaredSymbolGivesExitStatusTwo() throws IOException {
    writeTheTrace(new TraceRecord.End(0, 0));

    int status = run(UndeclaredSymbolModel.class.getName(), trace.toString());

    assertThat(status).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).isEqualTo("proofware: the model is rejected: axiom shop.A1 uses "
        + "Paid, which the model does not declare" + System.lineSeparator());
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
  void missingArgumentsGiveExitStatusTwo() {
    assertThat(run(SHOP)).isEqualTo(Main.UNREADABLE);
    assertThat(printed(err)).startsWith("usage: ");
    assertThat(printed(out)).isEmpty();
  }
}
