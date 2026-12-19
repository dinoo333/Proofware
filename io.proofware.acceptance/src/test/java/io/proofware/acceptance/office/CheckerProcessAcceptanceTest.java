package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import io.proofware.check.Main;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Runs the checker's command line in its own JVM, as a build does, and reads what the build sees:
 * the exit status, the output and the files in the working directory.
 */
class CheckerProcessAcceptanceTest {
  private static final String MODEL = OfficeModel.class.getName();
  private static final String DEFECT = System.getProperty("proofware.trace.defect");
  private static final String CLEAN = System.getProperty("proofware.trace.clean");
  private static final String FAULTY = System.getProperty("proofware.trace.faulty");
  private static final String EARLIER = "20000101-000000000-1-report.csv";

  @TempDir
  Path project;

  private ChildJvm.Ended check(String... args) throws IOException, InterruptedException {
    return ChildJvm.run(project, List.of(), Main.class.getName(), args);
  }

  /** Returns the machine report path printed on stderr; fails unless exactly one is printed. */
  private static Path report(ChildJvm.Ended ended) {
    List<String> named = ended.err().lines().filter(line -> line.startsWith(CheckRun.REPORT_LINE))
        .toList();
    assertThat(named).as(ended.err()).hasSize(1);
    return Path.of(named.getFirst().substring(CheckRun.REPORT_LINE.length()));
  }

  private static List<List<String>> rows(Path report) throws IOException {
    return CheckRun.rows(Files.readString(report, StandardCharsets.UTF_8));
  }

  @Test
  void exitStatusSignalsTheOutcomeToTheBuild() throws IOException, InterruptedException {
    assertThat(check(MODEL, DEFECT).status()).isEqualTo(Main.VIOLATED);
    assertThat(check(MODEL, CLEAN).status()).isEqualTo(Main.NO_VIOLATION);
    assertThat(check(MODEL, FAULTY).status()).isEqualTo(Main.UNRELIABLE);
    assertThat(check(MODEL, project.resolve("missing.jsonl").toString()).status())
        .isEqualTo(Main.UNREADABLE);
  }

  @Test
  void machineReportStatesTheExitStatusOfItsProcess() throws IOException, InterruptedException {
    for (String trace : List.of(DEFECT, CLEAN, FAULTY, project.resolve("x.jsonl").toString())) {
      ChildJvm.Ended ended = check(MODEL, trace);

      assertThat(rows(report(ended)).getFirst())
          .containsExactly("exit status", Integer.toString(ended.status()));
    }
  }

  @Test
  void machineReportThatCannotBeWrittenFailsTheBuild() throws IOException, InterruptedException {
    Path reports = Files.createDirectories(project.resolve("target/proofware-reports"));
    Path earlier = Files.writeString(reports.resolve(EARLIER), "exit status,0\n",
        StandardCharsets.UTF_8);
    Files.setPosixFilePermissions(reports, PosixFilePermissions.fromString("r-xr-xr-x"));
    try {
      assumeFalse(Files.isWritable(reports),
          "the reports directory stays writable for this user (root?): not reachable here");

      ChildJvm.Ended clean = check(MODEL, CLEAN);
      ChildJvm.Ended faulty = check(MODEL, FAULTY);
      ChildJvm.Ended defect = check(MODEL, DEFECT);
      ChildJvm.Ended unusable = check(MODEL, project.resolve("missing.jsonl").toString());

      assertThat(clean.status()).isEqualTo(Main.MACHINE_REPORT_NOT_WRITTEN)
          .isNotIn(Main.NO_VIOLATION, Main.VIOLATED, Main.UNREADABLE, Main.UNRELIABLE);
      assertThat(faulty.status()).isEqualTo(Main.MACHINE_REPORT_NOT_WRITTEN);
      assertThat(defect.status()).isEqualTo(Main.VIOLATED);
      assertThat(unusable.status()).isEqualTo(Main.UNREADABLE);
      for (ChildJvm.Ended ended : List.of(clean, faulty, defect, unusable)) {
        assertThat(ended.err()).contains("proofware: cannot write the machine report: ");
        assertThat(ended.err().lines()).noneMatch(line -> line.startsWith(CheckRun.REPORT_LINE));
      }
      // The report of an earlier run is unchanged, and no output names it.
      try (var files = Files.list(reports)) {
        assertThat(files).containsExactly(earlier);
      }
      assertThat(Files.readString(earlier, StandardCharsets.UTF_8)).isEqualTo("exit status,0\n");
    } finally {
      Files.setPosixFilePermissions(reports, PosixFilePermissions.fromString("rwxr-xr-x"));
    }
  }

  @Test
  void earlierMachineReportIsNeverTakenForThisRun() throws IOException, InterruptedException {
    Path reports = Files.createDirectories(project.resolve("target/proofware-reports"));
    Path earlier = Files.writeString(reports.resolve(EARLIER), "exit status,0\n",
        StandardCharsets.UTF_8);

    ChildJvm.Ended defect = check(MODEL, DEFECT);

    Path written = report(defect);
    assertThat(written).isNotEqualTo(earlier).hasParent(reports.toRealPath());
    assertThat(rows(written).getFirst()).containsExactly("exit status", "1");
    assertThat(Files.readString(earlier, StandardCharsets.UTF_8)).isEqualTo("exit status,0\n");
  }

  @Test
  void concurrentChecksEachFindTheirOwnMachineReport() throws IOException, InterruptedException {
    ChildJvm first = ChildJvm.start(project, List.of(), Main.class.getName(), MODEL, DEFECT);
    ChildJvm second = ChildJvm.start(project, List.of(), Main.class.getName(), MODEL, CLEAN);

    ChildJvm.Ended defect = first.end();
    ChildJvm.Ended clean = second.end();

    assertThat(report(defect)).isNotEqualTo(report(clean));
    assertThat(rows(report(defect))).contains(List.of("exit status", "1"),
        List.of("violation found", "true"));
    assertThat(rows(report(clean))).contains(List.of("exit status", "0"),
        List.of("violation found", "false"));
  }
}
