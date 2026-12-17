package io.github.ew2266.battlemap.rules;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** Enforces the rules/ contract: no Minecraft, NeoForge or Mojang imports. */
class RulesPurityTest {
    private static final Path RULES = Path.of("src/main/java/io/github/ew2266/battlemap/rules");

    @Test
    void rulesHaveNoGameImports() throws IOException {
        try (Stream<Path> files = Files.walk(RULES)) {
            List<String> offenders = files.filter(p -> p.toString().endsWith(".java"))
                .filter(p -> {
                    try {
                        return Files.readAllLines(p).stream().anyMatch(l -> l.matches(
                            "\\s*import\\s+(static\\s+)?(net\\.minecraft|net\\.neoforged|com\\.mojang)\\..*"));
                    } catch (IOException e) {
                        throw new RuntimeException(e);
                    }
                })
                .map(Path::toString).toList();
            assertTrue(offenders.isEmpty(), "rules/ must stay pure Java, offenders: " + offenders);
        }
    }
}
