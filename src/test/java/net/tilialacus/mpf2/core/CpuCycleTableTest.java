package net.tilialacus.mpf2.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class CpuCycleTableTest {

    /**
     * Base cycles per opcode, one row per high nibble, '.' for undocumented.
     * From reset with zeroed operands nothing crosses a page. All flags
     * tested by branches are clear, so BPL, BVC, BCC and BNE are taken.
     */
    private static final String[] CYCLES = {
        "76...35.322..46.",
        "35...46.24...47.",
        "66..335.422.446.",
        "25...46.24...47.",
        "66...35.322.346.",
        "35...46.24...47.",
        "66...35.422.546.",
        "25...46.24...47.",
        ".6..333.2.2.444.",
        "36..444.252..5..",
        "262.333.222.444.",
        "25..444.242.444.",
        "26..335.222.446.",
        "35...46.24...47.",
        "26..335.222.446.",
        "25...46.24...47.",
    };

    @Test
    void everyOpcodeTakesItsDocumentedTime() {
        int documented = 0;
        for (int opcode = 0; opcode < 256; opcode++) {
            char expected = CYCLES[opcode >> 4].charAt(opcode & 0x0F);
            FlatMemory memory = new FlatMemory();
            memory.write(0x0200, opcode);
            Cpu6502 cpu = new Cpu6502(memory);
            cpu.setPc(0x0200);
            String name = "opcode $%02X".formatted(opcode);
            if (expected == '.') {
                assertThrows(IllegalStateException.class, cpu::step, name);
            } else {
                assertEquals(expected - '0', cpu.step(), name);
                documented++;
            }
        }
        assertEquals(151, documented);
    }
}
