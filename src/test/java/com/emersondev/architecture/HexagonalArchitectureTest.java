package com.emersondev.architecture;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Arquitectura Hexagonal — Fitness tests de dependencias entre capas")
class HexagonalArchitectureTest {

  private static final Path MAIN_JAVA = Path.of("src/main/java/com/emersondev");

  @Test
  @DisplayName("La capa domain no depende de application, infrastructure, config, security, JPA ni Spring Web/Stereo/Tx")
  void domainLayer_mustStayPureAndIndependent() throws IOException {
    List<String> forbiddenPrefixes = List.of(
            "com.emersondev.application.",
            "com.emersondev.infrastructure.",
            "com.emersondev.config.",
            "com.emersondev.security.",
            "jakarta.persistence.",
            "org.springframework.stereotype.",
            "org.springframework.transaction.",
            "org.springframework.web.",
            "org.apache.poi.",
            "com.lowagie.",
            "com.opencsv."
    );

    List<String> violations = findForbiddenImports(MAIN_JAVA.resolve("domain"), forbiddenPrefixes);
    assertThat(violations)
            .as("Violaciones de aislamiento en la capa domain")
            .isEmpty();
  }

  @Test
  @DisplayName("La capa application no depende de infrastructure, JPA, Web ni librerias de exportacion (POI/OpenPDF/OpenCSV/AWT)")
  void applicationLayer_mustNotDependOnInfrastructureOrExportLibraries() throws IOException {
    List<String> forbiddenPrefixes = List.of(
            "com.emersondev.infrastructure.",
            "com.emersondev.config.",
            "com.emersondev.security.",
            "jakarta.persistence.",
            "org.springframework.web.",
            "org.apache.poi.",
            "com.lowagie.",
            "com.opencsv.",
            "java.awt."
    );

    List<String> violations = findForbiddenImports(MAIN_JAVA.resolve("application"), forbiddenPrefixes);
    assertThat(violations)
            .as("Violaciones de aislamiento en la capa application")
            .isEmpty();
  }

  @Test
  @DisplayName("La capa web (controllers y mappers HTTP) no saltea use cases hacia domain.service ni infrastructure.persistence")
  void webLayer_mustNotBypassUseCasesToDomainServiceOrPersistence() throws IOException {
    List<String> forbiddenPrefixes = List.of(
            "com.emersondev.domain.service.",
            "com.emersondev.infrastructure.persistence."
    );

    List<String> violations = findForbiddenImports(
            MAIN_JAVA.resolve("infrastructure/web"), forbiddenPrefixes);
    assertThat(violations)
            .as("Violaciones de frontera hexagonal en infrastructure/web")
            .isEmpty();
  }

  private List<String> findForbiddenImports(Path rootDir, List<String> forbiddenPrefixes) throws IOException {
    List<String> violations = new ArrayList<>();
    try (Stream<Path> paths = Files.walk(rootDir)) {
      List<Path> javaFiles = paths
              .filter(Files::isRegularFile)
              .filter(p -> p.toString().endsWith(".java"))
              .sorted()
              .toList();

      for (Path file : javaFiles) {
        List<String> lines = Files.readAllLines(file);
        for (int i = 0; i < lines.size(); i++) {
          String trimmed = lines.get(i).trim();
          if (!trimmed.startsWith("import ")) {
            continue;
          }
          String imported = trimmed
                  .replaceFirst("^import\\s+(static\\s+)?", "")
                  .replace(";", "")
                  .trim();

          for (String prefix : forbiddenPrefixes) {
            if (imported.startsWith(prefix)) {
              violations.add(rootDir.relativize(file) + ":" + (i + 1) + " -> import " + imported);
            }
          }
        }
      }
    }
    return violations;
  }
}
