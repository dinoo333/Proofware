package io.proofware.selfcheck;

import static org.assertj.core.api.Assertions.assertThat;

import io.proofware.check.Checker;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Proofware's main code holds no statement that exists for the self-check. Neither its sources nor
 * its compiled classes name the self-check or any class of this package.
 */
class MainCodeTest {
  private static final String PACKAGE = MainCodeTest.class.getPackageName();

  @Test
  void mainCodeNamesNothingOfTheSelfCheck() throws IOException, URISyntaxException {
    Path classes = location(Checker.class);
    Path sources = classes.resolve("../../src/main/java").normalize();
    List<String> names = selfCheckNames();

    assertThat(sources).isDirectory();
    assertThat(names).contains("CheckerModel", "CheckerBinding", "SelfCheckPolicy");
    assertThat(mentions(sources, ".java", names)).as("main sources").isEmpty();
    assertThat(mentions(classes, ".class", names)).as("main classes").isEmpty();
  }

  /** The words that name the self-check: its own names and the simple names of this package. */
  private static List<String> selfCheckNames() throws IOException, URISyntaxException {
    List<String> names = new ArrayList<>(List.of("selfcheck", "self-check", "self check"));
    Path here = location(MainCodeTest.class).resolve(PACKAGE.replace('.', '/'));
    try (Stream<Path> files = Files.list(here)) {
      files.map(file -> file.getFileName().toString())
          .filter(name -> name.endsWith(".class") && !name.contains("$"))
          .map(name -> name.substring(0, name.length() - ".class".length()))
          .filter(name -> !name.equals(MainCodeTest.class.getSimpleName()))
          .forEach(names::add);
    }
    return names;
  }

  /** Returns "file: name" for every file under {@code root} whose content holds a name. */
  private static List<String> mentions(Path root, String suffix, List<String> names)
      throws IOException {
    List<String> out = new ArrayList<>();
    try (Stream<Path> files = Files.walk(root)) {
      for (Path file : files.filter(f -> f.toString().endsWith(suffix)).toList()) {
        String text = new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1)
            .toLowerCase(Locale.ROOT);
        for (String name : names) {
          if (text.contains(name.toLowerCase(Locale.ROOT))) {
            out.add(root.relativize(file) + ": " + name);
          }
        }
      }
    }
    return out;
  }

  private static Path location(Class<?> type) throws URISyntaxException {
    return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI());
  }
}
