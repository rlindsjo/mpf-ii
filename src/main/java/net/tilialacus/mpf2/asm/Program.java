package net.tilialacus.mpf2.asm;

import java.util.Map;

/** Assembled code: its bytes, where they belong, and what the names stand for. */
public record Program(int origin, byte[] code, Map<String, Integer> symbols) {
}
