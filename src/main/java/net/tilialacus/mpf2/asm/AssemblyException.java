package net.tilialacus.mpf2.asm;

/** A source line the assembler cannot accept. */
public final class AssemblyException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    AssemblyException(String message) {
        super(message);
    }
}
