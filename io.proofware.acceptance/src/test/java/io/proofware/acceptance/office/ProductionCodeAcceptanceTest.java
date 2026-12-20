package io.proofware.acceptance.office;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Reads the code under check of the sample, {@code src/main}, and runs it as a production run: a
 * JVM without the agent. The code holds nothing of Proofware, and the production run loads nothing
 * of it. Proofware is verification only; like Mockito, it is a test-scope dependency and is never
 * added to production.
 */
class ProductionCodeAcceptanceTest {
  /** Proofware's packages; the sample's own package {@code io.proofware.acceptance} is not one. */
  private static final Pattern PROOFWARE = Pattern.compile("io[./]proofware[./](\\w+)");
  private static final Pattern LOADED = Pattern.compile("\\[class,load\\] (\\S+) ");

  @TempDir
  Path dir;

  /** Returns every name of a Proofware package in {@code text} that is not the sample's own. */
  private static List<String> proofwareNames(String text) {
    Matcher matcher = PROOFWARE.matcher(text);
    return matcher.results().map(found -> found.group())
        .filter(name -> !name.substring("io.proofware.".length()).equals("acceptance")).toList();
  }

  private static List<Path> files(String root, String suffix) throws IOException {
    try (Stream<Path> files = Files.walk(Path.of(root))) {
      return files.filter(file -> file.toString().endsWith(suffix)).toList();
    }
  }

  @Test
  void codeUnderCheckHoldsNoStatementForTheProduct() throws IOException {
    List<Path> sources = files("src/main/java", ".java");
    List<Path> classes = files("target/classes", ".class");

    assertThat(sources).hasSize(3);
    assertThat(classes).hasSize(3);
    for (Path source : sources) {
      assertThat(proofwareNames(Files.readString(source, StandardCharsets.UTF_8)))
          .as(source.toString()).isEmpty();
    }
    for (Path compiled : classes) {
      assertThat(proofwareNames(new String(Files.readAllBytes(compiled),
          StandardCharsets.ISO_8859_1))).as(compiled.toString()).isEmpty();
    }
  }

  @Test
  void productionRunLoadsNoClassOfProofware() throws IOException, InterruptedException {
    ChildJvm.Ended ended = ChildJvm.run(dir, List.of("-verbose:class"),
        OpeningNight.class.getName());

    assertThat(ended.status()).as(ended.err()).isZero();
    List<String> loaded = LOADED.matcher(ended.out()).results().map(found -> found.group(1))
        .toList();
    assertThat(loaded).contains(BoxOffice.class.getName(), Ticket.class.getName());
    assertThat(loaded).filteredOn(name -> name.startsWith("io.proofware."))
        .allSatisfy(name -> assertThat(name).startsWith("io.proofware.acceptance."));
  }
}
