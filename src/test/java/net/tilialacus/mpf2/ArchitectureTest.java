package net.tilialacus.mpf2;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

/** Keeps the machine logic independent of presentation and input. */
class ArchitectureTest {

    private static final Path CORE = Path.of("src/main/java/net/tilialacus/mpf2/core");
    private static final Pattern FORBIDDEN =
            Pattern.compile("\\b(java\\.awt|javax\\.swing|net\\.tilialacus\\.mpf2\\.app)\\b");

    @Test
    void coreDoesNotDependOnTheUi() throws IOException {
        try (Stream<Path> files = Files.walk(CORE)) {
            List<Path> offenders = files
                    .filter(file -> file.toString().endsWith(".java"))
                    .filter(file -> FORBIDDEN.matcher(read(file)).find())
                    .toList();

            assertEquals(List.of(), offenders);
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
