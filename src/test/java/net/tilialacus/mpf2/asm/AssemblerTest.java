package net.tilialacus.mpf2.asm;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;

class AssemblerTest {

    private static byte[] bytes(int... values) {
        byte[] bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++) {
            bytes[i] = (byte) values[i];
        }
        return bytes;
    }

    private static byte[] code(String source) {
        return Assembler.assemble(" .org $4000\n" + source).code();
    }

    private static String errorFor(String source) {
        return assertThrows(AssemblyException.class, () -> code(source)).getMessage();
    }

    @Test
    void everyDocumentedInstructionIsThereExactlyOnce() {
        Set<Integer> opcodes = new TreeSet<>();
        int count = 0;
        for (var modes : Opcodes.all().values()) {
            count += modes.size();
            opcodes.addAll(modes.values());
        }

        assertEquals(56, Opcodes.all().size());
        assertEquals(151, count);
        assertEquals(151, opcodes.size());
    }

    @Test
    void eachAddressingModeHasItsSyntax() {
        assertArrayEquals(bytes(0xEA, 0x0A, 0x0A, 0xA9, 0x01), code("NOP\nASL\nASL A\nLDA #1"));
        assertArrayEquals(bytes(0xA5, 0x10, 0xB5, 0x10, 0xB6, 0x10), code("LDA $10\nLDA $10,X\nLDX $10,y"));
        assertArrayEquals(bytes(0xAD, 0x34, 0x12, 0xBD, 0x34, 0x12, 0xB9, 0x34, 0x12),
                code("LDA $1234\nLDA $1234,X\nLDA $1234,Y"));
        assertArrayEquals(bytes(0x6C, 0x34, 0x12, 0xA1, 0x20, 0xB1, 0x20),
                code("JMP ($1234)\nLDA ($20,X)\nLDA ($20),Y"));
    }

    @Test
    void anInstructionWithoutAZeroPageFormStaysAbsolute() {
        assertArrayEquals(bytes(0xB9, 0x10, 0x00), code("LDA $10,Y"));
        assertArrayEquals(bytes(0x4C, 0x10, 0x00), code("JMP $10"));
    }

    @Test
    void labelsWorkForwardsAndBackwards() {
        byte[] code = code("start: BEQ done\n JSR start\ndone: BNE start");

        assertArrayEquals(bytes(0xF0, 0x03, 0x20, 0x00, 0x40, 0xD0, 0xF9), code);
    }

    @Test
    void aForwardReferenceKeepsItsLengthInBothPasses() {
        Program program = Assembler.assemble(" .org $80\n LDA later\nlater: RTS");

        assertArrayEquals(bytes(0xAD, 0x83, 0x00, 0x60), program.code());
        assertEquals(0x83, program.symbols().get("later"));
    }

    @Test
    void constantsExpressionsAndData() {
        byte[] code = code("""
                BASE = $1234
                LDA #<BASE
                LDA #>BASE+$100
                STA BASE-4+1,X
                here: .word here, *
                .byte 'A', ';', ',', %101, -1   ; a comment
                .res 2
                """);

        assertArrayEquals(bytes(0xA9, 0x34, 0xA9, 0x13, 0x9D, 0x31, 0x12, 0x07, 0x40, 0x09, 0x40,
                'A', ';', ',', 5, 0xFF, 0, 0), code);
    }

    @Test
    void multiplicationComesBeforeAddition() {
        assertArrayEquals(bytes(14, 90, 3, 0x02, 0x40), code("N = 5\n.byte 2+3*4, N*18, 7/2\n.word *-1+0"));
    }

    @Test
    void characterListsNeedNoSpaces() {
        assertArrayEquals(bytes('S', ',', ' ', '\''), code(".byte 'S',',',' ','" + "''"));
    }

    @Test
    void mistakesAreReportedWithTheirLine() {
        assertEquals("line 2: no such instruction: LDQ", errorFor("LDQ #1"));
        assertEquals("line 2: STA cannot be used with: #1", errorFor("STA #1"));
        assertEquals("line 3: not defined: nowhere", errorFor("NOP\nJMP nowhere"));
        assertEquals("line 2: value out of range: 256", errorFor("LDA #256"));
        assertEquals("line 3: defined twice: a1", errorFor("a1: NOP\na1: NOP"));
        assertEquals("line 2: cannot read: 1 2", errorFor("LDA #1 2"));
        assertEquals("line 2: cannot read: 1+", errorFor("LDA #1+"));
        assertEquals("line 2: branch is too far: 200", errorFor("BNE far\n.res 200\nfar: RTS"));
    }

    @Test
    void codeNeedsAnOrigin() {
        assertThrows(AssemblyException.class, () -> Assembler.assemble("NOP"));
    }
}
