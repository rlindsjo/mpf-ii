package net.tilialacus.mpf2.asm;

import java.util.HashMap;
import java.util.Map;

/** The documented 6502 instructions and their addressing modes. */
final class Opcodes {

    enum Mode {
        IMPLIED(1), ACCUMULATOR(1), IMMEDIATE(2), ZERO_PAGE(2), ZERO_PAGE_X(2), ZERO_PAGE_Y(2),
        ABSOLUTE(3), ABSOLUTE_X(3), ABSOLUTE_Y(3), INDIRECT(3), INDIRECT_X(2), INDIRECT_Y(2),
        RELATIVE(2);

        final int length;

        Mode(int length) {
            this.length = length;
        }
    }

    private static final Map<String, Map<Mode, Integer>> TABLE = new HashMap<>();

    static {
        // Columns: imm, zp, zp,x, abs, abs,x, abs,y, (zp,x), (zp),y
        Mode[] eight = {Mode.IMMEDIATE, Mode.ZERO_PAGE, Mode.ZERO_PAGE_X, Mode.ABSOLUTE,
            Mode.ABSOLUTE_X, Mode.ABSOLUTE_Y, Mode.INDIRECT_X, Mode.INDIRECT_Y};
        row("LDA", eight, 0xA9, 0xA5, 0xB5, 0xAD, 0xBD, 0xB9, 0xA1, 0xB1);
        row("STA", eight, -1, 0x85, 0x95, 0x8D, 0x9D, 0x99, 0x81, 0x91);
        row("ORA", eight, 0x09, 0x05, 0x15, 0x0D, 0x1D, 0x19, 0x01, 0x11);
        row("AND", eight, 0x29, 0x25, 0x35, 0x2D, 0x3D, 0x39, 0x21, 0x31);
        row("EOR", eight, 0x49, 0x45, 0x55, 0x4D, 0x5D, 0x59, 0x41, 0x51);
        row("ADC", eight, 0x69, 0x65, 0x75, 0x6D, 0x7D, 0x79, 0x61, 0x71);
        row("SBC", eight, 0xE9, 0xE5, 0xF5, 0xED, 0xFD, 0xF9, 0xE1, 0xF1);
        row("CMP", eight, 0xC9, 0xC5, 0xD5, 0xCD, 0xDD, 0xD9, 0xC1, 0xD1);

        Mode[] shift = {Mode.ACCUMULATOR, Mode.ZERO_PAGE, Mode.ZERO_PAGE_X, Mode.ABSOLUTE, Mode.ABSOLUTE_X};
        row("ASL", shift, 0x0A, 0x06, 0x16, 0x0E, 0x1E);
        row("ROL", shift, 0x2A, 0x26, 0x36, 0x2E, 0x3E);
        row("LSR", shift, 0x4A, 0x46, 0x56, 0x4E, 0x5E);
        row("ROR", shift, 0x6A, 0x66, 0x76, 0x6E, 0x7E);

        Mode[] step = {Mode.ZERO_PAGE, Mode.ZERO_PAGE_X, Mode.ABSOLUTE, Mode.ABSOLUTE_X};
        row("INC", step, 0xE6, 0xF6, 0xEE, 0xFE);
        row("DEC", step, 0xC6, 0xD6, 0xCE, 0xDE);

        Mode[] loadX = {Mode.IMMEDIATE, Mode.ZERO_PAGE, Mode.ZERO_PAGE_Y, Mode.ABSOLUTE, Mode.ABSOLUTE_Y};
        row("LDX", loadX, 0xA2, 0xA6, 0xB6, 0xAE, 0xBE);
        Mode[] loadY = {Mode.IMMEDIATE, Mode.ZERO_PAGE, Mode.ZERO_PAGE_X, Mode.ABSOLUTE, Mode.ABSOLUTE_X};
        row("LDY", loadY, 0xA0, 0xA4, 0xB4, 0xAC, 0xBC);
        row("STX", new Mode[] {Mode.ZERO_PAGE, Mode.ZERO_PAGE_Y, Mode.ABSOLUTE}, 0x86, 0x96, 0x8E);
        row("STY", new Mode[] {Mode.ZERO_PAGE, Mode.ZERO_PAGE_X, Mode.ABSOLUTE}, 0x84, 0x94, 0x8C);

        Mode[] compare = {Mode.IMMEDIATE, Mode.ZERO_PAGE, Mode.ABSOLUTE};
        row("CPX", compare, 0xE0, 0xE4, 0xEC);
        row("CPY", compare, 0xC0, 0xC4, 0xCC);
        row("BIT", new Mode[] {Mode.ZERO_PAGE, Mode.ABSOLUTE}, 0x24, 0x2C);

        row("JMP", new Mode[] {Mode.ABSOLUTE, Mode.INDIRECT}, 0x4C, 0x6C);
        row("JSR", new Mode[] {Mode.ABSOLUTE}, 0x20);

        each(Mode.RELATIVE, "BPL", 0x10, "BMI", 0x30, "BVC", 0x50, "BVS", 0x70,
                "BCC", 0x90, "BCS", 0xB0, "BNE", 0xD0, "BEQ", 0xF0);
        each(Mode.IMPLIED, "BRK", 0x00, "RTI", 0x40, "RTS", 0x60, "PHP", 0x08, "PLP", 0x28,
                "PHA", 0x48, "PLA", 0x68, "CLC", 0x18, "SEC", 0x38, "CLI", 0x58, "SEI", 0x78,
                "CLV", 0xB8, "CLD", 0xD8, "SED", 0xF8, "NOP", 0xEA, "TAX", 0xAA, "TXA", 0x8A,
                "TAY", 0xA8, "TYA", 0x98, "TSX", 0xBA, "TXS", 0x9A, "DEX", 0xCA, "INX", 0xE8,
                "DEY", 0x88, "INY", 0xC8);
    }

    private Opcodes() {
    }

    /** The modes of a mnemonic with their opcodes, or null if there is no such instruction. */
    static Map<Mode, Integer> of(String mnemonic) {
        return TABLE.get(mnemonic);
    }

    static Map<String, Map<Mode, Integer>> all() {
        return TABLE;
    }

    private static void row(String mnemonic, Mode[] modes, int... opcodes) {
        for (int i = 0; i < modes.length; i++) {
            if (opcodes[i] >= 0) {
                TABLE.computeIfAbsent(mnemonic, key -> new HashMap<>()).put(modes[i], opcodes[i]);
            }
        }
    }

    private static void each(Mode mode, Object... pairs) {
        for (int i = 0; i < pairs.length; i += 2) {
            row((String) pairs[i], new Mode[] {mode}, (Integer) pairs[i + 1]);
        }
    }
}
