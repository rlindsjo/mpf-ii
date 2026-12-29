package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

class PastedTextTest {

    private static final Set<Key> A = Set.of(Key.A);
    private static final Set<Key> RETURN = Set.of(Key.RETURN);

    @Test
    void anyKindOfLineEndIsOneReturn() {
        assertEquals(List.of(A, RETURN, A, RETURN, A, RETURN), PastedText.of("a\r\na\ra\n").strokes());
    }

    @Test
    void theLastOfSeveralLinesIsEnteredToo() {
        assertEquals(List.of(A, RETURN, A, RETURN), PastedText.of("a\na").strokes());
    }

    @Test
    void aSingleLineIsLeftForTheUserToEnter() {
        assertEquals(List.of(A), PastedText.of("a").strokes());
    }

    @Test
    void curlyQuotesBecomeStraightOnes() {
        assertEquals(PastedText.of("\"\"").strokes(), PastedText.of("\u201C\u201D").strokes());
    }

    @Test
    void whatCannotBeTypedIsSkippedAndReported() {
        PastedText pasted = PastedText.of("a[\u00E5[a");

        assertEquals(List.of(A, A), pasted.strokes());
        assertEquals(List.of("[", "\u00E5"), List.copyOf(pasted.skipped()));
        assertTrue(PastedText.of("a").skipped().isEmpty());
    }
}
